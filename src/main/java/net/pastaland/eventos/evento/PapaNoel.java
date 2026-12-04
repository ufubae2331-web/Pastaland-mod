package net.pastaland.eventos.evento;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.UseItemGoal;
import net.minecraft.world.entity.animal.equine.TraderLlama;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Papá Noel: durante el evento el comerciante ambulante se convierte en Papá Noel, que cambia
 * 1 cubo de leche por galletas de Papá Noel. Llega bajando del cielo y, pasado su tiempo, se despide subiendo
 * entre copos de nieve.
 * <p>
 * El estado se guarda en las etiquetas del propio comerciante (como {@code /tag}), así que sobrevive
 * a reinicios y a que su chunk se descargue.
 */
public final class PapaNoel {

    public static final String ETIQUETA = "pastaland_papanoel";
    private static final String PREFIJO_SALIDA = "pastaland_pn_salida:";
    private static final String ETIQUETA_AVISADO = "pastaland_pn_avisado";

    /** Altura desde la que baja al llegar. */
    private static final int ALTURA_LLEGADA = 14;
    /** Bloques por tick al bajar del cielo. */
    private static final double VELOCIDAD_BAJADA = 0.14;
    /** Ticks que dura la animación de despedida. */
    private static final int DURACION_SALIDA = 70;
    /** Margen para avisar a los jugadores cercanos de que se va pronto. */
    private static final int AVISO_ANTES = 60 * 20;
    private static final double RADIO_AVISOS = 40.0;

    /** Primeras notas de "Jingle Bells" (tick relativo, tono de bloque musical). */
    private static final float MI = 0.8909F, SOL = 1.0595F, DO = 0.7071F, RE = 0.7937F;
    private static final int[] MELODIA_TICKS = {0, 5, 10, 20, 25, 30, 40, 45, 50, 56, 60};
    private static final float[] MELODIA_TONOS = {MI, MI, MI, MI, MI, MI, MI, SOL, DO, RE, MI};

    /** Papá Noeles en chunks cargados. */
    private static final Set<WanderingTrader> CARGADOS = Collections.newSetFromMap(new WeakHashMap<>());
    /** Los que están bajando del cielo. */
    private static final Set<WanderingTrader> BAJANDO = Collections.newSetFromMap(new WeakHashMap<>());
    /** Los que se están yendo, con los ticks de animación que les quedan. */
    private static final Map<WanderingTrader, Integer> SALIENDO = new WeakHashMap<>();
    /** Sonidos programados (melodía). */
    private static final List<SonidoProgramado> SONIDOS = new ArrayList<>();
    private static final Map<UUID, Long> ULTIMA_VISITA = new HashMap<>();

    private static int ticksDesdeVisita = 0;

    private record SonidoProgramado(int tick, ServerLevel level, Vec3 pos, Holder<SoundEvent> sonido, float tono) {
    }

    private PapaNoel() {
    }

    public static boolean es(Entity entidad) {
        return entidad instanceof WanderingTrader && entidad.getTags().contains(ETIQUETA);
    }

    // ---- Ciclo de vida de entidades ------------------------------------------------------

    /** Llamado cuando un comerciante entra al mundo (aparece o se carga su chunk). */
    public static void alCargarEntidad(Entity entidad, ServerLevel level) {
        if (!(entidad instanceof WanderingTrader comerciante) || entidad.getTags().contains("pastaland_matero")) {
            return; // El matero del mod del mate no se convierte en Papá Noel.
        }
        if (es(comerciante)) {
            prepararIA(comerciante); // Las metas de IA se recrean cada vez que se carga.
            // Si el evento ya terminó, revisarTiempo() lo despide en el siguiente segundo. No se hace aquí
            // porque al arrancar el servidor las entidades se cargan antes de que el evento se active.
            CARGADOS.add(comerciante);
            return;
        }
        if (GestorEvento.activo() && PastaLandEventos.config().papaNoelActivo) {
            // Comerciante normal durante el evento: se transforma en Papá Noel con un "puf".
            convertir(comerciante, level);
            efectoAparicion(level, comerciante.position());
            melodia(level, comerciante.position());
            anunciarCerca(level, comerciante.position(), Component.literal("🎅 ¡Jo, jo, jo! Papá Noel ha llegado: cambia leche por galletas")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
    }

    public static void alDescargarEntidad(Entity entidad) {
        if (entidad instanceof WanderingTrader comerciante) {
            CARGADOS.remove(comerciante);
            BAJANDO.remove(comerciante);
            SALIENDO.remove(comerciante);
        }
    }

    // ---- Transformación ------------------------------------------------------------------

    private static void convertir(WanderingTrader comerciante, ServerLevel level) {
        ConfigEvento config = PastaLandEventos.config();
        comerciante.addTag(ETIQUETA);
        comerciante.addTag(PREFIJO_SALIDA + (level.getGameTime() + config.papaNoelMinutos * 1200L));
        comerciante.setCustomName(Component.literal("Papá Noel").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        comerciante.setCustomNameVisible(true);
        comerciante.setDespawnDelay(0); // Su salida la controla este mod, con animación.
        comerciante.setPersistenceRequired();
        comerciante.setInvulnerable(true);
        comerciante.removeEffect(MobEffects.INVISIBILITY);

        MerchantOffers ofertas = comerciante.getOffers();
        ofertas.clear();
        ofertas.add(new MerchantOffer(
                new ItemCost(Items.MILK_BUCKET, 1),
                net.pastaland.eventos.funciones.Premios.galletas(6),
                config.papaNoelUsos,
                1,
                0.0F));

        prepararIA(comerciante);
        CARGADOS.add(comerciante);
    }

    /** Papá Noel no se bebe pociones de invisibilidad por la noche: tiene que verse siempre. */
    private static void prepararIA(WanderingTrader comerciante) {
        comerciante.goalSelector.removeAllGoals(meta -> meta instanceof UseItemGoal);
        if (!BAJANDO.contains(comerciante)) {
            comerciante.setNoGravity(false); // Por si se guardó a mitad de la bajada.
        }
        if (comerciante.isInvisible()) {
            comerciante.removeEffect(MobEffects.INVISIBILITY);
            comerciante.setInvisible(false);
        }
    }

    // ---- Invocación ----------------------------------------------------------------------

    /**
     * Hace llegar a Papá Noel cerca de un jugador, bajando del cielo si hay cielo abierto.
     *
     * @return el Papá Noel creado, o null si no se pudo.
     */
    public static WanderingTrader invocarCerca(ServerPlayer jugador) {
        if (!(jugador.level() instanceof ServerLevel level)) {
            return null;
        }
        BlockPos suelo = buscarSuelo(level, jugador);
        boolean bajaDelCielo = suelo != null;
        if (suelo == null) {
            suelo = jugador.blockPosition(); // Bajo techo: aparece al lado del jugador.
        }

        WanderingTrader comerciante = EntityType.WANDERING_TRADER.create(level, EntitySpawnReason.EVENT);
        if (comerciante == null) {
            return null;
        }
        double y = bajaDelCielo ? suelo.getY() + ALTURA_LLEGADA : suelo.getY();
        comerciante.snapTo(suelo.getX() + 0.5, y, suelo.getZ() + 0.5, jugador.getYRot() + 180.0F, 0.0F);
        comerciante.setWanderTarget(suelo);
        comerciante.setHomeTo(suelo, 16);
        // Se convierte antes de añadirlo al mundo para que no se transforme dos veces.
        convertir(comerciante, level);
        level.addFreshEntity(comerciante);

        if (bajaDelCielo) {
            comerciante.setNoGravity(true); // La bajada la controla tickBajada a velocidad constante.
            BAJANDO.add(comerciante);
            particulas(level, ParticleTypes.FIREWORK, comerciante.position(), 30, 0.6, 0.6, 0.6, 0.05);
        } else {
            efectoAparicion(level, comerciante.position());
        }
        melodia(level, Vec3.atCenterOf(suelo));
        ticksDesdeVisita = 0;
        ULTIMA_VISITA.put(jugador.getUUID(), level.getGameTime());
        return comerciante;
    }

    /**
     * Hace llegar a Papá Noel bajando del cielo a un punto concreto (ceremonia del árbol). Se queda
     * {@code minutos} minutos y luego se despide como siempre.
     */
    public static WanderingTrader invocarEn(ServerLevel level, BlockPos suelo, float mirando, int minutos) {
        WanderingTrader comerciante = EntityType.WANDERING_TRADER.create(level, EntitySpawnReason.EVENT);
        if (comerciante == null) return null;
        comerciante.snapTo(suelo.getX() + 0.5, suelo.getY() + ALTURA_LLEGADA, suelo.getZ() + 0.5, mirando, 0.0F);
        comerciante.setWanderTarget(suelo);
        comerciante.setHomeTo(suelo, 6);
        convertir(comerciante, level);
        comerciante.getTags().removeIf(t -> t.startsWith(PREFIJO_SALIDA));
        comerciante.addTag(PREFIJO_SALIDA + (level.getGameTime() + minutos * 1200L));
        level.addFreshEntity(comerciante);
        comerciante.setNoGravity(true);
        BAJANDO.add(comerciante);
        particulas(level, ParticleTypes.FIREWORK, comerciante.position(), 30, 0.6, 0.6, 0.6, 0.05);
        melodia(level, Vec3.atCenterOf(suelo));
        return comerciante;
    }

    /** Busca un punto de suelo al aire libre, ni agua ni lava, a unos bloques del jugador. */
    private static BlockPos buscarSuelo(ServerLevel level, ServerPlayer jugador) {
        RandomSource random = level.getRandom();
        for (int intento = 0; intento < 16; intento++) {
            double angulo = random.nextDouble() * Math.PI * 2;
            int distancia = 4 + random.nextInt(5);
            int x = jugador.getBlockX() + (int) Math.round(Math.cos(angulo) * distancia);
            int z = jugador.getBlockZ() + (int) Math.round(Math.sin(angulo) * distancia);
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (Math.abs(pos.getY() - jugador.getBlockY()) > 6) continue;
            if (!level.getFluidState(pos.below()).isEmpty() || !level.getFluidState(pos).isEmpty()) continue;
            if (!level.getBlockState(pos.below()).isSolidRender()) continue;
            if (!level.canSeeSky(pos)) continue;
            return pos;
        }
        return null;
    }

    // ---- Tick ---------------------------------------------------------------------------

    public static void alTick(MinecraftServer server, int tick) {
        procesarSonidos(tick);

        if (!CARGADOS.isEmpty()) {
            for (WanderingTrader santa : List.copyOf(CARGADOS)) {
                if (santa.isRemoved() || !(santa.level() instanceof ServerLevel level)) {
                    CARGADOS.remove(santa);
                    continue;
                }
                if (BAJANDO.contains(santa)) {
                    tickBajada(santa, level);
                } else if (SALIENDO.containsKey(santa)) {
                    tickSalida(santa, level);
                } else if (tick % 20 == 0) {
                    revisarTiempo(santa, level);
                }
            }
        }

        if (tick % 20 == 0) {
            visitaAutomatica(server);
        }
    }

    private static void tickBajada(WanderingTrader santa, ServerLevel level) {
        Vec3 pos = santa.position();
        // Bajada suave y constante (~5 s desde 14 bloques), sin moverse en horizontal.
        santa.getNavigation().stop();
        santa.setDeltaMovement(0.0, -VELOCIDAD_BAJADA, 0.0);
        santa.hurtMarked = true;
        particulas(level, ParticleTypes.SNOWFLAKE, pos.add(0, 1.0, 0), 4, 0.4, 0.6, 0.4, 0.01);
        particulas(level, ParticleTypes.END_ROD, pos.add(0, 2.2, 0), 1, 0.2, 0.1, 0.2, 0.01);
        if (santa.onGround() || santa.isInWater() || santa.tickCount > 20 * 15) {
            BAJANDO.remove(santa);
            santa.setNoGravity(false);
            efectoAparicion(level, pos);
            anunciarCerca(level, pos, Component.literal("🎅 ¡Jo, jo, jo! Papá Noel ha llegado: cambia leche por galletas")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
    }

    private static void revisarTiempo(WanderingTrader santa, ServerLevel level) {
        if (!GestorEvento.activo()) {
            iniciarSalida(santa);
            return;
        }
        long salida = tickSalida(santa);
        long restante = salida - level.getGameTime();
        if (restante <= 0) {
            iniciarSalida(santa);
        } else if (restante <= AVISO_ANTES && !santa.getTags().contains(ETIQUETA_AVISADO)) {
            santa.addTag(ETIQUETA_AVISADO);
            anunciarCerca(level, santa.position(), Component.literal("🎅 Papá Noel se irá en 1 minuto. ¡Corre a por tus galletas!")
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    private static long tickSalida(WanderingTrader santa) {
        for (String etiqueta : santa.getTags()) {
            if (etiqueta.startsWith(PREFIJO_SALIDA)) {
                try {
                    return Long.parseLong(etiqueta.substring(PREFIJO_SALIDA.length()));
                } catch (NumberFormatException ignorado) {
                    return 0L;
                }
            }
        }
        return 0L;
    }

    /** Empieza la despedida: deja de comerciar y sube al cielo entre copos. */
    public static void iniciarSalida(WanderingTrader santa) {
        if (SALIENDO.containsKey(santa) || santa.isRemoved()) {
            return;
        }
        if (santa.getTradingPlayer() instanceof ServerPlayer jugador) {
            jugador.closeContainer();
        }
        santa.setTradingPlayer(null);
        BAJANDO.remove(santa);
        santa.getNavigation().stop();
        santa.addEffect(new MobEffectInstance(MobEffects.LEVITATION, DURACION_SALIDA + 10, 2, false, false));
        SALIENDO.put(santa, DURACION_SALIDA);
        if (santa.level() instanceof ServerLevel level) {
            level.playSound(null, santa.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.0F, 1.2F);
            anunciarCerca(level, santa.position(), Component.literal("🎅 ¡Feliz Navidad a todos! Papá Noel se despide…")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
    }

    private static void tickSalida(WanderingTrader santa, ServerLevel level) {
        int restante = SALIENDO.get(santa) - 1;
        Vec3 pos = santa.position();
        particulas(level, ParticleTypes.SNOWFLAKE, pos.add(0, 1.0, 0), 6, 0.5, 0.8, 0.5, 0.02);
        particulas(level, ParticleTypes.END_ROD, pos, 2, 0.3, 0.1, 0.3, 0.02);
        if (restante % 10 == 0) {
            level.playSound(null, santa.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.8F,
                    MELODIA_TONOS[(restante / 10) % MELODIA_TONOS.length]);
        }
        if (restante > 0) {
            SALIENDO.put(santa, restante);
            return;
        }
        // Fin: "puf" final y desaparece, junto con sus llamas si venía con ellas.
        efectoAparicion(level, pos);
        for (TraderLlama llama : level.getEntitiesOfClass(TraderLlama.class, santa.getBoundingBox().inflate(16.0))) {
            if (llama.getLeashHolder() == santa) {
                efectoAparicion(level, llama.position());
                llama.discard();
            }
        }
        SALIENDO.remove(santa);
        CARGADOS.remove(santa);
        santa.discard();
    }

    /** Hace que todos los Papá Noel cargados se despidan (al terminar el evento o por comando). */
    public static int despedirTodos() {
        int n = 0;
        for (WanderingTrader santa : List.copyOf(CARGADOS)) {
            if (!SALIENDO.containsKey(santa)) {
                iniciarSalida(santa);
                n++;
            }
        }
        return n;
    }

    public static int cantidad() {
        return CARGADOS.size();
    }

    // ---- Visita automática ---------------------------------------------------------------

    private static void visitaAutomatica(MinecraftServer server) {
        ConfigEvento config = PastaLandEventos.config();
        if (!GestorEvento.activo() || !config.papaNoelActivo || config.papaNoelVisitaCadaMinutos <= 0) {
            ticksDesdeVisita = 0;
            return;
        }
        ticksDesdeVisita += 20;
        if (ticksDesdeVisita < config.papaNoelVisitaCadaMinutos * 1200 || !CARGADOS.isEmpty()) {
            return;
        }
        List<ServerPlayer> candidatos = new ArrayList<>();
        for (ServerPlayer jugador : server.overworld().players()) {
            if (!jugador.isSpectator()) candidatos.add(jugador);
        }
        if (candidatos.isEmpty()) {
            return;
        }
        // Prioriza a quien hace más tiempo que no recibe visita, para repartirla entre todos.
        long ahora = server.overworld().getGameTime();
        candidatos.sort((a, b) -> Long.compare(ULTIMA_VISITA.getOrDefault(a.getUUID(), 0L), ULTIMA_VISITA.getOrDefault(b.getUUID(), 0L)));
        ServerPlayer elegido = candidatos.getFirst();
        if (invocarCerca(elegido) != null) {
            ULTIMA_VISITA.put(elegido.getUUID(), ahora);
            server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                    .append(Component.literal("🎅 ¡Papá Noel ha llegado cerca de ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(elegido.getGameProfile().name()).withStyle(ChatFormatting.GOLD))
                    .append(Component.literal("! Cambia 1 cubo de leche por galletas de Papá Noel durante "
                            + config.papaNoelMinutos + " minutos.").withStyle(ChatFormatting.WHITE)), false);
        }
    }

    // ---- Efectos ------------------------------------------------------------------------

    private static void efectoAparicion(ServerLevel level, Vec3 pos) {
        Vec3 centro = pos.add(0, 1.0, 0);
        particulas(level, ParticleTypes.CLOUD, centro, 25, 0.5, 0.7, 0.5, 0.05);
        particulas(level, ParticleTypes.SNOWFLAKE, centro, 50, 0.8, 1.0, 0.8, 0.08);
        particulas(level, ParticleTypes.TOTEM_OF_UNDYING, centro, 40, 0.4, 0.8, 0.4, 0.35);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 1.0F);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.7F, 1.5F);
    }

    private static void melodia(ServerLevel level, Vec3 pos) {
        int base = GestorEvento.tick();
        for (int i = 0; i < MELODIA_TICKS.length; i++) {
            SONIDOS.add(new SonidoProgramado(base + 4 + MELODIA_TICKS[i], level, pos, SoundEvents.NOTE_BLOCK_BELL, MELODIA_TONOS[i]));
        }
    }

    private static void procesarSonidos(int tick) {
        for (Iterator<SonidoProgramado> it = SONIDOS.iterator(); it.hasNext(); ) {
            SonidoProgramado s = it.next();
            if (s.tick() <= tick) {
                s.level().playSound(null, s.pos().x, s.pos().y, s.pos().z, s.sonido(), SoundSource.RECORDS, 1.0F, s.tono());
                it.remove();
            }
        }
    }

    private static void particulas(ServerLevel level, ParticleOptions tipo, Vec3 pos, int cantidad,
                                   double dx, double dy, double dz, double velocidad) {
        level.sendParticles(tipo, pos.x, pos.y, pos.z, cantidad, dx, dy, dz, velocidad);
    }

    private static void anunciarCerca(ServerLevel level, Vec3 pos, Component mensaje) {
        for (ServerPlayer jugador : level.players()) {
            if (jugador.position().distanceToSqr(pos) <= RADIO_AVISOS * RADIO_AVISOS) {
                jugador.connection.send(new ClientboundSetActionBarTextPacket(mensaje));
            }
        }
    }

    /** Al apagar el servidor: limpia el estado en memoria (las etiquetas quedan guardadas en las entidades). */
    public static void reiniciar() {
        CARGADOS.clear();
        BAJANDO.clear();
        SALIENDO.clear();
        SONIDOS.clear();
        ticksDesdeVisita = 0;
    }
}

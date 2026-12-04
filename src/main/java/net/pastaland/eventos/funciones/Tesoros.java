package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.datos.DatosEvento.Tesoro;
import net.pastaland.eventos.evento.GestorEvento;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Búsqueda del tesoro: cada día se esconden unos cofres por el mapa y el chat da pistas (dirección, distancia
 * al spawn y bioma). Cerca de uno, la barra de acción avisa. Quien más encuentra en la semana gana un premio.
 * <p>
 * Los cofres son piezas temporales: solo existen mientras hay alguien cerca, así que no cargan chunks.
 */
public final class Tesoros {

    private static final DustParticleOptions ORO = new DustParticleOptions(0xFFD34A, 1.2F);

    private static final class Pieza {
        final Interaction caja;
        final List<Display> partes = new ArrayList<>();
        final ServerLevel level;

        Pieza(Interaction caja, ServerLevel level) {
            this.caja = caja;
            this.level = level;
        }
    }

    /** Cofre visible de cada tesoro del día (por índice). */
    private static final Map<Integer, Pieza> PIEZAS = new HashMap<>();

    private Tesoros() {
    }

    private static boolean activos() {
        return GestorEvento.activo() && PastaLandEventos.config().busquedaTesoro;
    }

    // ---- Tick ------------------------------------------------------------------------------

    public static void alTick(MinecraftServer server, int tick) {
        if (!activos()) {
            quitarPiezas();
            return;
        }
        if (tick % 10 == 0) brillar();
        if (tick % 20 != 0) return;
        DatosEvento d = DatosEvento.get();
        if (!d.tesorosDia.equals(Misiones.hoy())) generar(server);
        premiarSemanas(server, false);

        ServerLevel level = server.overworld();
        for (int i = 0; i < d.tesoros.size(); i++) {
            Tesoro t = d.tesoros.get(i);
            Pieza p = PIEZAS.get(i);
            if (!t.encontradoPor().isEmpty()) {
                if (p != null) quitar(PIEZAS.remove(i));
                continue;
            }
            ServerPlayer cerca = Lugares.jugadorCerca(level, t.x(), t.z(), 48);
            if (cerca != null && p == null) {
                Vec3 suelo = Lugares.suelo(level, t.x(), t.z());
                if (suelo != null) PIEZAS.put(i, crear(level, suelo));
            } else if (p != null && Lugares.jugadorCerca(level, t.x(), t.z(), 96) == null) {
                quitar(PIEZAS.remove(i));
            }
            // "Frío, caliente": quien está muy cerca recibe un aviso.
            for (ServerPlayer j : level.players()) {
                double dx = j.getX() - t.x(), dz = j.getZ() - t.z();
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > 30 || j.isSpectator()) continue;
                String texto = dist < 8 ? "✦ ¡El tesoro " + (i + 1) + " está aquí mismo!" : dist < 16 ? "✦ Tesoro " + (i + 1) + ": ¡caliente!"
                        : "✦ Tesoro " + (i + 1) + ": tibio…";
                j.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(texto).withStyle(ChatFormatting.GOLD)));
            }
        }
    }

    private static void brillar() {
        for (Pieza p : PIEZAS.values()) {
            Vec3 c = p.caja.position();
            p.level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1.0, c.z, 1, 0.2, 0.15, 0.2, 0.01);
            p.level.sendParticles(ORO, c.x, c.y + 0.6, c.z, 2, 0.35, 0.3, 0.35, 0.0);
        }
    }

    // ---- Tesoros del día -------------------------------------------------------------------

    private static void generar(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        quitarPiezas();
        d.tesoros.clear();
        ServerLevel level = server.overworld();
        RandomSource r = level.getRandom();
        BlockPos spawn = Lugares.spawn(server);
        int radio = PastaLandEventos.config().tesorosRadio;
        for (int n = 0; n < PastaLandEventos.config().tesorosPorDia; n++) {
            int[] p = Lugares.puntoAlAzar(r, spawn, 100, radio);
            for (int intento = 0; intento < 12; intento++) {
                var bioma = level.getBiome(new BlockPos(p[0], 64, p[1]));
                if (!bioma.is(BiomeTags.IS_OCEAN) && !bioma.is(BiomeTags.IS_RIVER) && !bioma.is(BiomeTags.IS_DEEP_OCEAN)) break;
                p = Lugares.puntoAlAzar(r, spawn, 100, radio);
            }
            d.tesoros.add(new Tesoro(p[0], p[1], "", ""));
        }
        d.tesorosDia = Misiones.hoy();
        DatosEvento.marcar();
        for (ServerPlayer j : server.getPlayerList().getPlayers()) j.sendSystemMessage(lista(j));
    }

    /** Pistas de hoy y ranking de la semana. */
    public static Component lista(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        MutableComponent m = GestorEvento.prefijo().append(Component.literal("🧭 Búsqueda del tesoro de hoy").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (!activos()) return m.append(Component.literal("\n No está activa ahora mismo.").withStyle(ChatFormatting.GRAY));
        ServerLevel level = j.level().getServer().overworld();
        for (int i = 0; i < d.tesoros.size(); i++) {
            Tesoro t = d.tesoros.get(i);
            m.append(Component.literal("\n " + (i + 1) + ". ").withStyle(ChatFormatting.GRAY));
            if (t.encontradoPor().isEmpty()) m.append(Lugares.pista(level, t.x(), t.z()));
            else m.append(Component.literal("✔ encontrado por " + Lugares.nombre(t.encontradoPor())).withStyle(ChatFormatting.DARK_GREEN));
        }
        List<Map.Entry<String, Integer>> top = ranking(semana());
        m.append(Component.literal("\n Esta semana: ").withStyle(ChatFormatting.GRAY));
        if (top.isEmpty()) m.append(Component.literal("nadie encontró ninguno todavía").withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < Math.min(3, top.size()); i++) {
            m.append(Component.literal((i > 0 ? ", " : "") + Lugares.nombre(top.get(i).getKey()) + " (" + top.get(i).getValue() + ")")
                    .withStyle(i == 0 ? ChatFormatting.GOLD : ChatFormatting.WHITE));
        }
        return m.append(Component.literal("\n Quien más encuentre en la semana gana la Brújula del Cazatesoros.").withStyle(ChatFormatting.DARK_GRAY));
    }

    // ---- Encontrar ---------------------------------------------------------------------------

    public static boolean alInteractuar(ServerPlayer j, Entity e) {
        if (!(e instanceof Interaction caja)) return false;
        for (Map.Entry<Integer, Pieza> en : PIEZAS.entrySet()) {
            if (en.getValue().caja != caja) continue;
            encontrar(j, en.getKey());
            return true;
        }
        return false;
    }

    private static void encontrar(ServerPlayer j, int i) {
        DatosEvento d = DatosEvento.get();
        if (i >= d.tesoros.size()) return;
        Tesoro t = d.tesoros.get(i);
        if (!t.encontradoPor().isEmpty()) return;
        String id = j.getUUID().toString();
        d.tesoros.set(i, new Tesoro(t.x(), t.z(), t.pista(), id));
        d.nombres.put(id, j.getGameProfile().name());
        d.tesorosSemana.computeIfAbsent(semana(), k -> new HashMap<>()).merge(id, 1, Integer::sum);
        DatosEvento.marcar();
        Pieza p = PIEZAS.remove(i);
        Vec3 pos = p != null ? p.caja.position() : j.position();
        if (p != null) quitar(p);

        ServerLevel level = (ServerLevel) j.level();
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.5, pos.z, 40, 0.4, 0.4, 0.4, 0.3);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 1.2F);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.CHEST_OPEN, SoundSource.PLAYERS, 1F, 0.9F);

        List<ItemStack> premio = new ArrayList<>(Premios.contenidoRegalo(j.getRandom()));
        premio.add(new ItemStack(Items.EMERALD, 3 + j.getRandom().nextInt(4)));
        if (j.getRandom().nextInt(4) == 0) premio.add(new ItemStack(Items.DIAMOND));
        Premios.dar(j, Premios.saco("Tesoro escondido", premio));
        Estadisticas.sumar(j, Estadisticas.TESOROS, 1);
        BuenosMalos.ajustar(j.getUUID(), j.getGameProfile().name(), true, 1);

        long quedan = d.tesoros.stream().filter(x -> x.encontradoPor().isEmpty()).count();
        j.level().getServer().getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🧭 " + j.getGameProfile().name()).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" encontró el tesoro " + (i + 1) + ". ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(quedan == 0 ? "¡No queda ninguno hasta mañana!" : "Quedan " + quedan + " (/navidad tesoros).")
                        .withStyle(ChatFormatting.GRAY)), false);
    }

    // ---- Premio semanal --------------------------------------------------------------------

    /** Semanas de 7 días contadas desde el inicio del evento (antes eran ISO y la primera podía durar 1 día). */
    public static String semana() {
        var cfg = PastaLandEventos.config();
        var inicio = cfg.inicioDelEvento();
        long dias = java.time.temporal.ChronoUnit.DAYS.between(inicio, cfg.ahora().toLocalDate());
        return inicio.getYear() + "-S" + (dias / 7 + 1);
    }

    private static List<Map.Entry<String, Integer>> ranking(String semana) {
        return DatosEvento.get().tesorosSemana.getOrDefault(semana, Map.of()).entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())).toList();
    }

    /** Paga las semanas ya terminadas; con {@code tambienLaActual} (al acabar el evento) también la que está en curso. */
    public static void premiarSemanas(MinecraftServer server, boolean tambienLaActual) {
        DatosEvento d = DatosEvento.get();
        String actual = semana();
        for (String s : List.copyOf(d.tesorosSemana.keySet())) {
            if ((s.equals(actual) && !tambienLaActual) || d.tesorosSemanasPremiadas.contains(s)) continue;
            d.tesorosSemanasPremiadas.add(s);
            DatosEvento.marcar();
            List<Map.Entry<String, Integer>> top = ranking(s);
            if (top.isEmpty()) continue;
            String ganador = top.get(0).getKey();
            Lugares.entregar(server, ganador, brujula(s, top.get(0).getValue()));
            Lugares.entregar(server, ganador, new ItemStack(Items.DIAMOND, 2));
            Lugares.entregar(server, ganador, new ItemStack(Items.GOLDEN_APPLE, 2));
            server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                    .append(Component.literal("🧭 Cazatesoros de la semana: ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(Lugares.nombre(ganador)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    .append(Component.literal(" con " + top.get(0).getValue() + " tesoros. ¡Gana la Brújula del Cazatesoros!")
                            .withStyle(ChatFormatting.WHITE)), false);
        }
    }

    private static ItemStack brujula(String semana, int cantidad) {
        ItemStack s = new ItemStack(Items.COMPASS);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Brújula del Cazatesoros")
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true)));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Semana " + semana + " · " + cantidad + " tesoros").withStyle(ChatFormatting.YELLOW),
                Component.literal("PastaLand · Navidad").withStyle(ChatFormatting.GRAY))));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    // ---- Piezas ------------------------------------------------------------------------------

    private static Pieza crear(ServerLevel level, Vec3 suelo) {
        Interaction caja = Piezas.interaccion(level, suelo, 0.9F, 0.9F);
        Pieza p = new Pieza(caja, level);
        Quaternionf q = new Quaternionf().rotationY(level.getRandom().nextFloat() * (float) Math.PI);
        var barril = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, net.minecraft.core.Direction.UP);
        p.partes.add(Piezas.bloque(level, suelo, barril, new Vector3f(0F, 0.38F, 0F), new Vector3f(0.75F), q, false));
        var oro = Blocks.GOLD_BLOCK.defaultBlockState();
        p.partes.add(Piezas.bloque(level, suelo, oro, new Vector3f(0F, 0.2F, 0F), new Vector3f(0.78F, 0.08F, 0.78F), q, false));
        p.partes.add(Piezas.bloque(level, suelo, oro, new Vector3f(0F, 0.56F, 0F), new Vector3f(0.78F, 0.08F, 0.78F), q, false));
        p.partes.add(Piezas.bloque(level, suelo, Blocks.REDSTONE_BLOCK.defaultBlockState(), new Vector3f(0F, 0.78F, 0F),
                new Vector3f(0.16F, 0.1F, 0.16F), q, true));
        for (Display parte : p.partes) Piezas.anadir(level, parte);
        Piezas.anadir(level, caja);
        return p;
    }

    private static void quitar(Pieza p) {
        if (p == null) return;
        p.partes.forEach(Piezas::quitar);
        Piezas.quitar(p.caja);
    }

    /** Para el OP: esconde tesoros nuevos en el próximo segundo. */
    public static void regenerar() {
        DatosEvento.get().tesorosDia = "";
    }

    public static void quitarPiezas() {
        PIEZAS.values().forEach(Tesoros::quitar);
        PIEZAS.clear();
    }
}

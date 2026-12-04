package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Regalos: cajas con lazo hechas de bloques vanilla que se abren con clic derecho.
 * Aparecen escondidos cerca de los jugadores, caen del trineo de Papá Noel o los da la Noche del Krampus.
 */
public final class Regalos {

    private static final BlockState[] CAJAS = {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.GREEN_CONCRETE.defaultBlockState(),
            Blocks.BLUE_CONCRETE.defaultBlockState(), Blocks.PURPLE_CONCRETE.defaultBlockState(), Blocks.WHITE_CONCRETE.defaultBlockState()};
    private static final BlockState[] LAZOS = {Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.WHITE_WOOL.defaultBlockState(),
            Blocks.RED_WOOL.defaultBlockState(), Blocks.YELLOW_WOOL.defaultBlockState(), Blocks.RED_CONCRETE.defaultBlockState()};
    /** Ticks que dura un regalo escondido antes de desaparecer. */
    private static final int VIDA_ESCONDIDO = 20 * 60 * 15;

    private static final class Regalo {
        final Interaction caja;
        final List<Display> partes = new ArrayList<>();
        final ServerLevel level;
        int vida;
        double sueloY;
        boolean cayendo;
        String motivo;

        Regalo(Interaction caja, ServerLevel level) {
            this.caja = caja;
            this.level = level;
        }
    }

    private static final Map<Interaction, Regalo> REGALOS = new IdentityHashMap<>();
    private static final Map<UUID, Integer> PROXIMO = new HashMap<>();
    /** Última posición y segundo en que cada jugador se movió de verdad (para no premiar a quien está AFK). */
    private static final Map<UUID, Vec3> ULTIMA_POS = new HashMap<>();
    private static final Map<UUID, Integer> ULTIMO_MOVIMIENTO = new HashMap<>();
    private static int segundos = 0;
    /** Segundos sin moverse a partir de los cuales se considera que el jugador está AFK. */
    private static final int AFK = 5 * 60;

    private Regalos() {
    }

    /** Crea un regalo apoyado en el suelo (o cayendo desde {@code y} si {@code cayendo}). */
    public static void crear(ServerLevel level, Vec3 suelo, double alturaInicial, int vida, String motivo) {
        RandomSource r = level.getRandom();
        boolean cae = alturaInicial > suelo.y + 0.5;
        Vec3 pos = new Vec3(suelo.x, cae ? alturaInicial : suelo.y, suelo.z);
        Interaction caja = Piezas.interaccion(level, pos, 0.8F, 0.75F);
        Regalo regalo = new Regalo(caja, level);
        regalo.vida = vida;
        regalo.sueloY = suelo.y;
        regalo.cayendo = cae;
        regalo.motivo = motivo;

        float giro = r.nextFloat() * (float) Math.PI;
        Quaternionf q = new Quaternionf().rotationY(giro);
        BlockState color = CAJAS[r.nextInt(CAJAS.length)];
        BlockState lazo = LAZOS[r.nextInt(LAZOS.length)];
        if (lazo.getBlock() == color.getBlock()) lazo = Blocks.GOLD_BLOCK.defaultBlockState();
        Vector3f centro = new Vector3f(0F, 0.3F, 0F);
        regalo.partes.add(Piezas.bloque(level, pos, color, centro, new Vector3f(0.6F), q, false));
        regalo.partes.add(Piezas.bloque(level, pos, lazo, centro, new Vector3f(0.62F, 0.62F, 0.12F), q, false));
        regalo.partes.add(Piezas.bloque(level, pos, lazo, centro, new Vector3f(0.12F, 0.62F, 0.62F), q, false));
        Quaternionf q2 = new Quaternionf(q).rotateY((float) Math.PI / 4);
        regalo.partes.add(Piezas.bloque(level, pos, lazo, new Vector3f(0F, 0.66F, 0F), new Vector3f(0.28F, 0.14F, 0.1F), q2, false));
        regalo.partes.add(Piezas.bloque(level, pos, lazo, new Vector3f(0F, 0.66F, 0F), new Vector3f(0.1F, 0.14F, 0.28F), q2, false));
        for (Display d : regalo.partes) Piezas.sinPaquete(d);
        // Versión 3D para quien tiene el paquete de recursos.
        regalo.partes.add(Piezas.modelo(level, pos, "regalo_" + r.nextInt(5), new Vector3f(0F, 0.4F, 0F), q, 0.8F, false));
        for (Display d : regalo.partes) {
            d.setPosRotInterpolationDuration(2);
            Piezas.anadir(level, d);
        }
        Piezas.anadir(level, caja);
        REGALOS.put(caja, regalo);
    }

    /** Clic en una caja: si es un regalo, lo abre. Devuelve true si lo era. */
    public static boolean alInteractuar(ServerPlayer jugador, Entity entidad) {
        if (!(entidad instanceof Interaction caja)) return false;
        Regalo regalo = REGALOS.get(caja);
        if (regalo == null) return false;
        if (regalo.cayendo) return true;
        abrir(jugador, regalo);
        return true;
    }

    private static void abrir(ServerPlayer jugador, Regalo regalo) {
        quitar(regalo);
        REGALOS.remove(regalo.caja);
        ServerLevel level = regalo.level;
        Vec3 pos = regalo.caja.position().add(0, 0.4, 0);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y, pos.z, 30, 0.3, 0.3, 0.3, 0.25);
        level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 20, 0.4, 0.4, 0.4, 0.05);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.4F);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.6F);

        List<ItemStack> contenido = Premios.contenidoRegalo(level.getRandom());
        contenido.forEach(stack -> Premios.dar(jugador, stack));
        String uuid = jugador.getUUID().toString();
        DatosEvento datos = DatosEvento.get();
        datos.nombres.put(uuid, jugador.getGameProfile().name());
        int total = DatosEvento.sumar(datos.regalosEncontrados, uuid, 1);
        Estadisticas.sumar(jugador, Estadisticas.REGALOS, 1);
        jugador.sendSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎁 ¡Regalo abierto! ").withStyle(ChatFormatting.GREEN))
                .append(Calendario.describir(contenido).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" (llevas " + total + ")").withStyle(ChatFormatting.GRAY)));
    }

    // ---- Tick ---------------------------------------------------------------------------

    public static void alTick(MinecraftServer server, int tick) {
        for (Iterator<Regalo> it = REGALOS.values().iterator(); it.hasNext(); ) {
            Regalo r = it.next();
            if (r.cayendo) {
                caer(r);
            } else if (--r.vida <= 0 || r.caja.isRemoved()) {
                quitar(r);
                it.remove();
            } else if (tick % 10 == 0) {
                Vec3 p = r.caja.position();
                r.level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 0.9, p.z, 1, 0.15, 0.1, 0.15, 0.01);
            }
        }
        if (tick % 20 == 0) esconder(server);
    }

    private static void caer(Regalo r) {
        Vec3 p = r.caja.position();
        double y = Math.max(r.sueloY, p.y - 0.25);
        mover(r, new Vec3(p.x, y, p.z));
        r.level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + 0.4, p.z, 1, 0.1, 0.1, 0.1, 0.0);
        if (y <= r.sueloY) {
            r.cayendo = false;
            r.level.sendParticles(ParticleTypes.CLOUD, p.x, r.sueloY + 0.2, p.z, 8, 0.3, 0.05, 0.3, 0.02);
        }
    }

    private static void mover(Regalo r, Vec3 pos) {
        r.caja.snapTo(pos.x, pos.y, pos.z);
        for (Display d : r.partes) d.snapTo(pos.x, pos.y, pos.z);
    }

    private static void quitar(Regalo r) {
        r.partes.forEach(Piezas::quitar);
        Piezas.quitar(r.caja);
    }

    /** Cada cierto tiempo esconde un regalo cerca de cada jugador. */
    private static void esconder(MinecraftServer server) {
        if (!GestorEvento.activo() || !PastaLandEventos.config().regalosEscondidos) return;
        int cada = PastaLandEventos.config().regalosCadaMinutos * 60;
        segundos++;
        ServerLevel level = server.overworld();
        for (ServerPlayer jugador : level.players()) {
            if (jugador.isSpectator()) continue;
            Vec3 antes = ULTIMA_POS.get(jugador.getUUID());
            if (antes == null || antes.distanceToSqr(jugador.position()) > 16) {
                ULTIMA_POS.put(jugador.getUUID(), jugador.position());
                ULTIMO_MOVIMIENTO.put(jugador.getUUID(), segundos);
            }
            if (segundos - ULTIMO_MOVIMIENTO.getOrDefault(jugador.getUUID(), segundos) > AFK) continue;
            int quedan = PROXIMO.merge(jugador.getUUID(), -1, Integer::sum);
            if (quedan > 0) continue;
            PROXIMO.put(jugador.getUUID(), cada);
            Vec3 sitio = buscarSitio(level, jugador, 18, 40);
            if (sitio == null) continue;
            crear(level, sitio, sitio.y, VIDA_ESCONDIDO, "escondido");
            jugador.connection.send(new ClientboundSetActionBarTextPacket(
                    Component.literal("🎁 Hay un regalo escondido cerca de ti…").withStyle(ChatFormatting.GOLD)));
        }
    }

    /** Un punto de suelo firme, al aire libre y sin agua, a cierta distancia del jugador. */
    public static Vec3 buscarSitio(ServerLevel level, ServerPlayer jugador, int min, int max) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 20; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            int d = min + r.nextInt(max - min + 1);
            BlockPos base = BlockPos.containing(jugador.getX() + Math.cos(ang) * d, 0, jugador.getZ() + Math.sin(ang) * d);
            if (!level.isLoaded(base)) continue;
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base);
            BlockState debajo = level.getBlockState(pos.below());
            if (!level.getFluidState(pos.below()).isEmpty() || !debajo.isSolidRender()) continue;
            BlockState aqui = level.getBlockState(pos);
            double y = pos.getY() + (aqui.is(Blocks.SNOW) ? 0.125 * aqui.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) : 0);
            return new Vec3(pos.getX() + 0.5, y, pos.getZ() + 0.5);
        }
        return null;
    }

    public static int cantidad() {
        return REGALOS.size();
    }

    public static void quitarTodos() {
        REGALOS.values().forEach(Regalos::quitar);
        REGALOS.clear();
    }
}

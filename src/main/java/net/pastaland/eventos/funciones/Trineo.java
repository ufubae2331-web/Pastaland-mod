package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.GestorEvento;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * El trineo de Papá Noel: una vez por noche cruza el cielo tirado por renos (hecho con bloques vanilla)
 * y va soltando regalos que caen al suelo.
 */
public final class Trineo {

    public static final String ETIQUETA = "pastaland_trineo";
    private static final double VELOCIDAD = 0.55;
    private static final int RECORRIDO = 260;

    private static final List<Display> PARTES = new ArrayList<>();
    /** Los renos 3D (y la luz de Rudolph): suben y bajan al galopar. */
    private static final List<Display> RENOS = new ArrayList<>();
    private static final List<java.util.function.Function<Float, Matrix4f>> POSE = new ArrayList<>();
    private static ServerLevel level;
    private static Vec3 pos;
    private static Vec3 dir;
    private static int ticks = 0;
    private static long diaHecho = -1;

    private Trineo() {
    }

    public static boolean enVuelo() {
        return !PARTES.isEmpty();
    }

    /** Lanza el trineo sobre un jugador al azar. */
    public static boolean lanzar(MinecraftServer server) {
        if (enVuelo()) return false;
        ServerLevel lv = server.overworld();
        List<ServerPlayer> jugadores = lv.players().stream().filter(j -> !j.isSpectator()).toList();
        if (jugadores.isEmpty()) return false;
        ServerPlayer j = jugadores.get(lv.getRandom().nextInt(jugadores.size()));
        double ang = lv.getRandom().nextDouble() * Math.PI * 2;
        dir = new Vec3(Math.cos(ang), 0, Math.sin(ang));
        int suelo = lv.getHeight(Heightmap.Types.MOTION_BLOCKING, j.getBlockX(), j.getBlockZ());
        double y = Math.min(Math.max(suelo, j.getY()) + 28, lv.getMaxY() - 5);
        pos = new Vec3(j.getX(), y, j.getZ()).subtract(dir.scale(RECORRIDO / 2.0));
        level = lv;
        ticks = 0;
        construir();
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🛷 ¡Mirad al cielo! Papá Noel pasa en su trineo cerca de ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(j.getGameProfile().name()).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" y va soltando regalos.").withStyle(ChatFormatting.WHITE)), false);
        return true;
    }

    private static void construir() {
        // Ejes locales: +z = hacia delante (dirección de vuelo), +x = izquierda.
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        BlockState rojo = Blocks.RED_CONCRETE.defaultBlockState();
        BlockState oro = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState blanco = Blocks.WHITE_WOOL.defaultBlockState();
        BlockState marron = Blocks.BROWN_CONCRETE.defaultBlockState();
        BlockState marronOsc = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState cuerda = Blocks.YELLOW_WOOL.defaultBlockState();
        // Trineo
        pieza(rojo, 0, 0.45F, 0, 1.4F, 0.6F, 2.2F, false);
        pieza(rojo, 0, 0.95F, -0.8F, 1.4F, 0.6F, 0.5F, false);
        pieza(oro, 0.62F, 0.05F, 0.1F, 0.12F, 0.12F, 2.6F, false);
        pieza(oro, -0.62F, 0.05F, 0.1F, 0.12F, 0.12F, 2.6F, false);
        pieza(oro, 0, 0.78F, 1.05F, 1.45F, 0.12F, 0.12F, false);
        // Papá Noel sentado
        pieza(rojo, 0, 1.2F, -0.2F, 0.6F, 0.7F, 0.45F, false);
        pieza(Blocks.PINK_TERRACOTTA.defaultBlockState(), 0, 1.75F, -0.2F, 0.42F, 0.42F, 0.42F, false);
        pieza(blanco, 0, 1.6F, -0.0F, 0.44F, 0.22F, 0.1F, false);
        pieza(rojo, 0, 2.05F, -0.2F, 0.44F, 0.2F, 0.44F, false);
        pieza(blanco, 0, 2.22F, -0.3F, 0.14F, 0.14F, 0.14F, false);
        // Saco de regalos
        pieza(Blocks.BROWN_WOOL.defaultBlockState(), 0.1F, 1.3F, -0.75F, 0.7F, 0.8F, 0.6F, false);
        // Dos parejas de renos
        for (int fila = 0; fila < 2; fila++) {
            float z = 2.6F + fila * 1.9F;
            for (int lado = -1; lado <= 1; lado += 2) {
                float x = lado * 0.5F;
                pieza(marron, x, 0.7F, z, 0.45F, 0.45F, 1.1F, false);             // cuerpo
                pieza(marron, x, 0.1F, z + 0.4F, 0.12F, 0.6F, 0.12F, false);       // patas
                pieza(marron, x, 0.1F, z - 0.4F, 0.12F, 0.6F, 0.12F, false);
                pieza(marron, x, 1.15F, z + 0.6F, 0.2F, 0.5F, 0.2F, false);        // cuello
                pieza(marron, x, 1.4F, z + 0.78F, 0.3F, 0.28F, 0.42F, false);      // cabeza
                pieza(marronOsc, x - 0.1F, 1.72F, z + 0.7F, 0.06F, 0.35F, 0.06F, false); // astas
                pieza(marronOsc, x + 0.1F, 1.72F, z + 0.7F, 0.06F, 0.35F, 0.06F, false);
                boolean rudolph = fila == 1 && lado == -1;
                pieza(rudolph ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState(),
                        x, 1.38F, z + 1.02F, 0.12F, 0.12F, 0.08F, rudolph);       // nariz
            }
            pieza(cuerda, 0, 0.85F, z - 0.9F, 0.06F, 0.06F, 1.3F, false);        // riendas
        }
        // Versión 3D (quien tiene el paquete de recursos ve esta en lugar de la de bloques).
        Quaternionf nada = new Quaternionf();
        PARTES.add(Piezas.modelo(level, pos, "trineo", new Vector3f(0, 1.0F, -0.1F), nada, 2F, false));
        RENOS.clear();
        POSE.clear();
        for (int fila = 0; fila < 2; fila++) {
            float z = 3.1F + fila * 2.3F;
            for (int lado = -1; lado <= 1; lado += 2) {
                boolean rudolph = fila == 1 && lado == -1;
                Display.ItemDisplay r = Piezas.modelo(level, pos, rudolph ? "rudolph" : "reno",
                        new Vector3f(lado * 0.42F, 0.55F, z), nada, 1.15F, false);
                PARTES.add(r);
                RENOS.add(r);
                Vector3f br = new Vector3f(lado * 0.42F, 0.55F, z);
                POSE.add(dy -> new Matrix4f().translate(br.x, br.y + dy, br.z).scale(1.15F).rotateY((float) Math.PI));
                if (rudolph) {
                    Display.BlockDisplay luz = Piezas.bloque(level, pos, Blocks.REDSTONE_BLOCK.defaultBlockState(),
                            new Vector3f(lado * 0.42F, 1.67F, z + 1.39F), 0.09F, true);
                    luz.addTag(net.pastaland.eventos.funciones.Duendes.SOLO_PAQUETE);
                    PARTES.add(luz);
                    RENOS.add(luz);
                    Vector3f bl = new Vector3f(lado * 0.42F, 1.67F, z + 1.39F);
                    POSE.add(dy -> new Matrix4f().translate(bl.x, bl.y + dy, bl.z).scale(0.09F).translate(-0.5F, -0.5F, -0.5F));
                }
            }
            Display.BlockDisplay riendas = Piezas.bloque(level, pos, Blocks.YELLOW_WOOL.defaultBlockState(),
                    new Vector3f(0, 1.0F, z - 1.15F), new Vector3f(0.05F, 0.05F, 1.6F), nada, false);
            riendas.addTag(net.pastaland.eventos.funciones.Duendes.SOLO_PAQUETE);
            PARTES.add(riendas);
        }
        for (Display d : PARTES) {
            d.addTag(ETIQUETA);
            d.setYRot(yaw);
            d.setPosRotInterpolationDuration(3);
            Piezas.anadir(level, d);
        }
    }

    private static void pieza(BlockState b, float x, float y, float z, float sx, float sy, float sz, boolean brilla) {
        PARTES.add(Piezas.sinPaquete(Piezas.bloque(level, pos, b, new Vector3f(x, y, z), new Vector3f(sx, sy, sz), new Quaternionf(), brilla)));
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (!enVuelo()) {
            ServerLevel lv = server.overworld();
            long hora = lv.getDayTime() % 24000;
            long dia = lv.getDayTime() / 24000;
            if (hora >= 15000 && hora < 15100 && dia != diaHecho && GestorEvento.activo() && PastaLandEventos.config().trineo) {
                diaHecho = dia;
                lanzar(server);
            }
            return;
        }
        ticks++;
        pos = pos.add(dir.scale(VELOCIDAD));
        if (tick % 2 == 0) {
            for (Display d : PARTES) d.snapTo(pos.x, pos.y, pos.z, d.getYRot(), 0F);
        }
        if (ticks % 4 == 0) {
            // Galope: cada pareja de renos sube y baja a destiempo.
            for (int i = 0; i < RENOS.size(); i++) {
                Display d = RENOS.get(i);
                boolean arriba = ((ticks / 4) + (i < RENOS.size() / 2 ? 0 : 1)) % 2 == 0;
                d.setTransformation(new com.mojang.math.Transformation(POSE.get(i).apply(arriba ? 0.14F : -0.14F)));
                d.setTransformationInterpolationDuration(4);
                d.setTransformationInterpolationDelay(0);
            }
        }
        Vec3 atras = pos.subtract(dir.scale(1.2));
        level.sendParticles(ParticleTypes.END_ROD, atras.x, atras.y + 0.4, atras.z, 3, 0.3, 0.2, 0.3, 0.02);
        level.sendParticles(ParticleTypes.SNOWFLAKE, atras.x, atras.y + 0.4, atras.z, 3, 0.4, 0.3, 0.4, 0.02);
        if (ticks % 12 == 0) {
            level.playSound(null, BlockPos.containing(pos), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 3.0F,
                    ticks % 24 == 0 ? 0.89F : 1.06F);
        }
        if (ticks % 30 == 15) soltarRegalo();
        if (ticks * VELOCIDAD >= RECORRIDO || !GestorEvento.activo()) {
            PARTES.forEach(Piezas::quitar);
            PARTES.clear();
            RENOS.clear();
            POSE.clear();
        }
    }

    private static void soltarRegalo() {
        BlockPos debajo = BlockPos.containing(pos);
        if (!level.isLoaded(debajo)) return;
        BlockPos suelo = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, debajo);
        if (!level.getFluidState(suelo.below()).isEmpty() || suelo.getY() >= pos.y) return;
        Regalos.crear(level, new Vec3(pos.x, suelo.getY(), pos.z), pos.y - 0.5, 20 * 60 * 10, "trineo");
    }
}

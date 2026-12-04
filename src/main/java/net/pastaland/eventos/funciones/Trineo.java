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
    /** Velocidad en los extremos del recorrido y en el centro (donde está el jugador): frena para que se vea bien. */
    private static final double VELOCIDAD = 0.55, VELOCIDAD_CENTRO = 0.28;
    /** Altura sobre el suelo del jugador: alto al llegar y al irse, bajo al pasar por encima. */
    private static final double ALTURA = 26, ALTURA_CENTRO = 11;
    private static final int RECORRIDO = 260;

    private static final List<Display> PARTES = new ArrayList<>();
    /** Los renos 3D (y la luz de Rudolph): suben y bajan al galopar. */
    private static final List<Display> RENOS = new ArrayList<>();
    private static final List<java.util.function.Function<Float, Matrix4f>> POSE = new ArrayList<>();
    /** Modelo de cada reno de RENOS (null para la luz de Rudolph): se alterna con su versión "_b" (patas recogidas). */
    private static final List<String> MODELO = new ArrayList<>();
    private static Vec3 inicio;
    private static double avance;
    private static double sueloRef;
    private static double sueloAqui;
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
        sueloRef = Math.max(suelo, j.getY());
        sueloAqui = sueloRef;
        inicio = new Vec3(j.getX(), sueloRef, j.getZ()).subtract(dir.scale(RECORRIDO / 2.0));
        avance = 0;
        pos = inicio.add(0, altura(0), 0);
        level = lv;
        ticks = 0;
        construir();
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🛷 ¡Mirad al cielo! Papá Noel pasa en su trineo cerca de ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(j.getGameProfile().name()).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" y va soltando regalos.").withStyle(ChatFormatting.WHITE)), false);
        return true;
    }

    /** Altura del trineo sobre el suelo de referencia según cuánto lleva recorrido (0..1). */
    private static double altura(double f) {
        double centro = Math.sin(Math.PI * Math.min(1, Math.max(0, f)));
        return ALTURA - (ALTURA - ALTURA_CENTRO) * centro * centro;
    }

    /** Aviso en la barra de acción a los que están cerca: hacia dónde mirar. */
    private static void avisarDireccion() {
        for (ServerPlayer j : level.players()) {
            if (j.isSpectator()) continue;
            Vec3 d = pos.subtract(j.getEyePosition());
            double dist = d.horizontalDistance();
            if (dist > 140) continue;
            // Ángulo del trineo respecto a hacia dónde mira el jugador (0 = delante, + = derecha).
            double angTrineo = Math.toDegrees(Math.atan2(-d.x, d.z));
            double rel = net.minecraft.util.Mth.wrapDegrees(angTrineo - j.getYRot());
            String donde;
            if (dist < 6) donde = "¡justo encima de ti! ↑";
            else if (Math.abs(rel) < 30) donde = "delante de ti ↑";
            else if (Math.abs(rel) > 150) donde = "detrás de ti ↓";
            else if (rel > 0) donde = rel < 90 ? "delante, a tu derecha →" : "detrás, a tu derecha →";
            else donde = rel > -90 ? "delante, a tu izquierda ←" : "detrás, a tu izquierda ←";
            j.displayClientMessage(Component.literal("❄ El trineo de Papá Noel: ").withStyle(ChatFormatting.WHITE)
                    .append(Component.literal(donde).withStyle(ChatFormatting.GOLD))
                    .append(Component.literal("  (" + Math.round(dist) + " bloques)").withStyle(ChatFormatting.GRAY)), true);
        }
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
        MODELO.clear();
        for (int fila = 0; fila < 2; fila++) {
            float z = 3.1F + fila * 2.3F;
            for (int lado = -1; lado <= 1; lado += 2) {
                boolean rudolph = fila == 1 && lado == -1;
                Display.ItemDisplay r = Piezas.modelo(level, pos, rudolph ? "rudolph" : "reno",
                        new Vector3f(lado * 0.42F, 0.55F, z), nada, 1.15F, false);
                PARTES.add(r);
                RENOS.add(r);
                MODELO.add(rudolph ? "rudolph" : "reno");
                Vector3f br = new Vector3f(lado * 0.42F, 0.55F, z);
                POSE.add(dy -> new Matrix4f().translate(br.x, br.y + dy, br.z).scale(1.15F).rotateY((float) Math.PI));
                if (rudolph) {
                    Display.BlockDisplay luz = Piezas.bloque(level, pos, Blocks.REDSTONE_BLOCK.defaultBlockState(),
                            new Vector3f(lado * 0.42F, 1.67F, z + 1.39F), 0.09F, true);
                    luz.addTag(net.pastaland.eventos.funciones.Duendes.SOLO_PAQUETE);
                    PARTES.add(luz);
                    RENOS.add(luz);
                    MODELO.add(null);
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
        double f = avance / RECORRIDO;
        double cerca = Math.sin(Math.PI * Math.min(1, f));
        avance += VELOCIDAD - (VELOCIDAD - VELOCIDAD_CENTRO) * cerca * cerca;
        // Nunca a menos de 9 bloques del terreno que tenga debajo (por si pasa sobre una montaña).
        if (ticks % 10 == 0) {
            BlockPos debajo = BlockPos.containing(pos);
            if (level.isLoaded(debajo)) sueloAqui = level.getHeight(Heightmap.Types.MOTION_BLOCKING, debajo.getX(), debajo.getZ());
        }
        Vec3 plano = inicio.add(dir.scale(avance));
        double objetivoY = Math.min(Math.max(sueloRef + altura(avance / RECORRIDO), sueloAqui + 9), level.getMaxY() - 5);
        double y = pos.y + Math.max(-0.25, Math.min(0.25, objetivoY - pos.y));
        pos = new Vec3(plano.x, y, plano.z);
        if (ticks % 20 == 0) avisarDireccion();
        if (tick % 2 == 0) {
            for (Display d : PARTES) d.snapTo(pos.x, pos.y, pos.z, d.getYRot(), 0F);
        }
        if (ticks % 4 == 0) {
            // Galope: cada pareja de renos sube y baja a destiempo.
            for (int i = 0; i < RENOS.size(); i++) {
                Display d = RENOS.get(i);
                boolean arriba = ((ticks / 4) + (i < RENOS.size() / 2 ? 0 : 1)) % 2 == 0;
                d.setTransformation(new com.mojang.math.Transformation(POSE.get(i).apply(arriba ? 0.14F : -0.14F)));
                // Arriba: patas estiradas (en el aire); abajo: recogidas. Así parece que galopan.
                String m = MODELO.get(i);
                if (m != null && d instanceof Display.ItemDisplay id) id.setItemStack(Piezas.modelo3d(arriba ? m : m + "_b"));
                d.setTransformationInterpolationDuration(4);
                d.setTransformationInterpolationDelay(0);
            }
        }
        Vec3 atras = pos.subtract(dir.scale(1.2));
        level.sendParticles(ParticleTypes.END_ROD, atras.x, atras.y + 0.4, atras.z, 3, 0.3, 0.2, 0.3, 0.02);
        level.sendParticles(ParticleTypes.SNOWFLAKE, atras.x, atras.y + 0.4, atras.z, 3, 0.4, 0.3, 0.4, 0.02);
        if (ticks % 12 == 0) {
            level.playSound(null, BlockPos.containing(pos), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 5.0F,
                    ticks % 24 == 0 ? 0.89F : 1.06F);
        }
        if (ticks % 30 == 15) soltarRegalo();
        if (avance >= RECORRIDO || !GestorEvento.activo()) {
            PARTES.forEach(Piezas::quitar);
            PARTES.clear();
            RENOS.clear();
            POSE.clear();
            MODELO.clear();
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

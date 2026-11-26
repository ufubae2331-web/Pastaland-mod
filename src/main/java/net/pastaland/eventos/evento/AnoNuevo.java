package net.pastaland.eventos.evento;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;
import net.pastaland.eventos.funciones.CieloNumeros;

import java.time.Month;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.List;
import java.util.UUID;

/**
 * Cuenta atrás de los últimos 10 segundos del 31 de diciembre y fuegos artificiales a medianoche.
 * Usa la hora real (zona horaria de la configuración), no la hora del juego.
 */
public final class AnoNuevo {

    /** Margen tras la medianoche en el que aún se celebra (por si el servidor arranca justo después). */
    private static final int MINUTOS_MARGEN = 10;
    private static final int[] COLORES = {0xFF1744, 0xFFD600, 0x00E676, 0x2979FF, 0xD500F9, 0xFFFFFF, 0xFF9100, 0x00E5FF};
    private static final FireworkExplosion.Shape[] FORMAS = {
            FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.STAR,
            FireworkExplosion.Shape.BURST, FireworkExplosion.Shape.SMALL_BALL
    };

    private record Lanzamiento(int tick, UUID jugador) {
    }

    private static final PriorityQueue<Lanzamiento> PENDIENTES = new PriorityQueue<>(Comparator.comparingInt(Lanzamiento::tick));
    private static int ultimoSegundoMostrado = -1;
    private static int tickActual = 0;
    /** Ticks que queda el año nuevo dibujado en el cielo. */
    private static int anoEnCielo = 0;
    private static int anoMostrado = 0;

    private AnoNuevo() {
    }

    static void alTick(MinecraftServer server, int tick) {
        tickActual = tick;
        CieloNumeros.alTick(server);
        if (anoEnCielo > 0) {
            anoEnCielo--;
            if (anoEnCielo % 10 == 0) {
                int[] colores = {0xFF3B3B, 0x3BFF6E, 0x3BA8FF, 0xFFD23C, 0xD23BFF};
                for (ServerPlayer j : server.getPlayerList().getPlayers()) {
                    CieloNumeros.dibujar(j, String.valueOf(anoMostrado), colores[(anoEnCielo / 10) % colores.length]);
                }
            }
        }
        procesarLanzamientos(server, tick);

        ConfigEvento config = PastaLandEventos.config();
        if (!config.celebrarAnoNuevo || !GestorEvento.activo()) {
            return;
        }
        ZonedDateTime ahora = config.ahora();
        int segundo = ahora.getSecond();
        if (segundo == ultimoSegundoMostrado) {
            return;
        }
        ultimoSegundoMostrado = segundo;

        if (ahora.getMonth() == Month.DECEMBER && ahora.getDayOfMonth() == 31
                && ahora.getHour() == 23 && ahora.getMinute() == 59 && segundo >= 50) {
            cuentaAtras(server, 60 - segundo);
        } else if (ahora.getMonth() == Month.JANUARY && ahora.getDayOfMonth() == 1
                && ahora.getHour() == 0 && ahora.getMinute() < MINUTOS_MARGEN
                && config.ultimoAnoCelebrado != ahora.getYear()) {
            config.ultimoAnoCelebrado = ahora.getYear();
            config.guardar();
            celebrar(server, ahora.getYear());
        }
    }

    private static void cuentaAtras(MinecraftServer server, int segundosRestantes) {
        Component texto = Component.literal("✦ " + segundosRestantes + " ✦").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        for (ServerPlayer jugador : server.getPlayerList().getPlayers()) {
            jugador.connection.send(new ClientboundSetActionBarTextPacket(texto));
            jugador.level().playSound(null, jugador.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.MASTER, 1.0F, 1.0F);
            if (PastaLandEventos.config().cuentaAtrasCielo) {
                CieloNumeros.dibujar(jugador, String.valueOf(segundosRestantes), 0xFFD23C);
            }
        }
    }

    /** Lanza la celebración. También la usa el comando de prueba de los OPs. */
    public static void celebrar(MinecraftServer server, int ano) {
        PastaLandEventos.LOGGER.info("¡Celebración de Año Nuevo {}!", ano);
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("¡Feliz Año Nuevo " + ano + "! Gracias por otro año en PastaLand. ✨")
                        .withStyle(ChatFormatting.GOLD)), false);
        if (PastaLandEventos.config().cuentaAtrasCielo) {
            anoMostrado = ano;
            anoEnCielo = 20 * 8;
        }
        int cohetes = PastaLandEventos.config().cohetesPorJugador;
        for (ServerPlayer jugador : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(jugador,
                    Component.literal("¡Feliz " + ano + "!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("PastaLand te desea un gran año").withStyle(ChatFormatting.YELLOW));
            jugador.level().playSound(null, jugador.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 1.0F, 1.0F);
            for (int i = 0; i < cohetes; i++) {
                // Repartidos durante ~6 segundos para que no exploten todos a la vez.
                PENDIENTES.add(new Lanzamiento(tickActual + 5 + i * 10, jugador.getUUID()));
            }
        }
    }

    private static void procesarLanzamientos(MinecraftServer server, int tick) {
        while (!PENDIENTES.isEmpty() && PENDIENTES.peek().tick() <= tick) {
            Lanzamiento lanzamiento = PENDIENTES.poll();
            ServerPlayer jugador = server.getPlayerList().getPlayer(lanzamiento.jugador());
            if (jugador != null && jugador.level() instanceof ServerLevel level) {
                lanzarCohete(level, jugador);
            }
        }
    }

    private static void lanzarCohete(ServerLevel level, ServerPlayer jugador) {
        RandomSource random = level.getRandom();
        int x = jugador.getBlockX() + random.nextInt(25) - 12;
        int z = jugador.getBlockZ() + random.nextInt(25) - 12;
        // Solo al aire libre: un cohete que choca contra un techo explota y haría daño al jugador.
        if (!level.canSeeSky(jugador.blockPosition().above())) {
            return;
        }
        BlockPos suelo = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
        double y = suelo.getY();

        int color = COLORES[random.nextInt(COLORES.length)];
        int brillo = COLORES[random.nextInt(COLORES.length)];
        FireworkExplosion explosion = new FireworkExplosion(
                FORMAS[random.nextInt(FORMAS.length)],
                IntList.of(color, brillo),
                IntList.of(0xFFFFFF),
                true,
                random.nextBoolean()
        );
        ItemStack cohete = new ItemStack(Items.FIREWORK_ROCKET);
        cohete.set(DataComponents.FIREWORKS, new Fireworks(1 + random.nextInt(2), List.of(explosion)));
        level.addFreshEntity(new FireworkRocketEntity(level, x + 0.5, y, z + 0.5, cohete));
    }
}

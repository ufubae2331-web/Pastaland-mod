package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Carreras de renos: un OP marca la salida y la meta; quien llegue antes a la meta montado en un
 * reno (caballo) gana.
 */
public final class Carreras {

    private enum Fase { NADA, LLAMADA, CUENTA, CARRERA }

    private static final double RADIO_SALIDA = 12;
    private static final double RADIO_META = 5;
    private static final int TIEMPO_MAXIMO = 20 * 60 * 4;

    private static Fase fase = Fase.NADA;
    private static int ticks = 0;
    private static final Set<UUID> CORREDORES = new LinkedHashSet<>();
    private static final List<UUID> LLEGADAS = new ArrayList<>();

    private Carreras() {
    }

    public static boolean enCurso() {
        return fase != Fase.NADA;
    }

    private static Vec3 centro(DatosEvento.Posicion p) {
        return new Vec3(p.x() + 0.5, p.y(), p.z() + 0.5);
    }

    public static String preparar(MinecraftServer server) {
        if (!net.pastaland.eventos.PastaLandEventos.config().carreras) return "Las carreras están desactivadas en el panel";
        DatosEvento d = DatosEvento.get();
        if (d.salidaCarrera == null || d.metaCarrera == null) return "Primero marca la salida y la meta con /pastaland carrera salida|meta";
        if (enCurso()) return "Ya hay una carrera en marcha";
        fase = Fase.LLAMADA;
        ticks = 20 * 30;
        CORREDORES.clear();
        LLEGADAS.clear();
        Vec3 s = centro(d.salidaCarrera);
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🦌 ¡Carrera de renos en 30 segundos! Ve a la salida (" + (int) s.x + ", " + (int) s.y + ", " + (int) s.z
                        + ") montado en tu reno.").withStyle(ChatFormatting.GOLD)), false);
        return null;
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (fase == Fase.NADA) return;
        DatosEvento d = DatosEvento.get();
        if (d.salidaCarrera == null || d.metaCarrera == null) {
            fase = Fase.NADA;
            return;
        }
        ServerLevel level = server.overworld();
        Vec3 salida = centro(d.salidaCarrera);
        Vec3 meta = centro(d.metaCarrera);
        if (tick % 5 == 0) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, salida.x, salida.y + 1, salida.z, 6, 2, 1.5, 2, 0);
            for (int i = 0; i < 6; i++) {
                level.sendParticles(ParticleTypes.END_ROD, meta.x, meta.y + i * 0.6, meta.z, 2, 0.4, 0.1, 0.4, 0.0);
            }
        }
        ticks--;
        switch (fase) {
            case LLAMADA -> {
                if (ticks % 200 == 0 && ticks > 0) anunciar(server, "🦌 La carrera empieza en " + ticks / 20 + " segundos");
                if (ticks <= 0) {
                    for (ServerPlayer j : level.players()) {
                        if (j.getVehicle() instanceof AbstractHorse && j.position().distanceTo(salida) <= RADIO_SALIDA) {
                            CORREDORES.add(j.getUUID());
                        }
                    }
                    if (CORREDORES.size() < 2) {
                        anunciar(server, "🦌 Hacen falta al menos 2 corredores montados en un reno en la salida. Carrera cancelada.");
                        fase = Fase.NADA;
                        return;
                    }
                    fase = Fase.CUENTA;
                    ticks = 60;
                }
            }
            case CUENTA -> {
                if (ticks % 20 == 0) {
                    int n = ticks / 20;
                    for (UUID id : CORREDORES) {
                        ServerPlayer j = server.getPlayerList().getPlayer(id);
                        if (j == null) continue;
                        GestorEvento.titulo(j, Component.literal(n > 0 ? String.valueOf(n) : "¡YA!")
                                .withStyle(n > 0 ? ChatFormatting.YELLOW : ChatFormatting.GREEN, ChatFormatting.BOLD), Component.empty());
                        Premios.sonar(j, SoundEvents.NOTE_BLOCK_PLING.value(), 1F, n > 0 ? 1F : 2F);
                    }
                }
                if (ticks <= 0) {
                    fase = Fase.CARRERA;
                    ticks = TIEMPO_MAXIMO;
                }
            }
            case CARRERA -> {
                for (UUID id : CORREDORES) {
                    if (LLEGADAS.contains(id)) continue;
                    ServerPlayer j = server.getPlayerList().getPlayer(id);
                    if (j == null) continue;
                    if (j.getVehicle() instanceof AbstractHorse && j.position().distanceTo(meta) <= RADIO_META) {
                        LLEGADAS.add(id);
                        int puesto = LLEGADAS.size();
                        anunciar(server, "🏁 " + j.getGameProfile().name() + " llega en " + puesto + "º lugar");
                        j.connection.send(new ClientboundSetActionBarTextPacket(Component.literal("🏁 ¡Puesto " + puesto + "!").withStyle(ChatFormatting.GOLD)));
                    } else if (tick % 20 == 0) {
                        j.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(
                                "🦌 Meta a " + (int) j.position().distanceTo(meta) + " bloques").withStyle(ChatFormatting.YELLOW)));
                    }
                }
                if (LLEGADAS.size() == CORREDORES.size() || ticks <= 0) terminar(server);
            }
            default -> {
            }
        }
    }

    private static void terminar(MinecraftServer server) {
        fase = Fase.NADA;
        if (LLEGADAS.isEmpty()) {
            anunciar(server, "🦌 Se acabó el tiempo y nadie llegó a la meta.");
            return;
        }
        UUID ganador = LLEGADAS.getFirst();
        ServerPlayer j = server.getPlayerList().getPlayer(ganador);
        String nombre = j != null ? j.getGameProfile().name() : "?";
        int v = DatosEvento.sumar(DatosEvento.get().victoriasCarrera, ganador.toString(), 1);
        DatosEvento.get().nombres.put(ganador.toString(), nombre);
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🏆 ¡" + nombre + " gana la carrera de renos! (" + v + " victoria" + (v == 1 ? "" : "s") + ")")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)), false);
        if (j != null) Estadisticas.sumar(j, Estadisticas.CARRERAS, 1);
        // Podio: 2 sacos al primero y 1 al segundo y al tercero.
        for (int i = 0; i < Math.min(3, LLEGADAS.size()); i++) {
            ServerPlayer p = server.getPlayerList().getPlayer(LLEGADAS.get(i));
            if (p == null) continue;
            for (int k = 0; k < (i == 0 ? 2 : 1); k++) Premios.dar(p, Premios.saco("Premio de la carrera de renos", Premios.contenidoRegalo(p.getRandom())));
        }
    }

    private static void anunciar(MinecraftServer server, String texto) {
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal(texto).withStyle(ChatFormatting.GOLD)), false);
    }
}

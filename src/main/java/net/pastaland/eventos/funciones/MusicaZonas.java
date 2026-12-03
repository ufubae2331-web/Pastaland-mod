package net.pastaland.eventos.funciones;

import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.evento.GorrosNavidad;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Música por zonas: villancicos suaves cerca de los duendes y del rincón de la foto (el árbol ya tiene la
 * suya). Fuera de esas zonas, silencio. Solo la oye quien tiene el paquete de recursos.
 */
public final class MusicaZonas {

    /** Quién está oyendo qué: jugador -> (tick en que termina la canción, canción). */
    private static final Map<UUID, int[]> OYENTES = new HashMap<>();
    private static int siguiente = 0;

    private MusicaZonas() {
    }

    private static boolean activa() {
        return GestorEvento.activo() && PastaLandEventos.config().musicaZonas;
    }

    public static void alTick(MinecraftServer server, int t) {
        if (t % 20 != 0) return;
        if (!activa()) {
            pararTodos(server);
            return;
        }
        ServerLevel level = server.overworld();
        List<Vec3> fuentes = new ArrayList<>(Duendes.posiciones());
        DatosEvento.Posicion foto = DatosEvento.get().foto;
        if (foto != null) fuentes.add(new Vec3(foto.x() + 0.5, foto.y() + 1, foto.z() + 0.5));
        DatosEvento.Posicion arbol = DatosEvento.get().arbol;

        for (ServerPlayer j : level.players()) {
            int[] estado = OYENTES.get(j.getUUID());
            boolean cercaArbol = arbol != null && j.distanceToSqr(arbol.x() + 0.5, arbol.y(), arbol.z() + 0.5) < 44 * 44;
            Vec3 fuente = null;
            double mejor = Double.MAX_VALUE;
            for (Vec3 f : fuentes) {
                double d = j.position().distanceToSqr(f);
                if (d < mejor) {
                    mejor = d;
                    fuente = f;
                }
            }
            if (cercaArbol || fuente == null || mejor > 36 * 36 || !GorrosNavidad.puedeVer(j)) {
                if (estado != null) parar(j, estado[1]);
                continue;
            }
            if (mejor > 20 * 20 || (estado != null && t < estado[0])) continue;
            int c = siguiente++ % Arbol.DURACION_VILLANCICOS.length;
            Holder<SoundEvent> sonido = Holder.direct(SoundEvent.createFixedRangeEvent(id(c), 28F));
            j.connection.send(new ClientboundSoundPacket(sonido, SoundSource.RECORDS, fuente.x, fuente.y + 1, fuente.z, 0.55F, 1.0F, 0L));
            OYENTES.put(j.getUUID(), new int[]{t + (Arbol.DURACION_VILLANCICOS[c] + 4) * 20, c});
        }
        OYENTES.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    private static Identifier id(int c) {
        return Identifier.fromNamespaceAndPath("pastaland", "musica." + Premios.VILLANCICOS[c][0]);
    }

    private static void parar(ServerPlayer j, int c) {
        OYENTES.remove(j.getUUID());
        j.connection.send(new ClientboundStopSoundPacket(id(c), SoundSource.RECORDS));
    }

    private static void pararTodos(MinecraftServer server) {
        for (UUID id : List.copyOf(OYENTES.keySet())) {
            ServerPlayer j = server.getPlayerList().getPlayer(id);
            if (j != null) parar(j, OYENTES.get(id)[1]);
            else OYENTES.remove(id);
        }
    }
}

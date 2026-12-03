package net.pastaland.eventos.funciones;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.krampus.Pesadilla;

/**
 * Krampus de Nochevieja: ahora es la Pesadilla del Krampus (ver {@link Pesadilla}): portal, esfera de nieve con
 * la casa encantada y el puzzle de las campanas, y la pelea contra el Krampus en su guarida.
 * Esta clase solo la arranca a su hora (31 de diciembre a la hora krampusGiganteHora) y la conecta con el resto.
 */
public final class KrampusGigante {

    private KrampusGigante() {
    }

    public static boolean enCurso() {
        return Pesadilla.enCurso();
    }

    public static boolean es(Entity e) {
        return Pesadilla.esJefe(e);
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (tick % 200 == 0 && !Pesadilla.enCurso()) quizaEmpezar(server);
    }

    private static void quizaEmpezar(MinecraftServer server) {
        if (!GestorEvento.activo() || !PastaLandEventos.config().krampusGigante) return;
        var ahora = PastaLandEventos.config().ahora();
        if (ahora.getMonthValue() != 12 || ahora.getDayOfMonth() != 31) return;
        if (ahora.getHour() < PastaLandEventos.config().krampusGiganteHora) return;
        if (DatosEvento.get().krampusGiganteAno == ahora.getYear() || server.getPlayerList().getPlayers().isEmpty()) return;
        DatosEvento.get().krampusGiganteAno = ahora.getYear();
        DatosEvento.marcar();
        empezar(server);
    }

    /** Abre el portal en el spawn. Devuelve un error o null. */
    public static String empezar(MinecraftServer server) {
        return Pesadilla.abrir(server, null);
    }

    /** Abre el portal delante del OP. */
    public static String empezar(ServerPlayer op) {
        return Pesadilla.abrir(op.level().getServer(), op);
    }

    public static void cancelar(MinecraftServer server) {
        Pesadilla.cancelar(server);
    }

    public static void alDanar(LivingEntity e, DamageSource fuente, float dano) {
        Pesadilla.alDanar(e, fuente, dano);
    }

    public static void alMorir(LivingEntity e) {
    }
}

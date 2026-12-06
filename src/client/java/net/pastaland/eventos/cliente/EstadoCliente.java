package net.pastaland.eventos.cliente;

import net.pastaland.eventos.red.Paquetes;

import java.util.HashMap;
import java.util.Map;

/** Lo que el cliente sabe de la partida: qué efectos de pantalla y de ambiente están activos. */
public final class EstadoCliente {

    private EstadoCliente() {
    }

    /** Efecto activo → (intensidad, tick del cliente en que termina; -1 = sin fin). */
    public record Activo(float valor, long hasta, long desde) {
    }

    public static final Map<String, Activo> EFECTOS = new HashMap<>();
    /** Ticks del cliente desde que arrancó (sube aunque no haya mundo). */
    public static long tick;

    static void tick() {
        tick++;
        EFECTOS.values().removeIf(a -> a.hasta() >= 0 && a.hasta() < tick);
    }

    static void limpiar() {
        EFECTOS.clear();
    }

    static void efecto(Paquetes.Efecto p) {
        if (p.valor() <= 0) EFECTOS.remove(p.tipo());
        else EFECTOS.put(p.tipo(), new Activo(p.valor(), p.ticks() > 0 ? tick + p.ticks() : -1, tick));
    }

    public static float efecto(String tipo) {
        Activo a = EFECTOS.get(tipo);
        return a == null ? 0F : a.valor();
    }
}

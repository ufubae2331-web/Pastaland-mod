package net.pastaland.eventos.cliente;

import net.pastaland.eventos.red.Paquetes;

import java.util.HashMap;
import java.util.Map;

/** Lo que el cliente sabe de la partida: qué entidad es el Krampus y qué efectos de pantalla están activos. */
public final class EstadoCliente {

    private EstadoCliente() {
    }

    /** El Krampus que hay que dibujar (null si no hay). */
    public static volatile Paquetes.Krampus krampus;

    /** Efecto activo → (intensidad, tick del cliente en que termina; -1 = sin fin). */
    public record Activo(float valor, long hasta, long desde) {
    }

    public static final Map<String, Activo> EFECTOS = new HashMap<>();
    public static long tick;

    static void krampus(Paquetes.Krampus p) {
        krampus = p.entidad() < 0 ? null : p;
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

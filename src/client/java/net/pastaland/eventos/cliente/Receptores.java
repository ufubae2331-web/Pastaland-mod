package net.pastaland.eventos.cliente;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.pastaland.eventos.red.Paquetes;

/** Lo que llega del servidor y a quién se lo pasa. */
final class Receptores {

    private Receptores() {
    }

    static void registrar() {
        ClientPlayNetworking.registerGlobalReceiver(Paquetes.Krampus.TYPE, (p, ctx) -> EstadoCliente.krampus(p));
        ClientPlayNetworking.registerGlobalReceiver(Paquetes.Efecto.TYPE, (p, ctx) -> EstadoCliente.efecto(p));
    }
}

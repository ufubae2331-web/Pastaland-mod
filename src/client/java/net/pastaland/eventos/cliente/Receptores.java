package net.pastaland.eventos.cliente;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.pastaland.eventos.red.Paquetes;

/** Lo que llega del servidor y a quién se lo pasa. */
final class Receptores {

    private Receptores() {
    }

    static void registrar() {
        ClientPlayNetworking.registerGlobalReceiver(Paquetes.KrampusPose.TYPE, (p, ctx) -> KrampusCliente.recibir(p));
        ClientPlayNetworking.registerGlobalReceiver(Paquetes.KrampusFin.TYPE, (p, ctx) -> KrampusCliente.fin(p));
        ClientPlayNetworking.registerGlobalReceiver(Paquetes.Efecto.TYPE, (p, ctx) -> EstadoCliente.efecto(p));
    }
}

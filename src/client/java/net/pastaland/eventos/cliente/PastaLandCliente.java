package net.pastaland.eventos.cliente;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.red.Red;

/** Parte del mod que corre en el juego de cada jugador: dibuja el Krampus, los efectos y la interfaz. */
public final class PastaLandCliente implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // El servidor saluda con su versión; contestamos con la nuestra (si no coinciden, él nos avisa).
        ClientPlayNetworking.registerGlobalReceiver(Red.Hola.TYPE, (p, ctx) -> {
            if (!p.version().equals(Red.version())) {
                PastaLandEventos.LOGGER.warn("[PastaLand] El servidor usa la versión {} del mod y tenés la {}", p.version(), Red.version());
            }
            ctx.responseSender().sendPacket(new Red.Version(Red.version()));
        });
        // En la etapa de conexión solo hace falta escuchar el canal (el servidor ve que tenemos el mod).
        net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking.registerGlobalReceiver(Red.Hola.TYPE, (p, ctx) -> {
        });
        Receptores.registrar();
        KrampusCliente.cargar();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            EstadoCliente.tick();
            KrampusCliente.tick();
        });
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BEFORE_ENTITIES.register(KrampusCliente::dibujar);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
            KrampusCliente.limpiar();
            EstadoCliente.limpiar();
        });
        PastaLandEventos.LOGGER.info("PastaLand Eventos (cliente) cargado, versión {}", Red.version());
    }
}

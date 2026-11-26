package net.pastaland.eventos;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.pastaland.eventos.comando.ComandoNavidad;
import net.pastaland.eventos.config.ConfigEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.evento.GorrosNavidad;
import net.pastaland.eventos.evento.PapaNoel;
import net.pastaland.eventos.evento.PaqueteRecursos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * PastaLand Eventos — evento de Navidad y Año Nuevo para el servidor PastaLand.
 * <p>
 * Mod solo de servidor: los clientes vanilla pueden entrar sin instalar nada.
 */
public final class PastaLandEventos implements ModInitializer {

    public static final String MOD_ID = "pastaland_eventos";
    public static final Logger LOGGER = LoggerFactory.getLogger("PastaLand Eventos");

    private static volatile ConfigEvento config;

    @Override
    public void onInitialize() {
        config = ConfigEvento.cargar();
        PaqueteRecursos.exportar();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                ComandoNavidad.registrar(dispatcher));

        ServerLifecycleEvents.SERVER_STARTED.register(GestorEvento::alIniciarServidor);
        ServerLifecycleEvents.SERVER_STOPPING.register(GestorEvento::alDetenerServidor);
        ServerTickEvents.END_SERVER_TICK.register(GestorEvento::alTick);
        ServerEntityEvents.ENTITY_LOAD.register(PapaNoel::alCargarEntidad);
        ServerEntityEvents.ENTITY_LOAD.register((entidad, level) -> GorrosNavidad.alCargarEntidad(entidad));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> GorrosNavidad.paqueteQuitado(handler.player.getUUID()));
        ServerEntityEvents.ENTITY_UNLOAD.register((entidad, level) -> PapaNoel.alDescargarEntidad(entidad));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                GestorEvento.alConectarJugador(handler.player));

        LOGGER.info("PastaLand Eventos cargado (modo: {}, fechas {} → {})", config.modo, config.fechaInicio, config.fechaFin);
    }

    public static ConfigEvento config() {
        return config;
    }

    public static void recargarConfig() {
        config = ConfigEvento.cargar();
        PaqueteRecursos.exportar();
    }
}

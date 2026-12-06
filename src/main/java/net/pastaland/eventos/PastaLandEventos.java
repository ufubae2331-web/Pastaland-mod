package net.pastaland.eventos;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.pastaland.eventos.funciones.Arbol;
import net.pastaland.eventos.funciones.Duelo;
import net.pastaland.eventos.funciones.Concurso;
import net.pastaland.eventos.funciones.Duendes;
import net.pastaland.eventos.funciones.BuenosMalos;
import net.pastaland.eventos.funciones.Krampus;
import net.pastaland.eventos.funciones.Piezas;
import net.pastaland.eventos.funciones.KrampusGigante;
import net.pastaland.eventos.funciones.Mercadillo;
import net.pastaland.eventos.funciones.RenosPerdidos;
import net.pastaland.eventos.funciones.Tesoros;
import net.pastaland.eventos.funciones.Regalos;
import net.pastaland.eventos.funciones.RudolphDorado;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.pastaland.eventos.comando.ComandoNavidad;
import net.pastaland.eventos.comando.ComandosFunciones;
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

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            ComandoNavidad.registrar(dispatcher);
            ComandosFunciones.registrar(dispatcher);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(GestorEvento::alIniciarServidor);
        ServerLifecycleEvents.SERVER_STOPPING.register(GestorEvento::alDetenerServidor);
        ServerTickEvents.END_SERVER_TICK.register(GestorEvento::alTick);
        ServerTickEvents.END_SERVER_TICK.register(s -> Piezas.ejecutarPendientes());
        ServerTickEvents.END_SERVER_TICK.register(net.pastaland.eventos.krampus.Pesadilla::alTick);
        // Dentro de la Pesadilla del Krampus nadie muere de verdad (y el jefe hace su animación de muerte).
        ServerLivingEntityEvents.ALLOW_DEATH.register((entidad, fuente, dano) -> net.pastaland.eventos.krampus.Pesadilla.permitirMuerte(entidad, fuente, dano));
        ServerEntityEvents.ENTITY_LOAD.register(PapaNoel::alCargarEntidad);
        ServerEntityEvents.ENTITY_LOAD.register((entidad, level) -> GorrosNavidad.alCargarEntidad(entidad));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            GorrosNavidad.paqueteQuitado(handler.player.getUUID());
            Duelo.alDesconectar(handler.player);
            PaqueteRecursos.olvidar(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STARTED.register(PaqueteRecursos::verificar);
        ServerEntityEvents.ENTITY_UNLOAD.register((entidad, level) -> PapaNoel.alDescargarEntidad(entidad));
        ServerEntityEvents.ENTITY_LOAD.register((entidad, level) -> {
            Piezas.alCargarEntidad(entidad);
            RudolphDorado.alCargarEntidad(entidad);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entidad, level) -> {
            RudolphDorado.alDescargarEntidad(entidad);
            Duendes.alDescargarEntidad(entidad);
        });
        ServerEntityEvents.ENTITY_LOAD.register((entidad, level) -> Duendes.alCargarEntidad(entidad));
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, asesino, victima, dano) ->
                BuenosMalos.alMatar(level, asesino, victima));
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, asesino, victima, dano) -> Krampus.alMatar(asesino, victima));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entidad, fuente, base, recibido, bloqueado) ->
                KrampusGigante.alDanar(entidad, fuente, recibido));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entidad, fuente, base, recibido, bloqueado) -> {
            if (entidad instanceof ServerPlayer j && recibido > 0) Concurso.alRecibirDano(j);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entidad, dano) -> KrampusGigante.alMorir(entidad));
        ServerLivingEntityEvents.AFTER_DEATH.register((entidad, dano) -> {
            if (entidad instanceof ServerPlayer j) Krampus.alMorir(j);
        });
        // Clic derecho / izquierdo en regalos y en el árbol (cajas "interaction" invisibles).
        UseEntityCallback.EVENT.register((jugador, mundo, mano, entidad, golpe) -> {
            if (mundo.isClientSide() || !(jugador instanceof ServerPlayer j)) return InteractionResult.PASS;
            // El duende es un soporte de armadura: hay que cortar también la interacción "con punto"
            // (golpe != null), que es la que usa el soporte para cambiar equipo; si no, se le podría quitar la ropa.
            if (Duendes.duendeDe(entidad) != null) {
                if (mano == InteractionHand.MAIN_HAND && Duendes.primerClic(j)) Duendes.alInteractuar(j, entidad);
                return InteractionResult.SUCCESS;
            }
            if (KrampusGigante.es(entidad)) return InteractionResult.FAIL; // Que nadie lo encienda con un mechero.
            if (golpe != null) return InteractionResult.PASS;
            if (mano == InteractionHand.MAIN_HAND && net.pastaland.eventos.krampus.Pesadilla.alInteractuar(j, entidad)) return InteractionResult.SUCCESS;
            if (mano == InteractionHand.MAIN_HAND && (Tesoros.alInteractuar(j, entidad) || RenosPerdidos.alInteractuar(j, entidad)
                    || Mercadillo.alInteractuar(j, entidad))) return InteractionResult.SUCCESS;
            if (RenosPerdidos.esReno(entidad)) return InteractionResult.SUCCESS; // Ni montarlo ni domarlo.
            if (mano == InteractionHand.MAIN_HAND && Regalos.alInteractuar(j, entidad)) return InteractionResult.SUCCESS;
            if (Arbol.alInteractuar(j, entidad, mano)) return InteractionResult.SUCCESS;
            return InteractionResult.PASS;
        });
        UseBlockCallback.EVENT.register((jugador, mundo, mano, golpe) -> {
            if (mundo.isClientSide() || !(jugador instanceof ServerPlayer j)) return InteractionResult.PASS;
            return Arbol.alUsarBloque(j, golpe.getBlockPos(), mano) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((jugador, mundo, mano, entidad, golpe) -> {
            if (mundo.isClientSide() || !(jugador instanceof ServerPlayer j)) return InteractionResult.PASS;
            if (Duendes.duendeDe(entidad) != null) return InteractionResult.FAIL; // A los duendes no se les pega.
            if (net.pastaland.eventos.krampus.Pesadilla.alInteractuar(j, entidad)) return InteractionResult.SUCCESS;
            return Regalos.alInteractuar(j, entidad) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
        net.pastaland.eventos.red.Red.registrar();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> net.pastaland.eventos.red.Red.alConectar(handler, server));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> net.pastaland.eventos.red.Red.alDesconectar(handler.player));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                GestorEvento.alConectarJugador(handler.player));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                net.pastaland.eventos.krampus.Pesadilla.alConectar(handler.player));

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

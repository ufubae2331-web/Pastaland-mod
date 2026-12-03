package net.pastaland.mate;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * PastaLand Mate: yerba, mate, termo, agua caliente, cebar y pasar el mate.
 * Mod solo de servidor: los jugadores entran con Minecraft normal.
 */
public final class PastaLandMate implements ModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("PastaLand Mate");
    private static volatile Config config;

    @Override
    public void onInitialize() {
        config = Config.cargar();
        Paquete.exportar();

        UseBlockCallback.EVENT.register((jugador, mundo, mano, golpe) ->
                !mundo.isClientSide() && jugador instanceof ServerPlayer j ? Acciones.alUsarBloque(j, mano, golpe) : InteractionResult.PASS);
        UseItemCallback.EVENT.register((jugador, mundo, mano) ->
                !mundo.isClientSide() && jugador instanceof ServerPlayer j ? Acciones.alUsar(j, mano) : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((jugador, mundo, mano, entidad, golpe) ->
                !mundo.isClientSide() && jugador instanceof ServerPlayer j && golpe == null && mano == InteractionHand.MAIN_HAND
                        ? Acciones.alUsarEntidad(j, mano, entidad) : InteractionResult.PASS);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Paquete.enviar(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Paquete.olvidar(handler.player.getUUID());
            Acciones.olvidar(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Paquete.verificar(server);
            Datos.cargar(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> Datos.guardar());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Matero.alTick(server);
            Rondas.alTick(server);
        });

        // Yuyos: a veces salen al cortar pasto o helechos.
        PlayerBlockBreakEvents.AFTER.register((mundo, jugador, pos, estado, be) -> {
            if (mundo.isClientSide() || jugador.isCreative()) return;
            if (!estado.is(Blocks.SHORT_GRASS) && !estado.is(Blocks.TALL_GRASS) && !estado.is(Blocks.FERN) && !estado.is(Blocks.LARGE_FERN)) return;
            if (mundo.getRandom().nextDouble() >= config.yuyosProbabilidad) return;
            Objetos.Yuyo[] yuyos = Objetos.Yuyo.values();
            Block.popResource(mundo, pos, Objetos.yuyo(yuyos[mundo.getRandom().nextInt(yuyos.length)]));
        });

        // Un clásico de la ronda de mate: decir "gracias" es decir que no quieres más.
        ServerMessageEvents.CHAT_MESSAGE.register((mensaje, jugador, params) -> {
            String texto = mensaje.signedContent().trim().toLowerCase(java.util.Locale.ROOT);
            boolean conMate = Objetos.es(jugador.getMainHandItem(), Objetos.Tipo.MATE) || Objetos.es(jugador.getOffhandItem(), Objetos.Tipo.MATE);
            if (conMate && (texto.equals("gracias") || texto.equals("gracias!") || texto.equals("¡gracias!"))) {
                jugador.level().getServer().getPlayerList().broadcastSystemMessage(prefijo()
                        .append(Component.literal(jugador.getGameProfile().name() + " dijo «gracias»: ya no quiere más mate 🧉")
                                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)), false);
            }
        });

        CommandRegistrationCallback.EVENT.register((d, acceso, entorno) -> comandos(d));
        LOGGER.info("PastaLand Mate cargado 🧉");
    }

    public static Config config() {
        return config;
    }

    static MutableComponent prefijo() {
        return Component.literal("[").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal("Mate").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY));
    }

    // ---- Comandos -------------------------------------------------------------------------

    private static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("mate")
                .executes(PastaLandMate::ayuda)
                .then(Commands.literal("ayuda").executes(PastaLandMate::ayuda))
                .then(Commands.literal("kit").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
                    ServerPlayer j = ctx.getSource().getPlayerOrException();
                    j.getInventory().add(Objetos.mateVacio());
                    j.getInventory().add(Objetos.termoVacio());
                    ItemStackHelper.dar(j, Objetos.yerba(), 8);
                    ctx.getSource().sendSuccess(() -> prefijo().append(Component.literal("Ahí tienes mate, termo y yerba 🧉")
                            .withStyle(ChatFormatting.GREEN)), false);
                    return 1;
                }))
                .then(Commands.literal("paquete").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            ctx.getSource().sendSuccess(() -> prefijo().append(Component.literal(
                                    "Sube config/pastaland-mate/PastaLand-Mate.zip (del servidor) a mc-packs.net, copia el "
                                            + "«Download URL» y usa: /mate paquete <enlace>").withStyle(ChatFormatting.YELLOW)), false);
                            return 1;
                        })
                        .then(Commands.argument("enlace", StringArgumentType.greedyString()).executes(PastaLandMate::ponerPaquete)))
                .then(Commands.literal("ronda").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Rondas.informe(ctx.getSource().getPlayer()), false);
                    return 1;
                }))
                .then(Commands.literal("matero").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
                    String error = Matero.aparecer(ctx.getSource().getServer(), true);
                    if (error != null) {
                        ctx.getSource().sendFailure(prefijo().append(Component.literal(error).withStyle(ChatFormatting.RED)));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> prefijo().append(Component.literal("Apareció un matero junto a una aldea 🧉")
                            .withStyle(ChatFormatting.GREEN)), true);
                    return 1;
                }))
                .then(Commands.literal("estado").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(PastaLandMate::estado)));
    }

    private static int ayuda(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> prefijo().append(Component.literal("Cómo tomar mate 🧉").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                .append(paso("Yerba", "seca hojas de árbol en un ahumador, horno o fogata"))
                .append(paso("Mate", "calabaza + pepita de hierro (la bombilla)"))
                .append(paso("Termo", "lingote de hierro, cristal y lingote de hierro, en vertical"))
                .append(paso("Agua", "termo en la mano, clic derecho mirando al agua"))
                .append(paso("Calentar", "clic derecho con el termo en una fogata, fuego u horno encendido (¡en lava se hierve!)"))
                .append(paso("Cargar", "mate en una mano y yerba en la otra, clic derecho"))
                .append(paso("Cebar", "mate en una mano y termo caliente en la otra, clic derecho"))
                .append(paso("Tomar", "mantén clic derecho con el mate cebado"))
                .append(paso("Pasar", "clic derecho a otro jugador con el mate en la mano"))
                .append(paso("Yuyos", "cedrón, menta o burrito: salen a veces al cortar pasto; mate en una mano y yuyo en la otra"))
                .append(paso("Dulce", "mate en una mano y azúcar en la otra (si no, es amargo)"))
                .append(paso("Aldeanos", "convídales un mate cebado: a cada uno le gusta dulce o amargo"))
                .append(paso("Matero", "a veces llega a las aldeas; vende de todo y si le convidas mate amargo te hace precio"))
                .append(paso("Ronda", "pasen el mate sentados: cada 5 pases hay premio (/mate ronda)"))
                .append(paso("Gracias", "si dices «gracias» en el chat con el mate, es que no quieres más")), false);
        return 1;
    }

    private static Component paso(String clave, String texto) {
        return Component.literal("\n » ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(clave + ": ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal(texto).withStyle(ChatFormatting.WHITE));
    }

    private static int ponerPaquete(CommandContext<CommandSourceStack> ctx) {
        String enlace = StringArgumentType.getString(ctx, "enlace").trim();
        if (!enlace.startsWith("http://") && !enlace.startsWith("https://")) {
            ctx.getSource().sendFailure(prefijo().append(Component.literal("Eso no parece un enlace (tiene que empezar por https://).")
                    .withStyle(ChatFormatting.RED)));
            return 0;
        }
        config.paqueteUrl = enlace;
        config.guardar();
        Paquete.verificar(ctx.getSource().getServer());
        Paquete.enviarATodos(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> prefijo().append(Component.literal("Enlace guardado. Comprobando que el .zip es el correcto…")
                .withStyle(ChatFormatting.GREEN)), true);
        return 1;
    }

    private static int estado(CommandContext<CommandSourceStack> ctx) {
        MutableComponent m = prefijo().append(Component.literal("Estado del mate").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        if (!Paquete.configurado()) {
            m.append(paso("Paquete", "sin enlace (usa /mate paquete <enlace>)"));
        } else {
            String v = Paquete.verificacion();
            m.append(paso("Enlace guardado", config.paqueteUrl))
                    .append(paso("Comprobación", v == null ? "sin comprobar" : v));
            for (ServerPlayer j : ctx.getSource().getServer().getPlayerList().getPlayers()) {
                m.append(paso("  " + j.getGameProfile().name(), Paquete.estadoDe(j.getUUID())));
            }
        }
        ctx.getSource().sendSuccess(() -> m, false);
        return 1;
    }

    /** Pequeña ayuda para dar varias unidades. */
    private static final class ItemStackHelper {
        static void dar(ServerPlayer j, net.minecraft.world.item.ItemStack s, int n) {
            net.minecraft.world.item.ItemStack c = s.copy();
            c.setCount(n);
            if (!j.getInventory().add(c)) j.drop(c, false);
        }
    }
}

package net.pastaland.eventos.krampus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.Lugares;
import net.pastaland.eventos.funciones.Premios;

import java.util.ArrayList;
import java.util.List;

/**
 * Logros propios de la Pesadilla. Cada uno se consigue una sola vez por jugador (queda guardado en los datos del
 * evento), se anuncia a todo el servidor y da una insignia brillante para guardar.
 */
final class Logros {

    private Logros() {
    }

    record Logro(String id, String icono, String nombre, String descripcion, Item insignia, ChatFormatting color) {
    }

    static final Logro INTOCABLE = new Logro("intocable", "🛡", "Intocable",
            "Vencer al Krampus sin que te arrastre ni te congele ni una vez", Items.FEATHER, ChatFormatting.WHITE);
    static final Logro OIDO = new Logro("oido_de_oro", "🎵", "Oído de oro",
            "Resolver el acertijo de la casa sin un solo fallo", Items.BELL, ChatFormatting.YELLOW);
    static final Logro RELAMPAGO = new Logro("pesadilla_relampago", "⚡", "Pesadilla relámpago",
            "Vencer al Krampus en menos de 4 minutos desde que se entra en la casa", Items.LIGHTNING_ROD, ChatFormatting.AQUA);
    static final Logro ANGEL = new Logro("angel_de_la_guarda", "👼", "Ángel de la guarda",
            "Descongelar a un compañero en plena pelea", Items.WHITE_CANDLE, ChatFormatting.LIGHT_PURPLE);
    static final Logro LADRON = new Logro("ladron_de_ladrones", "😈", "Ladrón de ladrones",
            "Atrapar a un diablillo antes de que llegue al saco", Items.BUNDLE, ChatFormatting.RED);

    static final List<Logro> TODOS = List.of(INTOCABLE, OIDO, RELAMPAGO, ANGEL, LADRON);

    static boolean tiene(ServerPlayer j, Logro l) {
        List<String> d = DatosEvento.get().pesadillaLogros.get(j.getUUID().toString());
        return d != null && d.contains(l.id());
    }

    /** Lo da si no lo tenía. */
    static void dar(MinecraftServer srv, ServerPlayer j, Logro l) {
        if (j == null || tiene(j, l)) return;
        DatosEvento.get().pesadillaLogros.computeIfAbsent(j.getUUID().toString(), k -> new ArrayList<>()).add(l.id());
        DatosEvento.marcar();
        Component msg = Component.literal(j.getGameProfile().name() + " consiguió el logro ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("[" + l.icono() + " " + l.nombre() + "]").withStyle(st -> st.withColor(l.color()).withBold(true)
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal(l.descripcion())))));
        srv.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(msg), false);
        j.displayClientMessage(Component.literal("🏅 ¡Logro! " + l.icono() + " " + l.nombre()).withStyle(l.color(), ChatFormatting.BOLD), true);
        Premios.sonar(j, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1F, 1.2F);
        Lugares.entregar(srv, j.getUUID().toString(), insignia(l));
    }

    static final String MARCA = "pastaland_insignia";

    /** Las insignias no se las llevan los diablillos (también las viejas, sin marca, por el nombre). */
    static boolean esInsignia(ItemStack s) {
        var d = s.get(DataComponents.CUSTOM_DATA);
        if (d != null && d.copyTag().contains(MARCA)) return true;
        return s.has(DataComponents.CUSTOM_NAME) && s.getHoverName().getString().startsWith("Insignia · ");
    }

    static ItemStack insignia(Logro l) {
        ItemStack s = new ItemStack(l.insignia());
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Insignia · " + l.icono() + " " + l.nombre())
                .withStyle(st -> st.withItalic(false).withColor(l.color()).withBold(true)));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal(l.descripcion()).withStyle(ChatFormatting.GRAY),
                Component.literal("Logro de la Pesadilla del Krampus · PastaLand").withStyle(ChatFormatting.DARK_RED))));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        s.set(DataComponents.MAX_STACK_SIZE, 1);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString(MARCA, l.id());
        s.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return s;
    }

    /** "3/5 logros" para el resumen final. */
    static String cuenta(ServerPlayer j) {
        int n = 0;
        for (Logro l : TODOS) if (tiene(j, l)) n++;
        return n + "/" + TODOS.size();
    }
}

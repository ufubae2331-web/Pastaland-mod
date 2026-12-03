package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.HashSet;
import java.util.List;

/**
 * Objeto de colección del año: una bola de árbol "PastaLand 2026" (cada año de otro color) que reciben una
 * sola vez quienes entran durante el evento. Es una cabeza: se puede colocar como adorno. Necesita el paquete
 * de recursos para verse con su color (sin él se ve como una cabeza normal).
 */
public final class Coleccionable {

    /** Colores con textura en el paquete (bola_2026.png … bola_2035.png). */
    private static final int PRIMER_ANO = 2026;
    private static final int ULTIMO_ANO = 2035;

    private Coleccionable() {
    }

    public static ItemStack bola(int ano) {
        int conTextura = Math.clamp(ano, PRIMER_ANO, ULTIMO_ANO);
        ItemStack s = new ItemStack(Items.PLAYER_HEAD);
        var json = com.google.gson.JsonParser.parseString("{\"texture\":\"pastaland:entity/bola_" + conTextura + "\",\"model\":\"wide\"}");
        s.set(DataComponents.PROFILE, ResolvableProfile.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow());
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Bola de Navidad · PastaLand " + ano)
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true)));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Edición " + ano + " · no se vuelve a conseguir").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.literal("Solo para quienes estuvieron en la Navidad de PastaLand").withStyle(ChatFormatting.GRAY),
                Component.literal("Colócala como adorno").withStyle(ChatFormatting.DARK_GRAY))));
        s.set(DataComponents.RARITY, Rarity.EPIC);
        return s;
    }

    /** Se la da (una vez por año) a quien entra mientras el evento está activo. */
    public static void alConectar(ServerPlayer j) {
        if (!GestorEvento.activo() || !PastaLandEventos.config().coleccionable) return;
        int ano = Resumen.anoEvento();
        DatosEvento d = DatosEvento.get();
        if (!d.coleccion.computeIfAbsent(String.valueOf(ano), k -> new HashSet<>()).add(j.getUUID().toString())) return;
        DatosEvento.marcar();
        Premios.dar(j, bola(ano));
        j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("✨ Recibiste la ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal("Bola de Navidad · PastaLand " + ano).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(", el recuerdo de este año. ¡Cada año sale una distinta!").withStyle(ChatFormatting.WHITE)));
    }

    /** Al activarse el evento, a todos los conectados. */
    public static void alActivar(MinecraftServer server) {
        for (ServerPlayer j : server.getPlayerList().getPlayers()) alConectar(j);
    }
}

package net.pastaland.eventos.krampus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * El plano de la casa que dibujaron Tomi y Lucía: cada uno recibe uno al entrar. Se va marcando solo, para todo el
 * grupo, qué habitaciones ya revisó alguien y en cuál apareció cada campana. Pasando el ratón por encima se ve el
 * plano entero; en la mano dice dónde estás y qué falta revisar. Funciona sin el paquete de recursos.
 */
final class Plano {

    private Plano() {
    }

    static final String MARCA = "pastaland_plano";
    /** Ticks (contados de 10 en 10) que alguien tiene que pasar en una habitación para darla por revisada. */
    private static final int REVISAR = 30;

    private static final String[] NOMBRES = {"Salón", "Cocina y comedor", "Sótano", "Cuarto de los niños", "Dormitorio",
            "Desván", "Torre", "Lo alto de la torre", "Porche", "Cobertizo", "Jardín"};
    private static final int SALON = 0, COCINA = 1, SOTANO = 2, NINOS = 3, DORMITORIO = 4, DESVAN = 5, TORRE = 6,
            ALTO = 7, PORCHE = 8, COBERTIZO = 9, JARDIN = 10;
    private static final ChatFormatting[] COLOR = {ChatFormatting.RED, ChatFormatting.GREEN, ChatFormatting.BLUE, ChatFormatting.YELLOW};

    private static final int[] TIEMPO = new int[NOMBRES.length];
    /** Cambia cada vez que cambia algo del plano, para no reescribir los objetos en cada tick. */
    private static int version, versionEscrita = -1;

    /** Habitación de una posición de la esfera, o -1 (pasillos, escalera, fuera del jardín). */
    static int habitacion(Vec3 p) {
        double x = p.x, y = p.y, z = p.z;
        if (x >= -8 && x < 9 && z >= 0 && z < 13) {
            if (y < 65) return SOTANO;
            if (y < 70) return x < -1 ? SALON : x >= 2 ? COCINA : -1;
            if (y < 75) return x < -1 ? NINOS : x >= 2 ? DORMITORIO : -1;
            return DESVAN;
        }
        if (x >= 8 && x < 14 && z >= -3 && z < 4) return y >= 80 ? ALTO : TORRE;
        if (x >= 11 && x < 19 && z >= 6 && z < 14 && y < 72) return COBERTIZO;
        if (x >= -9 && x < 10 && z >= -6 && z < 0 && y < 72) return PORCHE;
        if (Math.abs(x) < 26 && Math.abs(z) < 26 && y < 72) return JARDIN;
        return -1;
    }

    static void reiniciar() {
        java.util.Arrays.fill(TIEMPO, 0);
        version++;
    }

    /** Algo cambió fuera (una campana encontrada): hay que redibujar. */
    static void cambio() {
        // Donde apareció una campana, esa habitación ya está revisada.
        for (int i = 0; i < 4; i++) {
            Vec3 p = Pesadilla.campanaEncontrada(i);
            int h = p == null ? -1 : habitacion(p);
            if (h >= 0) TIEMPO[h] = Math.max(TIEMPO[h], REVISAR);
        }
        version++;
    }

    static boolean es(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().contains(MARCA);
    }

    static void dar(ServerPlayer j) {
        Inventory inv = j.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (es(inv.getItem(i))) return;
        ItemStack s = new ItemStack(Items.PAPER);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(MARCA, true);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        s.set(DataComponents.MAX_STACK_SIZE, 1);
        s.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("filled_map"));
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Plano de la casa").withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
        s.set(DataComponents.LORE, lore());
        if (inv.add(s)) {
            j.sendSystemMessage(net.pastaland.eventos.evento.GestorEvento.prefijo().append(Component.literal(
                    "🗺 Tenés el plano de la casa de Tomi y Lucía: se marca solo con lo que ya revisó el grupo. Pasá el ratón por encima para verlo.")
                    .withStyle(ChatFormatting.GOLD)));
        }
    }

    private static ItemLore lore() {
        List<Component> l = new ArrayList<>();
        int revisadas = 0;
        for (int t : TIEMPO) if (t >= REVISAR) revisadas++;
        int campanas = 0;
        for (int i = 0; i < 4; i++) if (Pesadilla.campanaEncontrada(i) != null) campanas++;
        l.add(Component.literal("Revisadas " + revisadas + "/" + NOMBRES.length + " · campanas " + campanas + "/4").withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)));
        for (int h = 0; h < NOMBRES.length; h++) {
            boolean hecha = TIEMPO[h] >= REVISAR;
            MutableComponent c = Component.literal((hecha ? "✔ " : "· ") + NOMBRES[h])
                    .withStyle(st -> st.withItalic(false).withColor(hecha ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
            for (int i = 0; i < 4; i++) {
                Vec3 p = Pesadilla.campanaEncontrada(i);
                if (p != null && habitacion(p) == h) {
                    ChatFormatting col = COLOR[i];
                    c.append(Component.literal(" 🔔").withStyle(st -> st.withItalic(false).withColor(col)));
                }
            }
            l.add(c);
        }
        return new ItemLore(l);
    }

    static void tick(ServerLevel l, int t) {
        if (t % 10 != 0) return;
        boolean[] ocupada = new boolean[NOMBRES.length];
        for (ServerPlayer j : l.players()) {
            if (j.isSpectator()) continue;
            int h = habitacion(j.position());
            if (h >= 0) ocupada[h] = true;
        }
        for (int h = 0; h < NOMBRES.length; h++) {
            if (!ocupada[h] || TIEMPO[h] >= REVISAR) continue;
            TIEMPO[h] += 10;
            if (TIEMPO[h] >= REVISAR) version++;
        }
        boolean redibujar = version != versionEscrita;
        ItemLore lore = redibujar ? lore() : null;
        versionEscrita = version;
        for (ServerPlayer j : l.players()) {
            if (j.isSpectator()) continue;
            if (redibujar) {
                Inventory inv = j.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (es(s)) s.set(DataComponents.LORE, lore);
                }
            }
            if (es(j.getItemInHand(InteractionHand.MAIN_HAND)) || es(j.getItemInHand(InteractionHand.OFF_HAND))) {
                j.displayClientMessage(enMano(j), true);
            }
        }
    }

    /** Lo que se lee con el plano en la mano: dónde estás y qué falta. */
    private static Component enMano(ServerPlayer j) {
        int aqui = habitacion(j.position());
        List<String> faltan = new ArrayList<>();
        for (int h = 0; h < NOMBRES.length; h++) if (TIEMPO[h] < REVISAR) faltan.add(NOMBRES[h]);
        String donde = aqui < 0 ? "pasillo" : NOMBRES[aqui];
        String resto = faltan.isEmpty() ? "¡ya revisaron toda la casa!" : "falta: " + String.join(", ", faltan.size() > 4 ? faltan.subList(0, 4) : faltan)
                + (faltan.size() > 4 ? " y " + (faltan.size() - 4) + " más" : "");
        return Component.literal("🗺 " + donde + " · " + resto).withStyle(ChatFormatting.GOLD);
    }

    static void quitar(ServerPlayer j) {
        Inventory inv = j.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (es(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
    }

    static void quitarTodo(MinecraftServer srv) {
        if (srv == null) return;
        for (ServerPlayer j : srv.getPlayerList().getPlayers()) quitar(j);
    }
}

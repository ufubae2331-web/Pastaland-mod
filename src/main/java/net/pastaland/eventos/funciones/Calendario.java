package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.time.Month;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Calendario de Adviento: del 1 al 24 de diciembre cada jugador abre un regalo al día con /calendario.
 * Funciona aunque el evento de nieve todavía no haya empezado.
 */
public final class Calendario {

    private Calendario() {
    }

    /** Día de Adviento de hoy (1-24), o 0 si no estamos en Adviento o el calendario está apagado. */
    public static int diaDeHoy() {
        if (!PastaLandEventos.config().calendarioAdviento) return 0;
        ZonedDateTime ahora = PastaLandEventos.config().ahora();
        if (ahora.getMonth() != Month.DECEMBER || ahora.getDayOfMonth() > 24) return 0;
        return ahora.getDayOfMonth();
    }

    private static int ano() {
        return PastaLandEventos.config().ahora().getYear();
    }

    private static boolean abierto(ServerPlayer jugador, int dia) {
        Set<String> dias = DatosEvento.get().calendario.get(jugador.getUUID().toString());
        return dias != null && dias.contains(ano() + "-" + dia);
    }

    /** Premio de cada día. */
    public static List<ItemStack> premio(int dia) {
        List<ItemStack> p = new ArrayList<>();
        switch (dia) {
            case 1 -> p.add(new ItemStack(Items.COOKIE, 16));
            case 2 -> p.add(new ItemStack(Items.SNOWBALL, 16));
            case 3 -> p.add(new ItemStack(Items.EMERALD, 4));
            case 4 -> p.add(new ItemStack(Items.FIREWORK_ROCKET, 8));
            case 5 -> p.add(new ItemStack(Items.PUMPKIN_PIE, 6));
            case 6 -> p.add(Premios.disco(0));
            case 7 -> p.add(new ItemStack(Items.GOLDEN_CARROT, 8));
            case 8 -> p.add(new ItemStack(Items.GOLD_INGOT, 6));
            case 9 -> p.add(new ItemStack(Items.CAKE));
            case 10 -> p.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 12));
            case 11 -> p.add(new ItemStack(Items.NAME_TAG, 2));
            case 12 -> p.add(Premios.disco(1));
            case 13 -> p.add(new ItemStack(Items.EMERALD, 8));
            case 14 -> p.add(new ItemStack(Items.GLOW_BERRIES, 16));
            case 15 -> p.add(new ItemStack(Items.DIAMOND, 1));
            case 16 -> p.add(new ItemStack(Items.FIREWORK_ROCKET, 16));
            case 17 -> p.add(new ItemStack(Items.GOLDEN_APPLE, 2));
            case 18 -> p.add(Premios.disco(2));
            case 19 -> p.add(new ItemStack(Items.SADDLE));
            case 20 -> p.add(new ItemStack(Items.IRON_BLOCK, 2));
            case 21 -> p.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 24));
            case 22 -> p.add(new ItemStack(Items.DIAMOND, 2));
            case 23 -> p.add(Premios.disco(3));
            case 24 -> {
                p.add(Premios.gorroEdicion(ano()));
                p.add(new ItemStack(Items.CAKE));
                p.add(new ItemStack(Items.FIREWORK_ROCKET, 32));
            }
            default -> p.add(new ItemStack(Items.COOKIE, 8));
        }
        return p;
    }

    // ---- Ventana ------------------------------------------------------------------------

    public static boolean abrirVentana(ServerPlayer jugador) {
        int hoy = diaDeHoy();
        if (hoy == 0) {
            jugador.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                    "El Calendario de Adviento se abre el 1 de diciembre. ¡Vuelve entonces!").withStyle(ChatFormatting.YELLOW)));
            return false;
        }
        SimpleContainer cont = new SimpleContainer(27);
        rellenar(cont, jugador, hoy);
        jugador.openMenu(new SimpleMenuProvider((id, inv, p) -> new Ventana(id, inv, cont, jugador),
                Component.literal("🎄 Calendario de Adviento")));
        return true;
    }

    private static void rellenar(SimpleContainer cont, ServerPlayer jugador, int hoy) {
        for (int dia = 1; dia <= 24; dia++) {
            ItemStack icono;
            if (abierto(jugador, dia)) {
                icono = icono(Items.LIME_STAINED_GLASS_PANE, "Día " + dia + " ✔", ChatFormatting.GREEN, "Ya lo abriste");
            } else if (dia == hoy) {
                icono = icono(Items.CHEST, "Día " + dia + " · ¡Ábreme!", ChatFormatting.GOLD, "Haz clic para abrir el regalo de hoy");
                icono.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            } else if (dia < hoy) {
                icono = icono(Items.GRAY_STAINED_GLASS_PANE, "Día " + dia, ChatFormatting.DARK_GRAY, "Este día ya pasó");
            } else {
                icono = icono(Items.RED_STAINED_GLASS_PANE, "Día " + dia + " 🔒", ChatFormatting.RED, "Todavía no");
            }
            icono.setCount(dia);
            cont.setItem(dia - 1, icono);
        }
        cont.setItem(26, icono(Items.BOOK, "¿Cómo funciona?", ChatFormatting.AQUA,
                "Cada día del 1 al 24 de diciembre", "puedes abrir un regalo.", "¡El del día 24 es especial!"));
    }

    static ItemStack icono(Item item, String nombre, ChatFormatting color, String... lore) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(nombre).withStyle(st -> st.withItalic(false).withColor(color)));
        List<Component> lineas = new ArrayList<>();
        for (String l : lore) lineas.add(Component.literal(l).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)));
        s.set(DataComponents.LORE, new ItemLore(lineas));
        return s;
    }

    private static void reclamar(ServerPlayer jugador, int dia, SimpleContainer cont) {
        int hoy = diaDeHoy();
        if (dia != hoy || abierto(jugador, dia)) {
            Premios.sonar(jugador, SoundEvents.VILLAGER_NO, 0.8F, 1.0F);
            return;
        }
        DatosEvento datos = DatosEvento.get();
        datos.calendario.computeIfAbsent(jugador.getUUID().toString(), k -> new HashSet<>()).add(ano() + "-" + dia);
        DatosEvento.marcar();
        StringBuilder que = new StringBuilder();
        for (ItemStack s : premio(dia)) {
            if (!que.isEmpty()) que.append(", ");
            que.append(s.getCount()).append("× ").append(s.getHoverName().getString());
            Premios.dar(jugador, s);
        }
        Premios.sonar(jugador, SoundEvents.PLAYER_LEVELUP, 0.8F, 1.4F);
        jugador.sendSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎄 Día " + dia + ": ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal(que.toString()).withStyle(ChatFormatting.WHITE)));
        rellenar(cont, jugador, hoy);
    }

    /** Al conectarse: avisa si tiene el regalo de hoy sin abrir. */
    public static void alConectar(ServerPlayer jugador) {
        int hoy = diaDeHoy();
        if (hoy > 0 && !abierto(jugador, hoy)) {
            jugador.sendSystemMessage(GestorEvento.prefijo()
                    .append(Component.literal("🎄 ¡Tienes el regalo del día " + hoy + " sin abrir! Usa ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("/calendario").withStyle(ChatFormatting.GOLD)));
        }
    }

    /** Menú de cofre de solo lectura: los clics abren regalos y no mueven objetos. */
    private static final class Ventana extends ChestMenu {
        private final SimpleContainer cont;
        private final ServerPlayer jugador;

        Ventana(int id, Inventory inv, SimpleContainer cont, ServerPlayer jugador) {
            super(MenuType.GENERIC_9x3, id, inv, cont, 3);
            this.cont = cont;
            this.jugador = jugador;
        }

        @Override
        public void clicked(int slot, int boton, ClickType tipo, Player player) {
            if (slot >= 0 && slot < 24 && tipo == ClickType.PICKUP) {
                reclamar(jugador, slot + 1, cont);
            }
            sendAllDataToRemote();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int i) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }
}

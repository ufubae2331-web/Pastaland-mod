package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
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

    /** Un premio del calendario: lo que se entrega y una descripción corta para la ventana. */
    private static ItemStack libro(HolderLookup.Provider reg, ResourceKey<Enchantment> encantamiento, int nivel) {
        Holder<Enchantment> h = reg.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(encantamiento);
        return EnchantmentHelper.createBook(new EnchantmentInstance(h, nivel));
    }

    /**
     * Premio de cada día, pensado para un survival avanzado: libros encantados de nivel máximo,
     * materiales escasos y cosas que ahorran tiempo, pero nada que rompa el juego (ni élitros, ni
     * manzanas encantadas, ni armadura hecha). El día 24 es el más especial.
     */
    public static List<ItemStack> premio(int dia, HolderLookup.Provider reg) {
        List<ItemStack> p = new ArrayList<>();
        switch (dia) {
            case 1 -> p.add(new ItemStack(Items.GOLDEN_CARROT, 32));
            case 2 -> p.add(libro(reg, Enchantments.UNBREAKING, 3));
            case 3 -> p.add(new ItemStack(Items.ENDER_PEARL, 16));
            case 4 -> p.add(new ItemStack(Items.SHULKER_SHELL, 2));
            case 5 -> p.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 16));
            case 6 -> {
                p.add(Premios.disco(0));
                p.add(Premios.galletas(16));
            }
            case 7 -> p.add(libro(reg, Enchantments.EFFICIENCY, 5));
            case 8 -> p.add(new ItemStack(Items.DIAMOND, 4));
            case 9 -> p.add(new ItemStack(Items.BLAZE_ROD, 12));
            case 10 -> p.add(libro(reg, Enchantments.PROTECTION, 4));
            case 11 -> p.add(new ItemStack(Items.ANCIENT_DEBRIS, 2));
            case 12 -> {
                p.add(Premios.disco(1));
                p.add(new ItemStack(Items.CAKE));
            }
            case 13 -> p.add(libro(reg, Enchantments.FEATHER_FALLING, 4));
            case 14 -> p.add(new ItemStack(Items.GOLDEN_APPLE, 6));
            case 15 -> p.add(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
            case 16 -> p.add(libro(reg, Enchantments.FORTUNE, 3));
            case 17 -> p.add(new ItemStack(Items.SHULKER_SHELL, 2));
            case 18 -> {
                p.add(Premios.disco(2));
                p.add(new ItemStack(Items.NAME_TAG, 3));
            }
            case 19 -> p.add(libro(reg, Enchantments.MENDING, 1));
            case 20 -> p.add(new ItemStack(Items.TOTEM_OF_UNDYING));
            case 21 -> p.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 32));
            case 22 -> p.add(libro(reg, Enchantments.LOOTING, 3));
            case 23 -> {
                p.add(Premios.disco(3));
                p.add(new ItemStack(Items.ANCIENT_DEBRIS, 2));
            }
            case 24 -> {
                p.add(Premios.gorroEdicion(ano()));
                p.add(new ItemStack(Items.NETHERITE_INGOT));
                p.add(new ItemStack(Items.CAKE));
                p.add(new ItemStack(Items.FIREWORK_ROCKET, 16));
            }
            default -> p.add(Premios.galletas(8));
        }
        return p;
    }

    /** Nombre traducible de un premio (cada jugador lo ve en su idioma): "2× Libro encantado (Reparación)". */
    public static MutableComponent describir(List<ItemStack> premios) {
        MutableComponent texto = Component.empty();
        for (int i = 0; i < premios.size(); i++) {
            ItemStack s = premios.get(i);
            if (i > 0) texto.append(Component.literal(", "));
            if (s.getCount() > 1) texto.append(Component.literal(s.getCount() + "× "));
            texto.append(s.getHoverName());
            ItemEnchantments libro = s.get(DataComponents.STORED_ENCHANTMENTS);
            if (libro != null && !libro.isEmpty()) {
                for (var e : libro.entrySet()) {
                    texto.append(Component.literal(" (")).append(Enchantment.getFullname(e.getKey(), e.getIntValue())).append(Component.literal(")"));
                }
            }
        }
        return texto;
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
        boolean recuperar = PastaLandEventos.config().calendarioRecuperar;
        for (int dia = 1; dia <= 24; dia++) {
            ItemStack icono;
            if (abierto(jugador, dia)) {
                icono = icono(Items.LIME_STAINED_GLASS_PANE, "Día " + dia + " ✔", ChatFormatting.GREEN, "Ya lo abriste:");
                List<Component> lore = new ArrayList<>(icono.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
                lore.add(describir(premio(dia, jugador.registryAccess())).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.WHITE)));
                icono.set(DataComponents.LORE, new ItemLore(lore));
            } else if (dia == hoy) {
                icono = icono(Items.CHEST, "Día " + dia + " · ¡Ábreme!", ChatFormatting.GOLD, "Haz clic para abrir el regalo de hoy");
                icono.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            } else if (dia < hoy && recuperar && hoy - dia <= RECUPERAR) {
                icono = icono(Items.ENDER_CHEST, "Día " + dia + " · sin abrir", ChatFormatting.YELLOW,
                        "Te lo perdiste, pero aún puedes abrirlo", "Haz clic para recuperarlo");
            } else if (dia < hoy) {
                icono = icono(Items.GRAY_STAINED_GLASS_PANE, "Día " + dia, ChatFormatting.DARK_GRAY, "Este día ya pasó");
            } else {
                icono = icono(Items.RED_STAINED_GLASS_PANE, "Día " + dia + " 🔒", ChatFormatting.RED, "Todavía no");
            }
            icono.setCount(dia);
            cont.setItem(dia - 1, icono);
        }
        cont.setItem(26, icono(Items.BOOK, "¿Cómo funciona?", ChatFormatting.AQUA,
                "Cada día del 1 al 24 de diciembre", "puedes abrir un regalo.",
                recuperar ? "Puedes recuperar los " + RECUPERAR + " últimos días que te pierdas." : "Si te pierdes un día, se pierde.",
                "¡El del día 24 es especial! (con 12 días abiertos o más)"));
    }

    static ItemStack icono(Item item, String nombre, ChatFormatting color, String... lore) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(nombre).withStyle(st -> st.withItalic(false).withColor(color)));
        List<Component> lineas = new ArrayList<>();
        for (String l : lore) lineas.add(Component.literal(l).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)));
        s.set(DataComponents.LORE, new ItemLore(lineas));
        return s;
    }

    /** Cuántos días atrás se pueden recuperar. */
    private static final int RECUPERAR = 3;

    private static int abiertos(ServerPlayer j) {
        int n = 0;
        for (int d = 1; d <= 24; d++) if (abierto(j, d)) n++;
        return n;
    }

    private static void reclamar(ServerPlayer jugador, int dia, SimpleContainer cont) {
        int hoy = diaDeHoy();
        boolean valido = dia == hoy || (dia < hoy && hoy - dia <= RECUPERAR && PastaLandEventos.config().calendarioRecuperar);
        if (!valido || abierto(jugador, dia)) {
            Premios.sonar(jugador, SoundEvents.VILLAGER_NO, 0.8F, 1.0F);
            return;
        }
        DatosEvento datos = DatosEvento.get();
        datos.calendario.computeIfAbsent(jugador.getUUID().toString(), k -> new HashSet<>()).add(ano() + "-" + dia);
        DatosEvento.marcar();
        List<ItemStack> premios = premio(dia, jugador.registryAccess());
        // El lingote del día 24 es para quien siguió el calendario (si no, una cuenta nueva el 24 se llevaba casi
        // dos lingotes de netherita de golpe).
        if (dia == 24 && abiertos(jugador) < 12) {
            premios.replaceAll(st -> st.is(Items.NETHERITE_INGOT) ? new ItemStack(Items.ANCIENT_DEBRIS) : st);
        }
        premios.forEach(s -> Premios.dar(jugador, s.copy()));
        Premios.sonar(jugador, SoundEvents.PLAYER_LEVELUP, 0.8F, 1.4F);
        jugador.sendSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎄 Día " + dia + ": ").withStyle(ChatFormatting.GOLD))
                .append(describir(premios).withStyle(ChatFormatting.WHITE)));
        rellenar(cont, jugador, hoy);
    }

    /** Al conectarse: avisa si tiene el regalo de hoy sin abrir. */
    public static void alConectar(ServerPlayer jugador) {
        int hoy = diaDeHoy();
        if (hoy == 0) return;
        int pendientes = 0;
        for (int d = PastaLandEventos.config().calendarioRecuperar ? 1 : hoy; d <= hoy; d++) {
            if (!abierto(jugador, d)) pendientes++;
        }
        if (pendientes > 0) {
            jugador.sendSystemMessage(GestorEvento.prefijo()
                    .append(Component.literal("🎄 Tienes " + (pendientes == 1 ? "1 regalo" : pendientes + " regalos")
                            + " del Calendario de Adviento sin abrir. Usa ").withStyle(ChatFormatting.WHITE))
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

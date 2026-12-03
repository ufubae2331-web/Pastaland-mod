package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Mercadillo navideño: un puesto (lo coloca un OP) donde se canjean galletas por cosas de temporada.
 * Algunas ofertas piden además un mínimo de puntos de buenas acciones (los puntos no se gastan).
 */
public final class Mercadillo {

    /** Una oferta: qué se lleva (se crea al comprar), cuántas galletas cuesta y cuántos puntos pide. */
    private record Oferta(Function<ServerPlayer, ItemStack> producto, int galletas, int puntos, String nota) {
    }

    private static final List<Oferta> OFERTAS = List.of(
            new Oferta(j -> gorro(0xC8202A, "Gorro de Navidad"), 16, 0, ""),
            new Oferta(j -> gorro(0x2E8B3A, "Gorro de duende"), 16, 0, ""),
            new Oferta(j -> new ItemStack(Items.FIREWORK_ROCKET, 8), 10, 0, ""),
            new Oferta(j -> new ItemStack(Items.LANTERN, 4), 8, 0, ""),
            new Oferta(j -> new ItemStack(Items.RED_CANDLE, 4), 6, 0, ""),
            new Oferta(j -> new ItemStack(Items.GREEN_CANDLE, 4), 6, 0, ""),
            new Oferta(j -> new ItemStack(Items.RED_WOOL, 16), 6, 0, ""),
            new Oferta(j -> new ItemStack(Items.GREEN_WOOL, 16), 6, 0, ""),
            new Oferta(j -> new ItemStack(Items.SNOW_BLOCK, 16), 4, 0, ""),
            new Oferta(j -> new ItemStack(Items.PACKED_ICE, 16), 8, 0, ""),
            new Oferta(j -> new ItemStack(Items.SPRUCE_SAPLING, 4), 6, 0, ""),
            new Oferta(j -> new ItemStack(Items.PUMPKIN_PIE, 4), 6, 0, ""),
            new Oferta(j -> new ItemStack(Items.CAKE), 10, 0, ""),
            new Oferta(j -> Premios.saco("Regalo sorpresa del mercadillo", Premios.contenidoRegalo(j.getRandom())), 20, 0, "Contenido sorpresa"),
            new Oferta(j -> Premios.disco(j.getRandom().nextInt(Premios.VILLANCICOS.length)), 24, 5, "Un villancico al azar"),
            new Oferta(j -> new ItemStack(Items.GOLDEN_CARROT, 8), 16, 3, ""),
            new Oferta(j -> new ItemStack(Items.NAME_TAG), 20, 5, ""),
            new Oferta(j -> new ItemStack(Items.EXPERIENCE_BOTTLE, 8), 32, 10, ""),
            new Oferta(j -> new ItemStack(Items.SADDLE), 24, 8, "Para tu reno")
    );

    private static final int[] HUECOS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private static Interaction caja;
    private static final List<Display> PARTES = new ArrayList<>();

    private Mercadillo() {
    }

    private static boolean activo() {
        return GestorEvento.activo() && PastaLandEventos.config().mercadillo;
    }

    private static ItemStack gorro(int color, String nombre) {
        ItemStack s = new ItemStack(Items.LEATHER_HELMET);
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        s.set(DataComponents.CUSTOM_NAME, Component.literal(nombre).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.RED)));
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Mercadillo navideño de PastaLand").withStyle(ChatFormatting.GRAY))));
        return s;
    }

    // ---- Puesto ------------------------------------------------------------------------------

    public static String colocar(ServerPlayer op) {
        var p = op.blockPosition();
        DatosEvento.get().mercadillo = new DatosEvento.Posicion(op.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ());
        DatosEvento.marcar();
        quitarPuesto();
        return null;
    }

    public static void quitar() {
        DatosEvento.get().mercadillo = null;
        DatosEvento.marcar();
        quitarPuesto();
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (tick % 20 != 0) return;
        DatosEvento.Posicion pos = DatosEvento.get().mercadillo;
        if (!activo() || pos == null) {
            quitarPuesto();
            return;
        }
        ServerLevel level = server.overworld();
        boolean cerca = Lugares.jugadorCerca(level, pos.x() + 0.5, pos.z() + 0.5, 64) != null;
        if (cerca && caja == null && level.isLoaded(new net.minecraft.core.BlockPos(pos.x(), pos.y(), pos.z()))) construir(level, pos);
        else if (!cerca && caja != null) quitarPuesto();
    }

    private static void construir(ServerLevel level, DatosEvento.Posicion pos) {
        Vec3 b = new Vec3(pos.x() + 0.5, pos.y(), pos.z() + 0.5);
        var madera = Blocks.SPRUCE_PLANKS.defaultBlockState();
        var tronco = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        // Mostrador, postes y toldo de rayas rojas y blancas.
        PARTES.add(Piezas.bloque(level, b, madera, new Vector3f(0F, 0.45F, 0F), new Vector3f(2.6F, 0.9F, 0.9F), new org.joml.Quaternionf(), false));
        for (float x : new float[]{-1.2F, 1.2F}) {
            PARTES.add(Piezas.bloque(level, b, tronco, new Vector3f(x, 1.4F, -0.35F), new Vector3f(0.15F, 2.8F, 0.15F), new org.joml.Quaternionf(), false));
        }
        for (int i = 0; i < 6; i++) {
            var lana = (i % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL).defaultBlockState();
            PARTES.add(Piezas.bloque(level, b, lana, new Vector3f(-1.25F + i * 0.5F + 0.25F, 2.85F, 0.1F), new Vector3f(0.5F, 0.12F, 1.3F),
                    new org.joml.Quaternionf().rotationX(-0.25F), false));
        }
        PARTES.add(Piezas.bloque(level, b, Blocks.LANTERN.defaultBlockState(), new Vector3f(-0.9F, 1.08F, 0F), 0.4F, true));
        PARTES.add(Piezas.bloque(level, b, Blocks.LANTERN.defaultBlockState(), new Vector3f(0.9F, 1.08F, 0F), 0.4F, true));
        PARTES.add(Piezas.bloque(level, b, Blocks.CAKE.defaultBlockState(), new Vector3f(0F, 1.1F, 0F), 0.5F, false));
        Display.TextDisplay cartel = Piezas.texto(level, b.add(0, 3.4, 0), Component.literal("🎪 Mercadillo navideño\n")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Clic derecho en el mostrador").withStyle(ChatFormatting.WHITE)));
        PARTES.add(cartel);
        for (Display d : PARTES) Piezas.anadir(level, d);
        caja = Piezas.interaccion(level, b, 2.8F, 1.2F);
        Piezas.anadir(level, caja);
    }

    private static void quitarPuesto() {
        PARTES.forEach(Piezas::quitar);
        PARTES.clear();
        if (caja != null) Piezas.quitar(caja);
        caja = null;
    }

    public static boolean alInteractuar(ServerPlayer j, Entity e) {
        if (caja == null || e != caja) return false;
        abrir(j);
        return true;
    }

    // ---- Ventana ----------------------------------------------------------------------------

    /** Desde el comando: si hay puesto, hay que estar en él. Devuelve un error o null. */
    public static String abrirDesdeComando(ServerPlayer j) {
        if (!activo()) return "El mercadillo está cerrado.";
        DatosEvento.Posicion p = DatosEvento.get().mercadillo;
        if (p != null && j.distanceToSqr(p.x() + 0.5, p.y(), p.z() + 0.5) > 12 * 12) {
            return "El mercadillo está en " + p.x() + " " + p.y() + " " + p.z() + ". ¡Ve al puesto!";
        }
        abrir(j);
        return null;
    }

    public static void abrir(ServerPlayer j) {
        if (!activo()) return;
        SimpleContainer cont = new SimpleContainer(54);
        rellenar(cont, j);
        j.openMenu(new SimpleMenuProvider((id, inv, p) -> new Ventana(id, inv, cont, j),
                Component.literal("🎪 Mercadillo navideño")));
    }

    private static int galletas(ServerPlayer j) {
        return j.getInventory().clearOrCountMatchingItems(s -> s.is(Items.COOKIE), 0, j.inventoryMenu.getCraftSlots());
    }

    private static int puntos(ServerPlayer j) {
        return DatosEvento.get().buenas.getOrDefault(j.getUUID().toString(), 0);
    }

    private static void rellenar(SimpleContainer cont, ServerPlayer j) {
        ItemStack relleno = icono(Items.RED_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 54; i++) cont.setItem(i, i % 2 == 0 ? relleno.copy() : icono(Items.LIME_STAINED_GLASS_PANE, " "));
        for (int i = 9; i < 45; i++) if (i % 9 != 0 && i % 9 != 8) cont.setItem(i, ItemStack.EMPTY);
        int g = galletas(j);
        int p = puntos(j);
        cont.setItem(4, icono(Items.COOKIE, "Tienes " + g + " galletas · " + p + " puntos de buenas acciones",
                "Las galletas se consiguen con Papá Noel,", "en regalos y en las misiones.",
                "Los puntos no se gastan: solo se piden."));
        for (int i = 0; i < OFERTAS.size() && i < HUECOS.length; i++) {
            Oferta o = OFERTAS.get(i);
            ItemStack s = o.producto().apply(j).copy();
            List<Component> lore = new ArrayList<>();
            ItemLore viejo = s.get(DataComponents.LORE);
            if (viejo != null) lore.addAll(viejo.lines());
            if (!o.nota().isEmpty()) lore.add(gris(o.nota()));
            boolean alcanza = g >= o.galletas();
            boolean merece = p >= o.puntos();
            lore.add(Component.literal("Precio: " + o.galletas() + " galletas").withStyle(st -> st.withItalic(false)
                    .withColor(alcanza ? ChatFormatting.GOLD : ChatFormatting.RED)));
            if (o.puntos() > 0) {
                lore.add(Component.literal("Pide " + o.puntos() + " puntos de buenas acciones").withStyle(st -> st.withItalic(false)
                        .withColor(merece ? ChatFormatting.GREEN : ChatFormatting.RED)));
            }
            lore.add(gris(alcanza && merece ? "Clic para comprar" : "Todavía no puedes comprarlo"));
            s.set(DataComponents.LORE, new ItemLore(lore));
            cont.setItem(HUECOS[i], s);
        }
    }

    private static Component gris(String t) {
        return Component.literal(t).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY));
    }

    private static ItemStack icono(Item item, String nombre, String... lore) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(nombre).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
        List<Component> lineas = new ArrayList<>();
        for (String l : lore) lineas.add(gris(l));
        s.set(DataComponents.LORE, new ItemLore(lineas));
        return s;
    }

    private static void comprar(ServerPlayer j, Oferta o, SimpleContainer cont) {
        if (puntos(j) < o.puntos()) {
            Premios.sonar(j, SoundEvents.VILLAGER_NO, 0.8F, 1F);
            return;
        }
        if (galletas(j) < o.galletas()) {
            Premios.sonar(j, SoundEvents.VILLAGER_NO, 0.8F, 1F);
            return;
        }
        j.getInventory().clearOrCountMatchingItems(s -> s.is(Items.COOKIE), o.galletas(), j.inventoryMenu.getCraftSlots());
        Premios.dar(j, o.producto().apply(j));
        Estadisticas.sumar(j, Estadisticas.MERCADILLO, 1);
        Premios.sonar(j, SoundEvents.VILLAGER_YES, 0.8F, 1.2F);
        Premios.sonar(j, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 1.4F);
        rellenar(cont, j);
    }

    private static final class Ventana extends ChestMenu {
        private final SimpleContainer cont;
        private final ServerPlayer j;

        Ventana(int id, Inventory inv, SimpleContainer cont, ServerPlayer j) {
            super(MenuType.GENERIC_9x6, id, inv, cont, 6);
            this.cont = cont;
            this.j = j;
        }

        @Override
        public void clicked(int slot, int boton, ClickType tipo, Player player) {
            if (tipo == ClickType.PICKUP && slot >= 0 && slot < 54) {
                for (int i = 0; i < OFERTAS.size() && i < HUECOS.length; i++) {
                    if (HUECOS[i] == slot) comprar(j, OFERTAS.get(i), cont);
                }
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

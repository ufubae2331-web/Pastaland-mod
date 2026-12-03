package net.pastaland.eventos.panel;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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
import net.pastaland.eventos.config.ConfigEvento;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.CasasIluminadas;
import net.pastaland.eventos.funciones.Chimeneas;
import net.pastaland.eventos.funciones.KrampusGigante;
import net.pastaland.eventos.funciones.Mercadillo;
import net.pastaland.eventos.funciones.Premios;
import net.pastaland.eventos.funciones.RenosPerdidos;
import net.pastaland.eventos.funciones.RinconFoto;
import net.pastaland.eventos.funciones.Tesoros;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Tercera página del panel: búsqueda del tesoro, renos perdidos, Krampus Gigante, mercadillo, casas
 * iluminadas, chimeneas, música por zonas, rincón de la foto y objeto de colección.
 */
public final class PanelExtras {

    private record Interruptor(Item icono, String nombre, String descripcion, Function<ConfigEvento, Boolean> leer,
                               BiConsumer<ConfigEvento, Boolean> escribir) {
    }

    private record Boton(Item icono, String nombre, String descripcion, Function<ServerPlayer, String> hacer) {
    }

    private static final Map<Integer, Interruptor> INTERRUPTORES = new TreeMap<>();
    private static final Map<Integer, Boton> BOTONES = new TreeMap<>();

    static {
        INTERRUPTORES.put(10, new Interruptor(Items.COMPASS, "Búsqueda del tesoro", "Tesoros diarios con pistas y premio semanal",
                c -> c.busquedaTesoro, (c, v) -> c.busquedaTesoro = v));
        INTERRUPTORES.put(11, new Interruptor(Items.LEAD, "Papá Noel perdido", "Un día al azar se escapan 4 renos",
                c -> c.papaNoelPerdido, (c, v) -> c.papaNoelPerdido = v));
        INTERRUPTORES.put(12, new Interruptor(Items.WITHER_SKELETON_SKULL, "Pesadilla del Krampus", "Portal, casa encantada y jefe (31/12)",
                c -> c.krampusGigante, (c, v) -> c.krampusGigante = v));
        INTERRUPTORES.put(13, new Interruptor(Items.CAKE, "Mercadillo navideño", "Canjear galletas (/navidad mercadillo)",
                c -> c.mercadillo, (c, v) -> c.mercadillo = v));
        INTERRUPTORES.put(14, new Interruptor(Items.GLOWSTONE, "Casas iluminadas", "Inscribir la casa y votar visitándola",
                c -> c.casasIluminadas, (c, v) -> c.casasIluminadas = v));
        INTERRUPTORES.put(15, new Interruptor(Items.CAMPFIRE, "Chimeneas", "Chispas en las fogatas y Papá Noel en Nochebuena",
                c -> c.chimeneas, (c, v) -> c.chimeneas = v));
        INTERRUPTORES.put(16, new Interruptor(Items.NOTE_BLOCK, "Música por zonas", "Villancicos cerca de duendes y de la foto",
                c -> c.musicaZonas, (c, v) -> c.musicaZonas = v));
        INTERRUPTORES.put(19, new Interruptor(Items.PLAYER_HEAD, "Bola de colección", "Recuerdo del año para quien entre",
                c -> c.coleccionable, (c, v) -> c.coleccionable = v));

        BOTONES.put(28, new Boton(Items.MAP, "Tesoros nuevos ahora", "Cambia los tesoros de hoy", j -> {
            Tesoros.regenerar();
            return null;
        }));
        BOTONES.put(29, new Boton(Items.LEAD, "Perder los renos ahora", "Empieza la búsqueda de los 4 renos",
                j -> RenosPerdidos.empezar(j.level().getServer())));
        BOTONES.put(30, new Boton(Items.WITHER_SKELETON_SKULL, "Abrir la Pesadilla del Krampus", "Sale un portal delante de ti",
                KrampusGigante::empezar));
        BOTONES.put(31, new Boton(Items.BARRIER, "Cancelar la Pesadilla", "Todos vuelven a casa, sin premios", j -> {
            KrampusGigante.cancelar(j.level().getServer());
            return null;
        }));
        BOTONES.put(32, new Boton(Items.SPRUCE_PLANKS, "Poner el mercadillo aquí", "El puesto se arma donde estás", Mercadillo::colocar));
        BOTONES.put(33, new Boton(Items.GOLDEN_HELMET, "Casas: terminar y premiar", "Trofeo y cartel en el spawn",
                j -> CasasIluminadas.terminar(j.level().getServer())));
        BOTONES.put(34, new Boton(Items.CAMPFIRE, "Papá Noel por las chimeneas", "Lo que pasa solo en Nochebuena", j -> {
            int n = Chimeneas.bajarPorChimeneas(j.level().getServer());
            return n > 0 ? null : "No hay fogatas encendidas cerca de ningún jugador.";
        }));
        BOTONES.put(37, new Boton(Items.PAINTING, "Rincón de la foto aquí", "El fondo queda 3 bloques delante de donde miras",
                RinconFoto::colocar));
        BOTONES.put(38, new Boton(Items.BARRIER, "Quitar el rincón de la foto", "", j -> {
            RinconFoto.quitar();
            return null;
        }));
    }

    private PanelExtras() {
    }

    public static void abrir(ServerPlayer op) {
        SimpleContainer cont = new SimpleContainer(54);
        rellenar(cont);
        op.openMenu(new SimpleMenuProvider((id, inv, p) -> new Ventana(id, inv, cont, op), Component.literal("⚙ Más actividades · PastaLand")));
    }

    private static void rellenar(SimpleContainer cont) {
        ConfigEvento c = PastaLandEventos.config();
        ItemStack relleno = icono(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
        for (int i = 0; i < 54; i++) cont.setItem(i, relleno.copy());
        DatosEvento d = DatosEvento.get();
        long tesoros = d.tesoros.stream().filter(t -> t.encontradoPor().isEmpty()).count();
        cont.setItem(4, icono(Items.FIREWORK_STAR, "Más actividades", ChatFormatting.LIGHT_PURPLE,
                "Tesoros sin encontrar hoy: " + tesoros,
                "Renos: " + d.renosEstado.toLowerCase() + (d.renosDia.isEmpty() ? "" : " (día sorpresa: " + d.renosDia + ")"),
                "Pesadilla del Krampus: " + (KrampusGigante.enCurso() ? net.pastaland.eventos.krampus.Pesadilla.estado() : "31 de diciembre a las " + c.krampusGiganteHora + " h"),
                "Casas inscritas: " + d.casas.size() + " · votos: " + d.casasVotos.size(),
                "Fogatas vistas: " + Chimeneas.vistas()));
        cont.setItem(0, icono(Items.ARROW, "◀ Volver al panel", ChatFormatting.YELLOW));
        for (Map.Entry<Integer, Interruptor> e : INTERRUPTORES.entrySet()) {
            Interruptor it = e.getValue();
            boolean on = it.leer().apply(c);
            ItemStack s = icono(it.icono(), (on ? "✔ " : "✘ ") + it.nombre(), on ? ChatFormatting.GREEN : ChatFormatting.RED,
                    it.descripcion(), on ? "Activado · clic para desactivar" : "Desactivado · clic para activar");
            if (on) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            cont.setItem(e.getKey(), s);
        }
        for (Map.Entry<Integer, Boton> e : BOTONES.entrySet()) {
            cont.setItem(e.getKey(), icono(e.getValue().icono(), "▶ " + e.getValue().nombre(), ChatFormatting.GOLD, e.getValue().descripcion()));
        }
    }

    private static ItemStack icono(Item item, String nombre, ChatFormatting color, String... lore) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(nombre).withStyle(st -> st.withItalic(false).withColor(color)));
        List<Component> lineas = new ArrayList<>();
        for (String l : lore) {
            if (!l.isEmpty()) lineas.add(Component.literal(l).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)));
        }
        s.set(DataComponents.LORE, new ItemLore(lineas));
        return s;
    }

    private static final class Ventana extends ChestMenu {
        private final SimpleContainer cont;
        private final ServerPlayer op;

        Ventana(int id, Inventory inv, SimpleContainer cont, ServerPlayer op) {
            super(MenuType.GENERIC_9x6, id, inv, cont, 6);
            this.cont = cont;
            this.op = op;
        }

        @Override
        public void clicked(int slot, int boton, ClickType tipo, Player player) {
            if (tipo != ClickType.PICKUP) {
                sendAllDataToRemote();
                return;
            }
            if (slot == 0) {
                PanelOp.abrir(op);
                return;
            }
            Interruptor it = INTERRUPTORES.get(slot);
            if (it != null) {
                ConfigEvento c = PastaLandEventos.config();
                boolean nuevo = !it.leer().apply(c);
                it.escribir().accept(c, nuevo);
                c.guardar();
                PastaLandEventos.LOGGER.info("{} ha {} «{}» desde el panel", op.getGameProfile().name(), nuevo ? "activado" : "desactivado", it.nombre());
                Premios.sonar(op, SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, 1.2F);
                rellenar(cont);
                sendAllDataToRemote();
                return;
            }
            Boton b = BOTONES.get(slot);
            if (b == null) {
                sendAllDataToRemote();
                return;
            }
            op.closeContainer();
            PastaLandEventos.LOGGER.info("{} ha usado «{}» desde el panel", op.getGameProfile().name(), b.nombre());
            String error = b.hacer().apply(op);
            op.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(error != null ? error : "Hecho: " + b.nombre())
                    .withStyle(error != null ? ChatFormatting.YELLOW : ChatFormatting.GREEN)));
            Premios.sonar(op, SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, 1.2F);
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

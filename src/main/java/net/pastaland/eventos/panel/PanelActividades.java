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
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.AmigoInvisible;
import net.pastaland.eventos.funciones.Concurso;
import net.pastaland.eventos.funciones.Duelo;
import net.pastaland.eventos.funciones.Premios;
import net.pastaland.eventos.funciones.Resumen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/** Segunda página del panel: amigo invisible, concurso, duelo de construcción y Premios PastaLand. */
public final class PanelActividades {

    /** Un botón: icono, nombre, descripción y qué hace (devuelve un error o null). */
    private record Boton(Item icono, String nombre, String descripcion, Function<ServerPlayer, String> hacer) {
    }

    private static final Map<Integer, Boton> BOTONES = new TreeMap<>();

    static {
        // Fila 1: amigo invisible
        BOTONES.put(10, new Boton(Items.PINK_BUNDLE, "Amigo invisible: sortear", "Entre los jugadores conectados (3 o más)",
                j -> AmigoInvisible.sortear(j.level().getServer())));
        BOTONES.put(11, new Boton(Items.PAPER, "Amigo invisible: quién regaló", "Sin desvelar las parejas", j -> {
            j.sendSystemMessage(AmigoInvisible.estado());
            return null;
        }));
        BOTONES.put(12, new Boton(Items.CHEST, "Amigo invisible: abrir regalos", "También se abre solo en la ceremonia del árbol", j -> {
            if (!AmigoInvisible.enCurso()) return "No hay amigo invisible en marcha.";
            AmigoInvisible.revelar(j.level().getServer());
            return null;
        }));
        // Fila 2: concurso
        BOTONES.put(19, new Boton(Items.CARVED_PUMPKIN, "Concurso: mejor muñeco de nieve", "Abre la inscripción",
                j -> Concurso.empezar(j.level().getServer(), "Mejor muñeco de nieve")));
        BOTONES.put(20, new Boton(Items.LANTERN, "Concurso: casa mejor decorada", "Abre la inscripción",
                j -> Concurso.empezar(j.level().getServer(), "Casa mejor decorada")));
        BOTONES.put(21, new Boton(Items.OAK_SIGN, "Concurso: abrir votación", "Cierra la inscripción y empieza a votarse",
                j -> Concurso.abrirVotacion(j.level().getServer())));
        BOTONES.put(22, new Boton(Items.GOLDEN_HELMET, "Concurso: terminar y premiar", "Podio, regalos y trofeo",
                j -> Concurso.terminar(j.level().getServer())));
        // Fila 3: duelo
        BOTONES.put(28, new Boton(Items.SCAFFOLDING, "Duelo: marcar la arena aquí", "Parcelas de 11×11 en fila hacia el este",
                Duelo::marcarArena));
        BOTONES.put(29, new Boton(Items.BRICKS, "Duelo: empezar (10 min)", "30 s para apuntarse, tema sorpresa",
                j -> Duelo.empezar(j.level().getServer(), 10)));
        BOTONES.put(30, new Boton(Items.CLOCK, "Duelo: terminar ya", "Devuelve los inventarios y abre la votación", j -> {
            if (!Duelo.enCurso()) return "No hay ningún duelo en marcha.";
            Duelo.terminarConstruccion(j.level().getServer(), true);
            return null;
        }));
        // Fila 4: Premios PastaLand
        BOTONES.put(37, new Boton(Items.WRITTEN_BOOK, "Premios: ver mi libro", "Vista previa con los datos de ahora", j -> {
            Resumen.vistaPrevia(j);
            return null;
        }));
        BOTONES.put(38, new Boton(Items.NETHER_STAR, "Premios PastaLand: ceremonia", "Títulos, trofeos, libros y salón de la fama",
                j -> Resumen.empezar(j.level().getServer())));
        BOTONES.put(39, new Boton(Items.BARRIER, "Borrar salón de la fama", "Quita el cartel junto al árbol", j -> {
            Resumen.borrarSalon();
            return null;
        }));
    }

    private PanelActividades() {
    }

    public static void abrir(ServerPlayer op) {
        SimpleContainer cont = new SimpleContainer(54);
        ItemStack relleno = icono(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
        for (int i = 0; i < 54; i++) cont.setItem(i, relleno.copy());
        DatosEvento d = DatosEvento.get();
        cont.setItem(4, icono(Items.FIREWORK_STAR, "Actividades", ChatFormatting.LIGHT_PURPLE,
                "Amigo invisible: " + (AmigoInvisible.enCurso() ? "en marcha" : "no"),
                "Concurso: " + (d.concursoFase.equals("NADA") ? "no" : d.concursoTema + " (" + d.concursoFase.toLowerCase() + ")"),
                "Duelo: " + (Duelo.enCurso() ? "en marcha" : "no") + " · arena " + (d.duelArena == null ? "sin marcar" : "marcada")));
        cont.setItem(0, icono(Items.ARROW, "◀ Volver al panel", ChatFormatting.YELLOW));
        for (Map.Entry<Integer, Boton> e : BOTONES.entrySet()) {
            cont.setItem(e.getKey(), icono(e.getValue().icono(), "▶ " + e.getValue().nombre(), ChatFormatting.GOLD, e.getValue().descripcion()));
        }
        op.openMenu(new SimpleMenuProvider((id, inv, p) -> new Ventana(id, inv, cont, op), Component.literal("⚙ Actividades · PastaLand")));
    }

    private static ItemStack icono(Item item, String nombre, ChatFormatting color, String... lore) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(nombre).withStyle(st -> st.withItalic(false).withColor(color)));
        List<Component> lineas = new ArrayList<>();
        for (String l : lore) lineas.add(Component.literal(l).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)));
        s.set(DataComponents.LORE, new ItemLore(lineas));
        return s;
    }

    private static final class Ventana extends ChestMenu {
        private final ServerPlayer op;

        Ventana(int id, Inventory inv, SimpleContainer cont, ServerPlayer op) {
            super(MenuType.GENERIC_9x6, id, inv, cont, 6);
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
            Boton b = BOTONES.get(slot);
            if (b == null) {
                sendAllDataToRemote();
                return;
            }
            op.closeContainer();
            String error = b.hacer().apply(op);
            if (error != null) op.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(error).withStyle(ChatFormatting.YELLOW)));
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

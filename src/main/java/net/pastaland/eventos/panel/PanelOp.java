package net.pastaland.eventos.panel;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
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
import net.pastaland.eventos.evento.AnoNuevo;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.evento.PapaNoel;
import net.pastaland.eventos.funciones.Arbol;
import net.pastaland.eventos.funciones.BuenosMalos;
import net.pastaland.eventos.funciones.Calendario;
import net.pastaland.eventos.funciones.Carreras;
import net.pastaland.eventos.funciones.GuerraBolas;
import net.pastaland.eventos.funciones.Krampus;
import net.pastaland.eventos.funciones.Premios;
import net.pastaland.eventos.funciones.Trineo;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Panel del OP ({@code /pastaland panel}): una ventana de cofre con un interruptor por cada función del
 * evento y botones para lanzar cosas en el momento. Los cambios se guardan en la configuración al instante.
 */
public final class PanelOp {

    private record Interruptor(Item icono, String nombre, String descripcion, Function<ConfigEvento, Boolean> leer,
                               java.util.function.BiConsumer<ConfigEvento, Boolean> escribir) {
    }

    private record Accion(Item icono, String nombre, String descripcion, Consumer<ServerPlayer> hacer) {
    }

    private static final List<Interruptor> INTERRUPTORES = List.of(
            new Interruptor(Items.SNOW_BLOCK, "Nevada continua", "El cielo no para de nevar", c -> c.nevadaContinua, (c, v) -> c.nevadaContinua = v),
            new Interruptor(Items.FEATHER, "Copos de nieve", "Copos visibles al aire libre", c -> c.particulasCopos, (c, v) -> c.particulasCopos = v),
            new Interruptor(Items.ICE, "Congelar agua", "El agua de biomas cálidos se congela", c -> c.congelarAgua, (c, v) -> c.congelarAgua = v),
            new Interruptor(Items.WATER_BUCKET, "Deshielo al terminar", "La nieve de biomas cálidos se derrite", c -> c.derretirAlTerminar, (c, v) -> c.derretirAlTerminar = v),
            new Interruptor(Items.COOKIE, "Papá Noel", "Comerciante ambulante → Papá Noel", c -> c.papaNoelActivo, (c, v) -> c.papaNoelActivo = v),
            new Interruptor(Items.LEATHER_HELMET, "Gorros, Krampus y renos", "Adornos con el paquete de recursos", c -> c.gorrosActivos, (c, v) -> c.gorrosActivos = v),
            new Interruptor(Items.FIREWORK_ROCKET, "Año Nuevo", "Cuenta atrás y fuegos a medianoche", c -> c.celebrarAnoNuevo, (c, v) -> c.celebrarAnoNuevo = v),
            new Interruptor(Items.CLOCK, "Números en el cielo", "La cuenta atrás se dibuja en el cielo", c -> c.cuentaAtrasCielo, (c, v) -> c.cuentaAtrasCielo = v),
            new Interruptor(Items.CHEST, "Regalos escondidos", "Aparecen regalos cerca de los jugadores", c -> c.regalosEscondidos, (c, v) -> c.regalosEscondidos = v),
            new Interruptor(Items.BOOK, "Calendario de Adviento", "Del 1 al 24 de diciembre (/calendario)", c -> c.calendarioAdviento, (c, v) -> c.calendarioAdviento = v),
            new Interruptor(Items.ENDER_CHEST, "Recuperar días del calendario", "Abrir más tarde los días perdidos", c -> c.calendarioRecuperar, (c, v) -> c.calendarioRecuperar = v),
            new Interruptor(Items.SNOWBALL, "Guerra de bolas", "Retroceso extra y batallas con marcador", c -> c.guerraBolas, (c, v) -> c.guerraBolas = v),
            new Interruptor(Items.CARVED_PUMPKIN, "Muñeco de la suerte", "Bendición al construir un gólem de nieve", c -> c.munecoSuerte, (c, v) -> c.munecoSuerte = v),
            new Interruptor(Items.CREEPER_HEAD, "Noche del Krampus", "Algunas noches salen los Krampus", c -> c.nocheKrampus, (c, v) -> c.nocheKrampus = v),
            new Interruptor(Items.WRITABLE_BOOK, "Buenos y malos", "Carbón para los malos, premios para los buenos", c -> c.buenosMalos, (c, v) -> c.buenosMalos = v),
            new Interruptor(Items.MINECART, "Trineo de Papá Noel", "Cruza el cielo cada noche soltando regalos", c -> c.trineo, (c, v) -> c.trineo = v),
            new Interruptor(Items.SADDLE, "Carreras de renos", "Carreras montado en reno", c -> c.carreras, (c, v) -> c.carreras = v),
            new Interruptor(Items.GOLDEN_CARROT, "Rudolph Dorado", "Renos especiales muy raros", c -> c.rudolphDorado, (c, v) -> c.rudolphDorado = v),
            new Interruptor(Items.REDSTONE_LAMP, "Luces de Navidad", "Bombillas en las vallas de las aldeas", c -> c.lucesNavidad, (c, v) -> c.lucesNavidad = v),
            new Interruptor(Items.SPRUCE_SAPLING, "Árbol comunitario", "Donaciones y reparto en Nochebuena", c -> c.arbolComunitario, (c, v) -> c.arbolComunitario = v),
            new Interruptor(Items.BELL, "Reparto automático en Nochebuena", "Ceremonia sola el 24 a la hora configurada", c -> c.arbolRepartoAutomatico, (c, v) -> c.arbolRepartoAutomatico = v),
            new Interruptor(Items.NOTE_BLOCK, "Música en el árbol", "Villancicos de fondo cerca del árbol", c -> c.arbolMusica, (c, v) -> c.arbolMusica = v),
            new Interruptor(Items.WRITABLE_BOOK, "Misiones diarias", "3 misiones al día con premios", c -> c.misionesDiarias, (c, v) -> c.misionesDiarias = v),
            new Interruptor(Items.EMERALD, "Duendes de Papá Noel", "Encargos de los duendes en las aldeas", c -> c.duendes, (c, v) -> c.duendes = v),
            new Interruptor(Items.JUKEBOX, "Coro de aldeanos", "Villancicos junto a la campana por la noche", c -> c.coroAldeanos, (c, v) -> c.coroAldeanos = v),
            new Interruptor(Items.MUSIC_DISC_CAT, "Villancicos", "Discos con villancicos en los premios", c -> c.villancicos, (c, v) -> c.villancicos = v)
    );

    private static final int[] HUECOS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};

    private static final List<Accion> ACCIONES = List.of(
            new Accion(Items.SNOWBALL, "Guerra de bolas: empezar / terminar", "Batalla con marcador en pantalla", j -> {
                MinecraftServer s = j.level().getServer();
                if (GuerraBolas.enCurso()) GuerraBolas.terminar(s);
                else GuerraBolas.empezar(s);
            }),
            new Accion(Items.CREEPER_HEAD, "Noche del Krampus ahora", "Hace de noche y empieza", j -> {
                MinecraftServer s = j.level().getServer();
                s.overworld().setDayTime(s.overworld().getDayTime() / 24000 * 24000 + 13000);
                Krampus.empezar(s);
            }),
            new Accion(Items.MINECART, "Lanzar el trineo", "Pasa ahora sobre un jugador al azar", j -> {
                if (!Trineo.lanzar(j.level().getServer())) aviso(j, "El trineo ya está volando o no hay jugadores en el Overworld.");
            }),
            new Accion(Items.SADDLE, "Iniciar carrera de renos", "Usa la salida y meta marcadas", j -> {
                String error = Carreras.preparar(j.level().getServer());
                if (error != null) aviso(j, error);
            }),
            new Accion(Items.COOKIE, "Papá Noel junto a mí", "Lo hace llegar bajando del cielo", j -> {
                if (!GestorEvento.activo()) aviso(j, "Activa primero el evento.");
                else PapaNoel.invocarCerca(j);
            }),
            new Accion(Items.FIREWORK_ROCKET, "Probar Año Nuevo", "Lanza la celebración ahora", j ->
                    AnoNuevo.celebrar(j.level().getServer(), PastaLandEventos.config().ahora().getYear() + 1)),
            new Accion(Items.SPRUCE_LOG, "Elegir este árbol", "Ponte pegado al tronco antes de pulsar", j -> {
                String error = Arbol.colocar(j);
                aviso(j, error != null ? error : "🎄 Árbol comunitario elegido.");
            }),
            new Accion(Items.BUNDLE, "Ceremonia del árbol ahora", "Cuenta atrás, Papá Noel y reparto de lo donado", j -> {
                String error = Arbol.empezarCeremonia(j.level().getServer());
                if (error != null) aviso(j, error);
            }),
            new Accion(Items.PAPER, "Ver lista de buenos y malos", "Con los puntos de cada uno", j -> j.sendSystemMessage(BuenosMalos.lista()))
    );

    private PanelOp() {
    }

    /** ¿El OP que usa ahora el panel tiene el paquete de recursos? (entonces se ve el fondo navideño). */
    static boolean fondo;

    /** Título de la ventana: con el paquete lleva delante el fondo navideño (un carácter de la fuente pastaland:panel). */
    static Component titulo(ServerPlayer op, String texto) {
        fondo = net.pastaland.eventos.evento.GorrosNavidad.puedeVer(op);
        if (!fondo) return Component.literal("⚙ " + texto + " · PastaLand");
        return Component.empty()
                .append(Component.literal("\uF801\uE000\uF802").withStyle(st -> st.withFont(
                        new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("pastaland", "panel")))
                        .withColor(ChatFormatting.WHITE)))
                .append(Component.literal("❄ " + texto + " ❄").withStyle(st -> st.withColor(0xFFE9A8).withBold(true)));
    }

    /** Lo que ocupa los huecos vacíos: nada si se ve el fondo navideño, cristal gris si no. */
    static ItemStack relleno() {
        return fondo ? ItemStack.EMPTY : icono(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
    }

    public static void abrir(ServerPlayer op) {
        SimpleContainer cont = new SimpleContainer(54);
        Component t = titulo(op, "Panel de Navidad");
        rellenar(cont);
        op.openMenu(new SimpleMenuProvider((id, inv, p) -> new Ventana(id, inv, cont, op), t));
    }

    private static void rellenar(SimpleContainer cont) {
        ConfigEvento c = PastaLandEventos.config();
        ItemStack relleno = relleno();
        for (int i = 0; i < 54; i++) cont.setItem(i, relleno.copy());

        boolean activo = GestorEvento.activo();
        cont.setItem(4, icono(activo ? Items.LIME_CONCRETE : Items.RED_CONCRETE,
                "Evento: " + c.modo.name() + (activo ? " (activo)" : " (inactivo)"), activo ? ChatFormatting.GREEN : ChatFormatting.RED,
                "Clic: AUTO → ACTIVADO → DESACTIVADO",
                "AUTO = del " + c.fechaInicio + " al " + c.fechaFin));
        int dia = Calendario.diaDeHoy();
        cont.setItem(0, icono(Items.KNOWLEDGE_BOOK, "Estado", ChatFormatting.AQUA,
                "Calendario: " + (dia > 0 ? "día " + dia : "cerrado (abre el 1 de diciembre)"),
                "Papá Noel cargados: " + PapaNoel.cantidad(),
                "Noche del Krampus: " + (Krampus.activa() ? "en curso" : "no"),
                "Donaciones al árbol: " + Arbol.donaciones()));
        cont.setItem(8, icono(Items.BARRIER, "Cerrar", ChatFormatting.RED));
        cont.setItem(6, icono(Items.FIREWORK_STAR, "Actividades", ChatFormatting.LIGHT_PURPLE,
                "Amigo invisible, concurso, duelo de", "construcción y Premios PastaLand"));
        cont.setItem(5, icono(Items.COMPASS, "Más actividades", ChatFormatting.LIGHT_PURPLE,
                "Tesoros, renos perdidos, Krampus Gigante, mercadillo,", "casas iluminadas, chimeneas, música y foto"));
        cont.setItem(2, icono(Items.CHEST, "Gestionar el árbol", ChatFormatting.GOLD,
                "Sacar o eliminar objetos donados", Arbol.donaciones() + " donaciones ahora"));
        cont.setItem(7, icono(Items.COMPARATOR, "Recargar configuración", ChatFormatting.AQUA,
                "Vuelve a leer config/pastaland-eventos.json", "(por si lo editaste a mano)"));

        for (int i = 0; i < INTERRUPTORES.size(); i++) {
            Interruptor it = INTERRUPTORES.get(i);
            boolean on = it.leer().apply(c);
            ItemStack s = icono(it.icono(), (on ? "✔ " : "✘ ") + it.nombre(), on ? ChatFormatting.GREEN : ChatFormatting.RED,
                    it.descripcion(), on ? "Activado · clic para desactivar" : "Desactivado · clic para activar");
            if (on) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            s.remove(DataComponents.JUKEBOX_PLAYABLE);
            cont.setItem(HUECOS[i], s);
        }
        for (int i = 0; i < ACCIONES.size(); i++) {
            Accion a = ACCIONES.get(i);
            ItemStack s = icono(a.icono(), "▶ " + a.nombre(), ChatFormatting.GOLD, a.descripcion());
            cont.setItem(45 + i, s);
        }
    }

    static ItemStack icono(Item item, String nombre, ChatFormatting color, String... lore) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(nombre).withStyle(st -> st.withItalic(false).withColor(color)));
        List<Component> lineas = new ArrayList<>();
        for (String l : lore) lineas.add(Component.literal(l).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)));
        s.set(DataComponents.LORE, new ItemLore(lineas));
        return s;
    }

    private static void aviso(ServerPlayer j, String texto) {
        j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(texto).withStyle(ChatFormatting.YELLOW)));
    }

    private static void pulsar(ServerPlayer op, int slot, SimpleContainer cont) {
        fondo = net.pastaland.eventos.evento.GorrosNavidad.puedeVer(op);
        ConfigEvento c = PastaLandEventos.config();
        if (slot == 8) {
            op.closeContainer();
            return;
        }
        if (slot == 6) {
            PanelActividades.abrir(op);
            return;
        }
        if (slot == 5) {
            PanelExtras.abrir(op);
            return;
        }
        if (slot == 2) {
            Arbol.gestionar(op, 0);
            return;
        }
        if (slot == 7) {
            PastaLandEventos.recargarConfig();
            GestorEvento.sincronizar(op.level().getServer(), true);
            aviso(op, "Configuración recargada.");
            c = PastaLandEventos.config();
        }
        if (slot == 4) {
            c.modo = switch (c.modo) {
                case AUTO -> ConfigEvento.Modo.ACTIVADO;
                case ACTIVADO -> ConfigEvento.Modo.DESACTIVADO;
                case DESACTIVADO -> ConfigEvento.Modo.AUTO;
            };
            c.guardar();
            GestorEvento.sincronizar(op.level().getServer(), true);
        }
        for (int i = 0; i < INTERRUPTORES.size(); i++) {
            if (HUECOS[i] != slot) continue;
            Interruptor it = INTERRUPTORES.get(i);
            boolean nuevo = !it.leer().apply(c);
            it.escribir().accept(c, nuevo);
            c.guardar();
            PastaLandEventos.LOGGER.info("{} ha {} «{}» desde el panel", op.getGameProfile().name(), nuevo ? "activado" : "desactivado", it.nombre());
        }
        if (slot >= 45 && slot - 45 < ACCIONES.size()) {
            Accion a = ACCIONES.get(slot - 45);
            PastaLandEventos.LOGGER.info("{} ha usado «{}» desde el panel", op.getGameProfile().name(), a.nombre());
            op.closeContainer();
            a.hacer().accept(op);
            return;
        }
        Premios.sonar(op, SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, 1.2F);
        rellenar(cont);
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
            if (slot >= 0 && slot < 54 && tipo == ClickType.PICKUP) pulsar(op, slot, cont);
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

package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.datos.DatosEvento.Entrada;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Concurso con votación (mejor muñeco de nieve, casa mejor decorada… o las obras del duelo de construcción).
 * <ol>
 *   <li>OP: {@code /pastaland concurso empezar <tema>} → los jugadores se inscriben junto a su obra.</li>
 *   <li>OP: {@code /pastaland concurso votacion} → con {@code /navidad concurso} se abre una ventana para
 *       visitar cada obra (clic izquierdo) y votar (clic derecho). Un voto por persona, se puede cambiar.</li>
 *   <li>OP: {@code /pastaland concurso terminar} → podio, premios y trofeo.</li>
 * </ol>
 */
public final class Concurso {

    /** Dónde estaba cada jugador antes de visitar una obra, para volver. */
    private static final Map<UUID, Vec3> VUELTA = new HashMap<>();
    private static final Map<UUID, ResourceKey<net.minecraft.world.level.Level>> VUELTA_MUNDO = new HashMap<>();
    /** Cuándo visitó la última obra (ms): "volver" solo vale un rato, no es un teletransporte a casa para siempre. */
    private static final Map<UUID, Long> VUELTA_CUANDO = new HashMap<>();
    private static final Map<UUID, Long> ULTIMO_DANO = new HashMap<>();
    private static final long VOLVER_MS = 15 * 60_000L, COMBATE_MS = 10_000L;

    public static void alRecibirDano(ServerPlayer j) {
        ULTIMO_DANO.put(j.getUUID(), System.currentTimeMillis());
    }

    private static boolean enCombate(ServerPlayer j) {
        Long t = ULTIMO_DANO.get(j.getUUID());
        return t != null && System.currentTimeMillis() - t < COMBATE_MS;
    }

    private Concurso() {
    }

    public static String fase() {
        return DatosEvento.get().concursoFase;
    }

    private static void anunciar(MinecraftServer server, Component c) {
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(c), false);
    }

    private static Component boton(String texto, String comando) {
        return Component.literal(texto).withStyle(s -> s.withColor(ChatFormatting.AQUA).withUnderlined(true)
                .withClickEvent(new ClickEvent.RunCommand(comando)));
    }

    // ---- OP --------------------------------------------------------------------------------

    public static String empezar(MinecraftServer server, String tema) {
        DatosEvento d = DatosEvento.get();
        if (!d.concursoFase.equals("NADA")) return "Ya hay un concurso en marcha (" + d.concursoTema + "). Termínalo primero.";
        d.concursoTema = tema;
        d.concursoFase = "INSCRIPCION";
        d.concursoEntradas.clear();
        d.concursoVotos.clear();
        DatosEvento.marcar();
        anunciar(server, Component.literal("🏆 ¡Concurso: " + tema + "! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Ponte junto a tu obra y ").withStyle(ChatFormatting.WHITE))
                .append(boton("[inscríbete]", "/navidad concurso inscribirme")));
        return null;
    }

    /** Abre la votación. Lo usa también el duelo de construcción, con sus parcelas como entradas. */
    public static String abrirVotacion(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        if (d.concursoFase.equals("NADA")) return "No hay ningún concurso. Empieza uno con /pastaland concurso empezar <tema>.";
        if (d.concursoEntradas.size() < 2) return "Hacen falta al menos 2 inscritos para votar.";
        d.concursoFase = "VOTACION";
        DatosEvento.marcar();
        anunciar(server, Component.literal("🗳 ¡Abre la votación de «" + d.concursoTema + "»! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal(d.concursoEntradas.size() + " obras. ").withStyle(ChatFormatting.WHITE))
                .append(boton("[visitar y votar]", "/navidad concurso")));
        return null;
    }

    public static String terminar(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        if (!d.concursoFase.equals("VOTACION")) return "El concurso tiene que estar en votación para terminarlo.";
        Map<String, Integer> votos = new HashMap<>();
        for (String v : d.concursoVotos.values()) votos.merge(v, 1, Integer::sum);
        List<Entrada> orden = new ArrayList<>(d.concursoEntradas);
        orden.sort((a, b) -> votos.getOrDefault(b.uuid(), 0) - votos.getOrDefault(a.uuid(), 0));
        String[] medallas = {"🥇", "🥈", "🥉"};
        MutableComponent podio = Component.literal("🏆 Resultados de «" + d.concursoTema + "»").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        for (int i = 0; i < Math.min(3, orden.size()); i++) {
            Entrada e = orden.get(i);
            int n = votos.getOrDefault(e.uuid(), 0);
            podio.append(Component.literal("\n " + medallas[i] + " " + e.nombre() + " — " + n + " voto" + (n == 1 ? "" : "s"))
                    .withStyle(ChatFormatting.WHITE));
            int sacos = i == 0 ? 2 : 1;
            for (int k = 0; k < sacos; k++) {
                d.pendientes.computeIfAbsent(e.uuid(), x -> new ArrayList<>()).add(Estadisticas.aJson(server,
                        Premios.saco("Premio del concurso «" + d.concursoTema + "»", Premios.contenidoRegalo(net.minecraft.util.RandomSource.create()))));
            }
            if (i == 0) {
                d.pendientes.get(e.uuid()).add(Estadisticas.aJson(server,
                        Resumen.trofeo(e.uuid(), e.nombre(), "Ganador: " + d.concursoTema, PastaLandEventos.config().ahora().getYear())));
                DatosEvento.sumar(d.victoriasConcurso, e.uuid(), 1);
                d.estadisticas.computeIfAbsent(e.uuid(), x -> new HashMap<>()).merge(Estadisticas.CONCURSOS, 1, Integer::sum);
            }
        }
        anunciar(server, podio);
        if (!orden.isEmpty()) {
            for (ServerPlayer j : server.getPlayerList().getPlayers()) {
                GestorEvento.titulo(j, Component.literal("🏆 " + orden.getFirst().nombre()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.literal("gana «" + d.concursoTema + "»").withStyle(ChatFormatting.YELLOW));
            }
        }
        d.concursoFase = "NADA";
        d.concursoEntradas.clear();
        d.concursoVotos.clear();
        DatosEvento.marcar();
        for (ServerPlayer j : server.getPlayerList().getPlayers()) Arbol.entregarPendientes(j);
        return null;
    }

    public static void cancelar() {
        DatosEvento d = DatosEvento.get();
        d.concursoFase = "NADA";
        d.concursoEntradas.clear();
        d.concursoVotos.clear();
        DatosEvento.marcar();
    }

    // ---- Jugadores ----------------------------------------------------------------------

    public static Component inscribirme(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        if (!d.concursoFase.equals("INSCRIPCION")) {
            return GestorEvento.prefijo().append(Component.literal(d.concursoFase.equals("VOTACION")
                    ? "La inscripción ya cerró: ahora se vota con /navidad concurso." : "No hay ningún concurso abierto.").withStyle(ChatFormatting.YELLOW));
        }
        if (j.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return GestorEvento.prefijo().append(Component.literal("Las obras del concurso tienen que estar en el mundo normal.").withStyle(ChatFormatting.YELLOW));
        }
        String id = j.getUUID().toString();
        d.concursoEntradas.removeIf(e -> e.uuid().equals(id));
        var p = j.blockPosition();
        d.concursoEntradas.add(new Entrada(id, j.getGameProfile().name(),
                new DatosEvento.Posicion(j.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ())));
        DatosEvento.marcar();
        return GestorEvento.prefijo().append(Component.literal("🏆 Inscrito en «" + d.concursoTema + "». Los demás aparecerán justo aquí al visitar tu obra"
                + " (si te mueves, vuelve a inscribirte para cambiar el sitio).").withStyle(ChatFormatting.GREEN));
    }

    /** /navidad concurso: ventana para visitar y votar. */
    public static void abrir(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        if (!d.concursoFase.equals("VOTACION")) {
            j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(d.concursoFase.equals("INSCRIPCION")
                    ? "🏆 Concurso «" + d.concursoTema + "»: inscripción abierta. Ponte junto a tu obra y usa /navidad concurso inscribirme."
                    : "🏆 Ahora mismo no hay ningún concurso.").withStyle(ChatFormatting.YELLOW)));
            return;
        }
        SimpleContainer cont = new SimpleContainer(54);
        String mio = d.concursoVotos.get(j.getUUID().toString());
        List<Entrada> entradas = d.concursoEntradas;
        for (int i = 0; i < Math.min(45, entradas.size()); i++) {
            Entrada e = entradas.get(i);
            boolean propia = e.uuid().equals(j.getUUID().toString());
            boolean votada = e.uuid().equals(mio);
            ItemStack cabeza = new ItemStack(Items.PLAYER_HEAD);
            cabeza.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(e.nombre()));
            cabeza.set(DataComponents.CUSTOM_NAME, Component.literal((votada ? "★ " : "") + "Obra de " + e.nombre())
                    .withStyle(st -> st.withItalic(false).withColor(votada ? ChatFormatting.GOLD : ChatFormatting.WHITE)));
            List<Component> lore = new ArrayList<>();
            lore.add(gris("Clic izquierdo: ir a verla"));
            lore.add(propia ? gris("Es tu obra: no puedes votarte") : gris(votada ? "Tu voto está aquí" : "Clic derecho: votar esta obra"));
            cabeza.set(DataComponents.LORE, new ItemLore(lore));
            if (votada) cabeza.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            cont.setItem(i, cabeza);
        }
        ItemStack relleno = Calendario.icono(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
        for (int i = 45; i < 54; i++) cont.setItem(i, relleno.copy());
        cont.setItem(49, Calendario.icono(Items.GOLDEN_HELMET, "Concurso: " + d.concursoTema, ChatFormatting.GOLD,
                entradas.size() + " obras · " + d.concursoVotos.size() + " votos", "Un voto por persona, lo puedes cambiar"));
        if (VUELTA.containsKey(j.getUUID())) {
            cont.setItem(53, Calendario.icono(Items.ENDER_PEARL, "Volver a donde estaba", ChatFormatting.AQUA));
        }
        j.openMenu(new SimpleMenuProvider((id, inv, p) -> new Ventana(id, inv, cont, j), Component.literal("🗳 Concurso · " + d.concursoTema)));
    }

    private static Component gris(String t) {
        return Component.literal(t).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY));
    }

    private static void visitar(ServerPlayer j, Entrada e) {
        ServerLevel destino = null;
        for (ServerLevel l : j.level().getServer().getAllLevels()) {
            if (l.dimension().identifier().toString().equals(e.pos().dimension())) destino = l;
        }
        if (destino == null || !DatosEvento.get().concursoFase.equals("VOTACION")) return;
        if (enCombate(j)) {
            j.closeContainer();
            j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("Estás en combate: espera unos segundos para visitar obras.").withStyle(ChatFormatting.YELLOW)));
            return;
        }
        VUELTA_CUANDO.put(j.getUUID(), System.currentTimeMillis());
        if (!VUELTA.containsKey(j.getUUID())) {
            VUELTA.put(j.getUUID(), j.position());
            VUELTA_MUNDO.put(j.getUUID(), j.level().dimension());
        }
        j.closeContainer();
        j.teleportTo(destino, e.pos().x() + 0.5, e.pos().y(), e.pos().z() + 0.5, java.util.Set.of(), j.getYRot(), j.getXRot(), false);
        j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("🏆 Obra de " + e.nombre() + ". ").withStyle(ChatFormatting.GOLD))
                .append(boton("[volver a la lista]", "/navidad concurso")).append(Component.literal(" ")).append(boton("[volver a donde estaba]", "/navidad concurso volver")));
    }

    public static Component volver(ServerPlayer j) {
        if (enCombate(j)) return GestorEvento.prefijo().append(Component.literal("Estás en combate: espera unos segundos.").withStyle(ChatFormatting.YELLOW));
        Long cuando = VUELTA_CUANDO.remove(j.getUUID());
        Vec3 v = VUELTA.remove(j.getUUID());
        var mundo = VUELTA_MUNDO.remove(j.getUUID());
        if (v != null && (cuando == null || System.currentTimeMillis() - cuando > VOLVER_MS)) v = null;
        if (v == null) return GestorEvento.prefijo().append(Component.literal("No tienes adónde volver.").withStyle(ChatFormatting.GRAY));
        ServerLevel l = j.level().getServer().getLevel(mundo);
        if (l == null) l = (ServerLevel) j.level();
        j.teleportTo(l, v.x, v.y, v.z, java.util.Set.of(), j.getYRot(), j.getXRot(), false);
        return GestorEvento.prefijo().append(Component.literal("Has vuelto a donde estabas.").withStyle(ChatFormatting.GREEN));
    }

    private static void votar(ServerPlayer j, Entrada e) {
        DatosEvento d = DatosEvento.get();
        if (e.uuid().equals(j.getUUID().toString())) {
            Premios.sonar(j, SoundEvents.VILLAGER_NO, 0.8F, 1F);
            return;
        }
        d.concursoVotos.put(j.getUUID().toString(), e.uuid());
        DatosEvento.marcar();
        Premios.sonar(j, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F, 1.6F);
        j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("🗳 Votaste la obra de " + e.nombre() + ". Puedes cambiar tu voto cuando quieras.")
                .withStyle(ChatFormatting.GREEN)));
    }

    /** Añade una entrada directamente (la usa el duelo de construcción con sus parcelas). */
    public static void abrirConEntradas(MinecraftServer server, String tema, List<Entrada> entradas) {
        DatosEvento d = DatosEvento.get();
        d.concursoTema = tema;
        d.concursoFase = "INSCRIPCION";
        d.concursoEntradas.clear();
        d.concursoEntradas.addAll(entradas);
        d.concursoVotos.clear();
        abrirVotacion(server);
    }

    private static final class Ventana extends ChestMenu {
        private final ServerPlayer j;

        Ventana(int id, Inventory inv, SimpleContainer cont, ServerPlayer j) {
            super(MenuType.GENERIC_9x6, id, inv, cont, 6);
            this.j = j;
        }

        @Override
        public void clicked(int slot, int boton, ClickType tipo, Player player) {
            List<Entrada> entradas = DatosEvento.get().concursoEntradas;
            if (tipo == ClickType.PICKUP && slot >= 0 && slot < Math.min(45, entradas.size())
                    && DatosEvento.get().concursoFase.equals("VOTACION")) {
                Entrada e = entradas.get(slot);
                if (boton == 0) {
                    visitar(j, e);
                    return;
                }
                votar(j, e);
                abrir(j);
                return;
            }
            if (tipo == ClickType.PICKUP && slot == 53 && VUELTA.containsKey(j.getUUID())) {
                j.closeContainer();
                j.sendSystemMessage(volver(j));
                return;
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

    @SuppressWarnings("unused")
    private static ResourceKey<net.minecraft.world.level.Level> clave(String id) {
        return ResourceKey.create(Registries.DIMENSION, Identifier.parse(id));
    }
}

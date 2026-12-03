package net.pastaland.eventos.funciones;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * Resumen final del evento ("Premios PastaLand").
 * <ul>
 *   <li><b>Ceremonia</b>: se anuncian uno a uno los títulos del año (con título en pantalla y fuegos
 *       artificiales), y al final lo que se logró entre todos.</li>
 *   <li><b>Trofeos</b>: cada ganador recibe su cabeza como trofeo, con el título y el año grabados.</li>
 *   <li><b>Libro personal</b> "Tu Navidad en PastaLand": tus números y tu puesto en cada categoría, tus títulos,
 *       lo que se logró entre todos y una carta de Papá Noel escrita según cómo te portaste.</li>
 *   <li><b>Salón de la fama</b>: un cartel junto al árbol con los campeones del año, hasta el próximo evento.</li>
 * </ul>
 * Se hace solo cuando el evento termina en modo AUTO, o cuando un OP lo lanza.
 */
public final class Resumen {

    /** Una categoría del resumen. */
    private record Categoria(String titulo, String unidad, ToIntFunction<String> valor) {
    }

    private static final List<Categoria> CATEGORIAS = List.of(
            new Categoria("🎁 Cazador de regalos", "regalos encontrados", id -> Estadisticas.get(id, Estadisticas.REGALOS)),
            new Categoria("😈 Azote del Krampus", "Krampus derrotados", id -> Estadisticas.get(id, Estadisticas.KRAMPUS)),
            new Categoria("❄ Francotirador de nieve", "bolas acertadas", id -> Estadisticas.get(id, Estadisticas.IMPACTOS)),
            new Categoria("🎄 Corazón más generoso", "donaciones al árbol", id -> Estadisticas.get(id, Estadisticas.DONACIONES)),
            new Categoria("🦌 Jinete más rápido", "carreras ganadas", id -> Estadisticas.get(id, Estadisticas.CARRERAS)),
            new Categoria("📜 Ayudante incansable", "misiones cumplidas", id -> Estadisticas.get(id, Estadisticas.MISIONES)),
            new Categoria("🧝 Amigo de los duendes", "encargos hechos", id -> Estadisticas.get(id, Estadisticas.ENCARGOS)),
            new Categoria("🏆 Artista de PastaLand", "concursos ganados", id -> Estadisticas.get(id, Estadisticas.CONCURSOS)),
            new Categoria("🍪 Cliente favorito de Papá Noel", "tratos con Papá Noel", id -> Estadisticas.get(id, Estadisticas.TRATOS)),
            new Categoria("📅 Constancia de Adviento", "días del calendario", Resumen::diasCalendario),
            new Categoria("😇 El más bueno del año", "puntos de buenas acciones", id -> DatosEvento.get().buenas.getOrDefault(id, 0)),
            new Categoria("🧭 Gran cazatesoros", "tesoros encontrados", id -> Estadisticas.get(id, Estadisticas.TESOROS)),
            new Categoria("🦌 Rastreador de renos", "renos encontrados", id -> Estadisticas.get(id, Estadisticas.RENOS)),
            new Categoria("⚔ Héroe de Nochevieja", "de daño al Krampus Gigante", id -> Estadisticas.get(id, Estadisticas.KRAMPUS_GIGANTE)),
            new Categoria("🎪 Cliente del mercadillo", "compras en el mercadillo", id -> Estadisticas.get(id, Estadisticas.MERCADILLO))
    );

    private record Ganador(Categoria cat, String uuid, String nombre, int valor) {
    }

    private static List<Ganador> ceremonia = null;
    private static int paso = 0;
    private static int espera = 0;
    private static int ano = 0;
    private static Display.TextDisplay salon;

    private Resumen() {
    }

    private static int diasCalendario(String id) {
        return DatosEvento.get().calendario.getOrDefault(id, Set.of()).size();
    }

    /** Año del evento (si termina en enero, cuenta como el año anterior). */
    public static int anoEvento() {
        var hoy = PastaLandEventos.config().ahora();
        return hoy.getMonthValue() <= 6 ? hoy.getYear() - 1 : hoy.getYear();
    }

    private static Set<String> jugadores() {
        DatosEvento d = DatosEvento.get();
        Set<String> todos = new HashSet<>(d.participantes);
        todos.addAll(d.estadisticas.keySet());
        todos.removeIf(id -> !d.nombres.containsKey(id));
        return todos;
    }

    private static String nombre(String id) {
        return DatosEvento.get().nombres.getOrDefault(id, "?");
    }

    private static List<Ganador> calcularGanadores() {
        List<Ganador> g = new ArrayList<>();
        for (Categoria c : CATEGORIAS) {
            String mejor = null;
            int max = 0;
            for (String id : jugadores()) {
                int v = c.valor().applyAsInt(id);
                if (v > max) {
                    max = v;
                    mejor = id;
                }
            }
            if (mejor != null) g.add(new Ganador(c, mejor, nombre(mejor), max));
        }
        return g;
    }

    /** Puesto del jugador en una categoría (1 = el mejor) y cuántos participaron en ella. */
    private static int[] puesto(Categoria c, String id) {
        int mio = c.valor().applyAsInt(id);
        int mejores = 0, conAlgo = 0;
        for (String otro : jugadores()) {
            int v = c.valor().applyAsInt(otro);
            if (v > 0) conAlgo++;
            if (v > mio) mejores++;
        }
        return new int[]{mejores + 1, conAlgo};
    }

    // ---- Ceremonia -----------------------------------------------------------------------

    public static boolean enCurso() {
        return ceremonia != null;
    }

    /** Empieza la ceremonia de premios. Devuelve un error o null. */
    public static String empezar(MinecraftServer server) {
        if (ceremonia != null) return "La ceremonia de premios ya está en marcha.";
        ceremonia = calcularGanadores();
        if (ceremonia.isEmpty()) {
            ceremonia = null;
            return "Todavía no hay estadísticas: nadie ha jugado el evento.";
        }
        ano = anoEvento();
        paso = -1;
        espera = 20 * 5;
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🏆 ¡Empiezan los Premios PastaLand " + ano + "!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)), false);
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(j, Component.literal("🏆 Premios PastaLand " + ano).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Los campeones de la Navidad").withStyle(ChatFormatting.YELLOW));
            Premios.sonar(j, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8F, 1F);
        }
        return null;
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (tick % 20 == 0) salon(server);
        if (ceremonia == null) return;
        if (--espera > 0) return;
        paso++;
        if (paso < ceremonia.size()) {
            Ganador g = ceremonia.get(paso);
            String cifra = g.valor() + " " + g.cat().unidad();
            server.getPlayerList().broadcastSystemMessage(Component.literal(" " + g.cat().titulo() + ": ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(g.nombre()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Component.literal(" (" + cifra + ")").withStyle(ChatFormatting.GRAY)), false);
            for (ServerPlayer j : server.getPlayerList().getPlayers()) {
                GestorEvento.titulo(j, Component.literal(g.cat().titulo()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.literal(g.nombre() + " · " + cifra).withStyle(ChatFormatting.WHITE));
                Premios.sonar(j, SoundEvents.NOTE_BLOCK_PLING.value(), 1F, 1.2F + paso * 0.05F);
            }
            ServerPlayer ganador = server.getPlayerList().getPlayer(UUID.fromString(g.uuid()));
            if (ganador != null) fuegos(ganador, 4);
            espera = 20 * 4;
            return;
        }
        terminar(server);
    }

    private static void terminar(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        List<Ganador> ganadores = ceremonia;
        ceremonia = null;
        // Entre todos.
        int[] totales = totales();
        MutableComponent juntos = Component.literal("✨ Entre todos logramos: ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                .append(Component.literal(totales[0] + " regalos encontrados, " + totales[1] + " Krampus derrotados, " + totales[2]
                        + " donaciones al árbol, " + totales[3] + " misiones cumplidas y " + totales[4] + " encargos de duendes. ¡Gracias por esta Navidad!")
                        .withStyle(ChatFormatting.WHITE));
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(juntos), false);
        // Trofeos, libros y salón de la fama.
        d.salonFama.clear();
        d.salonFama.add("🏆 Salón de la fama · Navidad " + ano);
        for (Ganador g : ganadores) {
            d.pendientes.computeIfAbsent(g.uuid(), k -> new ArrayList<>()).add(Estadisticas.aJson(server, trofeo(g.uuid(), g.nombre(), g.cat().titulo(), ano)));
            d.salonFama.add(g.cat().titulo() + ": " + g.nombre());
        }
        for (String id : jugadores()) {
            d.pendientes.computeIfAbsent(id, k -> new ArrayList<>()).add(Estadisticas.aJson(server, libro(id, ganadores)));
        }
        d.ultimoResumen = ano;
        DatosEvento.marcar();
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            Arbol.entregarPendientes(j);
            GestorEvento.titulo(j, Component.literal("✨ ¡Gracias por jugar!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("Revisa tu libro «Tu Navidad en PastaLand»").withStyle(ChatFormatting.WHITE));
            fuegos(j, 3);
        }
    }

    private static int[] totales() {
        int[] t = new int[7];
        for (String id : jugadores()) {
            t[5] += Estadisticas.get(id, Estadisticas.TESOROS);
            t[6] += Estadisticas.get(id, Estadisticas.RENOS);
            t[0] += Estadisticas.get(id, Estadisticas.REGALOS);
            t[1] += Estadisticas.get(id, Estadisticas.KRAMPUS);
            t[2] += Estadisticas.get(id, Estadisticas.DONACIONES);
            t[3] += Estadisticas.get(id, Estadisticas.MISIONES);
            t[4] += Estadisticas.get(id, Estadisticas.ENCARGOS);
        }
        return t;
    }

    /** Lo hace solo al terminar el evento en modo AUTO (una vez por año). */
    public static void alTerminarEvento(MinecraftServer server) {
        if (PastaLandEventos.config().resumenAutomatico && DatosEvento.get().ultimoResumen != anoEvento()) empezar(server);
    }

    // ---- Objetos -------------------------------------------------------------------------

    /** Trofeo: la cabeza del ganador con el título grabado. */
    public static ItemStack trofeo(String uuid, String nombre, String titulo, int ano) {
        ItemStack t = new ItemStack(Items.PLAYER_HEAD);
        t.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(nombre));
        t.set(DataComponents.CUSTOM_NAME, Component.literal("Trofeo · " + titulo).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true)));
        t.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Ganado por " + nombre).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.WHITE)),
                Component.literal("Navidad en PastaLand " + ano).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.RED)))));
        t.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        t.set(DataComponents.MAX_STACK_SIZE, 1);
        return t;
    }

    /** Libro personal con el resumen del jugador. */
    public static ItemStack libro(String id, List<Ganador> ganadores) {
        String nombre = nombre(id);
        int a = ano != 0 ? ano : anoEvento();
        List<Filterable<Component>> paginas = new ArrayList<>();
        BuenosMalos.Estado estado = BuenosMalos.estado(UUID.fromString(id));

        paginas.add(Filterable.passThrough(Component.literal("\n   ").append(Component.literal("Tu Navidad\n  en PastaLand").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                .append(Component.literal("\n\n        " + a).withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD))
                .append(Component.literal("\n\n\nPara: " + nombre + "\nDe: Papá Noel\n\n").withStyle(ChatFormatting.BLACK))
                .append(Component.literal(switch (estado) {
                    case BUENO -> "Lista de Papá Noel: 😇 buenos";
                    case MALO -> "Lista de Papá Noel: 😈 malos";
                    case NORMAL -> "Lista de Papá Noel: ninguna";
                }).withStyle(ChatFormatting.DARK_GRAY))));

        MutableComponent numeros = Component.literal("Tus números\n\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        Categoria mejorCat = null;
        int mejorPuesto = Integer.MAX_VALUE;
        for (Categoria c : CATEGORIAS) {
            int v = c.valor().applyAsInt(id);
            if (v <= 0) continue;
            int[] p = puesto(c, id);
            if (p[0] < mejorPuesto) {
                mejorPuesto = p[0];
                mejorCat = c;
            }
            numeros.append(Component.literal(v + " " + c.unidad()).withStyle(ChatFormatting.BLACK))
                    .append(Component.literal(" #" + p[0] + "\n").withStyle(p[0] == 1 ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
        }
        if (mejorCat == null) numeros.append(Component.literal("Este año casi no te vimos…\n¡El próximo te esperamos!").withStyle(ChatFormatting.BLACK));
        paginas.add(Filterable.passThrough(numeros));

        MutableComponent titulos = Component.literal("Tus títulos\n\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        boolean alguno = false;
        for (Ganador g : ganadores) {
            if (g.uuid().equals(id)) {
                titulos.append(Component.literal(g.cat().titulo() + "\n").withStyle(ChatFormatting.GOLD));
                alguno = true;
            }
        }
        if (!alguno) {
            titulos.append(Component.literal("Esta vez no ganaste ninguno, pero estuviste cerca en:\n\n").withStyle(ChatFormatting.BLACK));
            if (mejorCat != null) {
                titulos.append(Component.literal(mejorCat.titulo() + " (#" + mejorPuesto + ")").withStyle(ChatFormatting.DARK_GREEN));
            } else {
                titulos.append(Component.literal("…¡el año que viene!").withStyle(ChatFormatting.DARK_GREEN));
            }
        }
        paginas.add(Filterable.passThrough(titulos));

        int[] t = totales();
        paginas.add(Filterable.passThrough(Component.literal("Entre todos\n\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Component.literal(t[0] + " regalos encontrados\n" + t[1] + " Krampus derrotados\n" + t[2] + " donaciones al árbol\n"
                        + t[3] + " misiones cumplidas\n" + t[4] + " encargos de duendes\n" + t[5] + " tesoros encontrados\n"
                        + t[6] + " renos rescatados\n"
                        + (DatosEvento.get().krampusGiganteDano.isEmpty() ? "" : "¡Y derrotamos al Krampus Gigante!\n")
                        + "\n" + jugadores().size() + " jugadores celebraron"
                        + " la Navidad en PastaLand.").withStyle(ChatFormatting.BLACK))));

        String carta = switch (estado) {
            case BUENO -> "¡Qué año! Te has portado de maravilla y los duendes no paraban de hablar de ti.";
            case MALO -> "Este año el Krampus tenía tu nombre apuntado… Pero todos merecen otra oportunidad.";
            case NORMAL -> "Has sido una parte muy importante de esta Navidad en PastaLand.";
        };
        if (mejorCat != null) carta += " Me encantó verte brillar como " + mejorCat.titulo().substring(mejorCat.titulo().indexOf(' ') + 1) + ".";
        paginas.add(Filterable.passThrough(Component.literal("Querido/a " + nombre + ":\n\n").withStyle(ChatFormatting.DARK_RED)
                .append(Component.literal(carta + "\n\n¡Feliz año nuevo y hasta la próxima Navidad!\n\n").withStyle(ChatFormatting.BLACK))
                .append(Component.literal("Papá Noel 🎅").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC))));

        ItemStack libro = new ItemStack(Items.WRITTEN_BOOK);
        libro.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Tu Navidad " + a), "Papá Noel", 0, paginas, true));
        libro.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return libro;
    }

    private static final java.util.Map<UUID, String> DIARIO_PEDIDO = new java.util.HashMap<>();

    /** Diario del evento para cualquier jugador: su libro con los datos de hoy (uno al día). */
    public static String diario(ServerPlayer j) {
        String hoy = Misiones.hoy();
        if (hoy.equals(DIARIO_PEDIDO.get(j.getUUID()))) return "Ya te di el diario de hoy. ¡Mañana tendrá más cosas!";
        DIARIO_PEDIDO.put(j.getUUID(), hoy);
        Premios.dar(j, libro(j.getUUID().toString(), calcularGanadores()));
        return null;
    }

    /** Vista previa para el OP: su libro con los datos de ahora mismo (sin ceremonia). */
    public static void vistaPrevia(ServerPlayer op) {
        Premios.dar(op, libro(op.getUUID().toString(), calcularGanadores()));
    }

    // ---- Salón de la fama -----------------------------------------------------------------

    private static void salon(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        DatosEvento.Posicion a = d.arbol;
        ServerLevel level = null;
        if (a != null && PastaLandEventos.config().salonFama && !d.salonFama.isEmpty()) {
            for (ServerLevel l : server.getAllLevels()) if (l.dimension().identifier().toString().equals(a.dimension())) level = l;
        }
        Vec3 pos = level == null ? null : new Vec3(a.x() + 0.5, a.y() + 1.6, a.z() - 4.5);
        boolean ver = pos != null && level.players().stream().anyMatch(j -> j.position().distanceToSqr(pos) < 48 * 48);
        if (!ver) {
            if (salon != null) Piezas.quitar(salon);
            salon = null;
            return;
        }
        MutableComponent texto = Component.literal(d.salonFama.getFirst()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        for (int i = 1; i < d.salonFama.size(); i++) texto.append(Component.literal("\n" + d.salonFama.get(i)).withStyle(ChatFormatting.WHITE));
        if (salon == null || salon.isRemoved()) {
            salon = Piezas.texto(level, pos, texto);
            salon.setBackgroundColor(0x90000000);
            Piezas.anadir(level, salon);
        } else {
            salon.setText(texto);
        }
    }

    public static void borrarSalon() {
        DatosEvento.get().salonFama.clear();
        DatosEvento.marcar();
    }

    // ---- Fuegos ---------------------------------------------------------------------------

    private static void fuegos(ServerPlayer j, int n) {
        if (!(j.level() instanceof ServerLevel level) || !level.canSeeSky(j.blockPosition().above())) return;
        RandomSource r = level.getRandom();
        int[] colores = {0xFFD34A, 0xFF1744, 0x00E676, 0x2979FF, 0xFFFFFF};
        for (int i = 0; i < n; i++) {
            ItemStack cohete = new ItemStack(Items.FIREWORK_ROCKET);
            cohete.set(DataComponents.FIREWORKS, new Fireworks(1 + r.nextInt(2), List.of(new FireworkExplosion(FireworkExplosion.Shape.STAR,
                    IntList.of(colores[r.nextInt(colores.length)], 0xFFD34A), IntList.of(0xFFFFFF), true, true))));
            double x = j.getX() + r.nextInt(13) - 6, z = j.getZ() + r.nextInt(13) - 6;
            double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            level.addFreshEntity(new FireworkRocketEntity(level, x, y, z, cohete));
        }
    }
}

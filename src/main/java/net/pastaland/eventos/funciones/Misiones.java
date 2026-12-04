package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Misiones diarias: cada día del evento hay 3 misiones (las mismas para todos). Cada una da puntos de
 * buenas acciones y un regalo; completar las 3 da un regalo extra. Se ven con /navidad misiones.
 */
public final class Misiones {

    public record Mision(String id, String clave, int meta, String texto) {
    }

    private static final List<Mision> TODAS = List.of(
            new Mision("regalos", Estadisticas.REGALOS, 2, "Encuentra 2 regalos escondidos"),
            new Mision("krampus", Estadisticas.KRAMPUS, 3, "Derrota 3 Krampus"),
            new Mision("bolas", Estadisticas.IMPACTOS, 8, "Acierta 8 bolas de nieve a otros jugadores"),
            new Mision("donar", Estadisticas.DONACIONES, 2, "Dona 2 objetos al árbol comunitario"),
            new Mision("criar", Estadisticas.CRIAS, 3, "Cría 3 animales"),
            new Mision("comercio", Estadisticas.COMERCIO, 5, "Comercia 5 veces con aldeanos"),
            new Mision("muneco", Estadisticas.MUNECOS, 1, "Construye un muñeco de nieve"),
            new Mision("encargo", Estadisticas.ENCARGOS, 1, "Haz el encargo de un duende"),
            new Mision("papanoel", Estadisticas.TRATOS, 1, "Haz un trato con Papá Noel")
    );

    private Misiones() {
    }

    private static boolean activas() {
        return GestorEvento.activo() && PastaLandEventos.config().misionesDiarias;
    }

    public static String hoy() {
        return PastaLandEventos.config().ahora().toLocalDate().toString();
    }

    /** ¿Se puede hacer esta misión con la configuración actual? */
    private static boolean posible(Mision m) {
        ConfigEvento c = PastaLandEventos.config();
        return switch (m.id()) {
            case "regalos" -> c.regalosEscondidos;
            case "krampus" -> c.gorrosActivos || c.nocheKrampus;
            case "bolas" -> c.guerraBolas;
            case "donar" -> c.arbolComunitario && DatosEvento.get().arbol != null;
            case "muneco" -> c.munecoSuerte;
            case "encargo" -> c.duendes;
            case "papanoel" -> c.papaNoelActivo;
            default -> true;
        };
    }

    /** Las 3 misiones de hoy (iguales para todos; cambian cada día). */
    public static List<Mision> deHoy() {
        // Se eligen una vez al día y se guardan: si a mitad del día el OP pone el árbol o cambia una opción, las
        // misiones (y el progreso, que va por posición) no cambian.
        DatosEvento d = DatosEvento.get();
        String fecha = hoy();
        if (!fecha.equals(d.misionesDia) || d.misionesIds == null || d.misionesIds.isEmpty()) {
            List<Mision> posibles = new ArrayList<>(TODAS.stream().filter(Misiones::posible).toList());
            java.util.Collections.shuffle(posibles, new Random(fecha.hashCode() * 31L + 7));
            d.misionesDia = fecha;
            d.misionesIds = new ArrayList<>(posibles.subList(0, Math.min(3, posibles.size())).stream().map(TODAS::indexOf).toList());
            DatosEvento.marcar();
        }
        List<Mision> l = new ArrayList<>();
        for (int i : d.misionesIds) if (i >= 0 && i < TODAS.size()) l.add(TODAS.get(i));
        return l;
    }

    private static int progreso(String uuid, String clave) {
        Map<String, Integer> m = DatosEvento.get().misiones.get(uuid);
        return m == null ? 0 : m.getOrDefault(clave, 0);
    }

    /** Llamado por {@link Estadisticas#sumar}: avanza las misiones de hoy que usan esa estadística. */
    static void alProgresar(ServerPlayer j, String clave, int n) {
        if (!activas()) return;
        String id = j.getUUID().toString();
        String fecha = hoy();
        DatosEvento d = DatosEvento.get();
        List<Mision> hoy = deHoy();
        for (int i = 0; i < hoy.size(); i++) {
            Mision m = hoy.get(i);
            if (!m.clave().equals(clave)) continue;
            String k = fecha + "|" + i;
            java.util.Set<String> cobradas = d.misionesCobradas.computeIfAbsent(id, x -> new HashSet<>());
            if (cobradas.contains(k)) continue;
            int p = Math.min(m.meta(), progreso(id, k) + n);
            d.misiones.computeIfAbsent(id, x -> new HashMap<>()).put(k, p);
            DatosEvento.marcar();
            if (p >= m.meta()) {
                completar(j, m, k, fecha, hoy.size());
            } else {
                j.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(
                        "📜 " + m.texto() + " (" + p + "/" + m.meta() + ")").withStyle(ChatFormatting.YELLOW)));
            }
        }
    }

    private static void completar(ServerPlayer j, Mision m, String k, String fecha, int total) {
        String id = j.getUUID().toString();
        DatosEvento d = DatosEvento.get();
        java.util.Set<String> cobradas = d.misionesCobradas.computeIfAbsent(id, x -> new HashSet<>());
        cobradas.add(k);
        BuenosMalos.ajustar(j.getUUID(), j.getGameProfile().name(), true, 2);
        Premios.dar(j, Premios.saco("Recompensa de misión", Premios.contenidoRegalo(j.getRandom())));
        d.estadisticas.computeIfAbsent(id, x -> new HashMap<>()).merge(Estadisticas.MISIONES, 1, Integer::sum);
        GestorEvento.titulo(j, Component.literal("📜 ¡Misión cumplida!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal(m.texto()).withStyle(ChatFormatting.YELLOW));
        Premios.sonar(j, SoundEvents.PLAYER_LEVELUP, 0.8F, 1.2F);
        long hechas = cobradas.stream().filter(c -> c.startsWith(fecha + "|") && !c.endsWith("todas")).count();
        if (hechas >= total && cobradas.add(fecha + "|todas")) {
            Premios.dar(j, Premios.saco("Premio por completar las misiones del día", Premios.contenidoRegalo(j.getRandom())));
            j.level().getServer().getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                    .append(Component.literal("📜 " + j.getGameProfile().name() + " completó todas las misiones de hoy. ¡Bravo!")
                            .withStyle(ChatFormatting.GOLD)), false);
        }
        DatosEvento.marcar();
    }

    /** Texto con las misiones de hoy y el progreso del jugador. */
    public static Component lista(ServerPlayer j) {
        MutableComponent c = GestorEvento.prefijo().append(Component.literal("📜 Misiones de hoy").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (!activas()) {
            return c.append(Component.literal("\n Las misiones salen mientras el evento está activo.").withStyle(ChatFormatting.GRAY));
        }
        String id = j.getUUID().toString();
        String fecha = hoy();
        java.util.Set<String> cobradas = DatosEvento.get().misionesCobradas.getOrDefault(id, java.util.Set.of());
        List<Mision> hoy = deHoy();
        for (int i = 0; i < hoy.size(); i++) {
            Mision m = hoy.get(i);
            String k = fecha + "|" + i;
            boolean hecha = cobradas.contains(k);
            c.append(Component.literal("\n " + (hecha ? "✔ " : "• ")).withStyle(hecha ? ChatFormatting.GREEN : ChatFormatting.GRAY))
                    .append(Component.literal(m.texto()).withStyle(hecha ? ChatFormatting.GREEN : ChatFormatting.WHITE))
                    .append(Component.literal(hecha ? "" : " (" + progreso(id, k) + "/" + m.meta() + ")").withStyle(ChatFormatting.YELLOW));
        }
        c.append(Component.literal("\n Cada misión: 2 puntos buenos y un regalo. Las 3: regalo extra. Cambian cada día.")
                .withStyle(ChatFormatting.DARK_GRAY));
        return c;
    }

    public static void alConectar(ServerPlayer j) {
        if (activas()) {
            j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("📜 Hay misiones nuevas cada día. Míralas con ")
                    .withStyle(ChatFormatting.WHITE)).append(Component.literal("/navidad misiones").withStyle(ChatFormatting.GOLD)));
        }
    }
}

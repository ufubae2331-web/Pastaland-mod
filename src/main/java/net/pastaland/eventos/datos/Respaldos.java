package net.pastaland.eventos.datos;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.pastaland.eventos.PastaLandEventos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Que no se pierda nada de lo que juntó la gente (árbol, puntos, estadísticas, récords...):
 * <ul>
 *   <li>Al arrancar el servidor y una vez por día se copia {@code pastaland-eventos-datos.json} a
 *   {@code <mundo>/pastaland-respaldos/} con la fecha (quedan las últimas {@value #GUARDAR}).</li>
 *   <li>Si el archivo no se puede leer, se aparta tal cual ({@code .roto-<fecha>}) y el mod NO lo pisa:
 *   lo nuevo se escribe aparte hasta que un OP lo revise (ver {@link DatosEvento#cargar}).</li>
 *   <li>Se escribe {@code <mundo>/pastaland-registro.md}: un resumen legible de todo lo guardado, por
 *   jugador y con nombre, para consultarlo o recuperarlo a mano.</li>
 * </ul>
 */
public final class Respaldos {

    private Respaldos() {
    }

    private static final int GUARDAR = 30;
    private static final DateTimeFormatter SELLO = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static LocalDate ultimoDia;

    private static Path carpeta(Path archivo) {
        return archivo.resolveSibling("pastaland-respaldos");
    }

    /** Copia {@code archivo} a la carpeta de respaldos con la fecha y el motivo. Devuelve la copia (o null). */
    public static Path copiar(Path archivo, String motivo) {
        if (archivo == null || !Files.exists(archivo)) return null;
        try {
            Path dir = carpeta(archivo);
            Files.createDirectories(dir);
            String base = archivo.getFileName().toString().replace(".json", "");
            Path copia = dir.resolve(base + "_" + LocalDateTime.now().format(SELLO) + "_" + motivo + ".json");
            Files.copy(archivo, copia, StandardCopyOption.REPLACE_EXISTING);
            limpiar(dir, base);
            PastaLandEventos.LOGGER.info("[Respaldos] Copia de {} guardada en {}", archivo.getFileName(), copia);
            return copia;
        } catch (IOException e) {
            PastaLandEventos.LOGGER.error("[Respaldos] No se pudo copiar {}", archivo, e);
            return null;
        }
    }

    /** Deja las últimas {@value #GUARDAR} copias de ese archivo (las de "roto" no se borran nunca). */
    private static void limpiar(Path dir, String base) throws IOException {
        List<Path> copias;
        try (Stream<Path> s = Files.list(dir)) {
            copias = new ArrayList<>(s.filter(p -> {
                String n = p.getFileName().toString();
                return n.startsWith(base + "_") && !n.contains("_roto");
            }).sorted(Comparator.comparing(p -> p.getFileName().toString())).toList());
        }
        while (copias.size() > GUARDAR) Files.deleteIfExists(copias.remove(0));
    }

    /** Aparta un archivo que no se pudo leer, sin tocar el original. */
    public static void apartarRoto(Path archivo) {
        copiar(archivo, "roto");
    }

    /** Una vez por día (lo llama el guardado periódico): copia y registro al día. */
    public static void diario(MinecraftServer server, Path archivo) {
        LocalDate hoy = LocalDate.now();
        if (hoy.equals(ultimoDia)) return;
        ultimoDia = hoy;
        copiar(archivo, "diario");
        registro(server);
    }

    // ------------------------------------------------------------------------------------------ registro

    /** Escribe {@code <mundo>/pastaland-registro.md}. Devuelve la ruta (o null si falló). */
    public static Path registro(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        Map<String, String> nombres = d.nombres;
        StringBuilder b = new StringBuilder();
        b.append("# Registro de PastaLand Eventos\n\n");
        b.append("Generado el ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append(".\n");
        b.append("Es un resumen legible de `pastaland-eventos-datos.json`. Las copias completas están en `pastaland-respaldos/`.\n\n");

        b.append("## Árbol comunitario\n\n");
        b.append("- Posición: ").append(d.arbol == null ? "sin poner" : d.arbol.dimension() + " " + d.arbol.x() + ", " + d.arbol.y() + ", " + d.arbol.z()).append('\n');
        b.append("- Nivel: ").append(d.nivelArbol).append('\n');
        b.append("- Donaciones: ").append(d.donaciones.size()).append('\n');
        tabla(b, "Donaciones por jugador", d.donacionesPorJugador, nombres);

        b.append("## Puntos y listas\n\n");
        tabla(b, "Buenas acciones (lista de buenos)", d.buenas, nombres);
        tabla(b, "Malas acciones (lista de malos)", d.malas, nombres);
        tabla(b, "Regalos encontrados", d.regalosEncontrados, nombres);
        tablaConjuntos(b, "Días del calendario abiertos", d.calendario, nombres, false);
        tablaConjuntos(b, "Adorno coleccionable conseguido (por año)", d.coleccion, nombres, true);

        b.append("## Victorias\n\n");
        tabla(b, "Carrera de trineos", d.victoriasCarrera, nombres);
        tabla(b, "Guerra de bolas de nieve", d.victoriasBolas, nombres);
        tabla(b, "Concurso de construcción", d.victoriasConcurso, nombres);
        tabla(b, "Daño al Krampus gigante (" + d.krampusGiganteAno + ")", d.krampusGiganteDano, nombres);
        if (!d.casasGanador.isEmpty()) b.append("Casa mejor iluminada (").append(d.casasAno).append("): ").append(nombre(nombres, d.casasGanador)).append("\n\n");
        if (!d.salonFama.isEmpty()) {
            b.append("### Salón de la fama\n\n");
            for (String s : d.salonFama) b.append("- ").append(s).append('\n');
            b.append('\n');
        }

        b.append("## Estadísticas por jugador\n\n");
        if (d.estadisticas.isEmpty()) b.append("(ninguna todavía)\n\n");
        d.estadisticas.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            b.append("### ").append(nombre(nombres, e.getKey())).append("\n\n");
            e.getValue().entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .forEach(s -> b.append("- ").append(s.getKey()).append(": ").append(s.getValue()).append('\n'));
            b.append('\n');
        });
        if (!d.misiones.isEmpty()) {
            b.append("## Misiones (progreso)\n\n");
            d.misiones.forEach((j, m) -> b.append("- ").append(nombre(nombres, j)).append(": ").append(m).append('\n'));
            b.append('\n');
        }

        b.append("## Pesadilla del Krampus\n\n");
        if (d.pesadillaRecords.isEmpty()) b.append("Sin récords todavía.\n\n");
        else {
            b.append("| Tiempo | Grupo | Jugadores | Modo | Fecha |\n|---|---|---|---|---|\n");
            for (DatosEvento.Marca m : d.pesadillaRecords) {
                b.append("| ").append(m.segundos() / 60).append(':').append(String.format("%02d", m.segundos() % 60))
                        .append(" | ").append(m.grupo()).append(" | ").append(m.jugadores())
                        .append(" | ").append(m.dificil() ? "pesadilla" : "normal")
                        .append(" | ").append(m.fecha() == null ? String.valueOf(m.ano()) : m.fecha()).append(" |\n");
            }
            b.append('\n');
        }
        if (!d.pesadillaLogros.isEmpty()) {
            b.append("### Logros\n\n");
            d.pesadillaLogros.forEach((j, l) -> b.append("- ").append(nombre(nombres, j)).append(": ").append(String.join(", ", l)).append('\n'));
            b.append('\n');
        }
        if (!d.pesadillaRobados.isEmpty()) {
            b.append("### Objetos robados por devolver\n\n");
            d.pesadillaRobados.forEach((j, l) -> b.append("- ").append(nombre(nombres, j)).append(": ").append(l.size()).append(" objeto(s)\n"));
            b.append('\n');
        }

        Path ruta = server.getWorldPath(LevelResource.ROOT).resolve("pastaland-registro.md");
        try {
            Files.writeString(ruta, b.toString(), StandardCharsets.UTF_8);
            PastaLandEventos.LOGGER.info("[Respaldos] Registro escrito en {}", ruta);
            return ruta;
        } catch (IOException e) {
            PastaLandEventos.LOGGER.error("[Respaldos] No se pudo escribir el registro", e);
            return null;
        }
    }

    private static String nombre(Map<String, String> nombres, String clave) {
        String n = nombres.get(clave);
        return n != null ? n + " (" + clave + ")" : clave;
    }

    private static void tabla(StringBuilder b, String titulo, Map<String, Integer> m, Map<String, String> nombres) {
        b.append("### ").append(titulo).append("\n\n");
        if (m == null || m.isEmpty()) {
            b.append("(nada todavía)\n\n");
            return;
        }
        m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> b.append("- ").append(nombre(nombres, e.getKey())).append(": ").append(e.getValue()).append('\n'));
        b.append('\n');
    }

    private static void tablaConjuntos(StringBuilder b, String titulo, Map<String, ? extends Collection<String>> m, Map<String, String> nombres, boolean jugadoresDentro) {
        b.append("### ").append(titulo).append("\n\n");
        if (m == null || m.isEmpty()) {
            b.append("(nada todavía)\n\n");
            return;
        }
        m.entrySet().stream().sorted((x, y) -> Integer.compare(y.getValue().size(), x.getValue().size()))
                .forEach(e -> b.append("- ").append(jugadoresDentro ? e.getKey() : nombre(nombres, e.getKey())).append(": ").append(e.getValue().size())
                        .append(" (").append(String.join(", ", e.getValue().stream().map(v -> jugadoresDentro ? nombre(nombres, v) : v).sorted().toList())).append(")\n"));
        b.append('\n');
    }
}

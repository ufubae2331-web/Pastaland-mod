package net.pastaland.eventos.datos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.pastaland.eventos.PastaLandEventos;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Datos del evento que pertenecen al mundo (no a la configuración): rankings, calendario, lista de
 * buenos y malos, árbol comunitario y carreras. Se guardan en {@code <mundo>/pastaland-eventos-datos.json}.
 */
public final class DatosEvento {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static DatosEvento actual = new DatosEvento();
    private static Path ruta;
    private static boolean sucio = false;

    /** Último nombre conocido de cada jugador (para rankings con gente desconectada). */
    public Map<String, String> nombres = new HashMap<>();
    /** Regalos escondidos encontrados por jugador. */
    public Map<String, Integer> regalosEncontrados = new HashMap<>();
    /** Días del calendario abiertos por jugador, por año: "uuid" -> lista de "2026-5". */
    public Map<String, Set<String>> calendario = new HashMap<>();
    /** Puntos de buenas y malas acciones. */
    public Map<String, Integer> buenas = new HashMap<>();
    public Map<String, Integer> malas = new HashMap<>();
    /** Árbol comunitario. */
    public Posicion arbol = null;
    /** Objetos donados al árbol, guardados como JSON de ItemStack. */
    public List<String> donaciones = new ArrayList<>();
    /** UUID de quien hizo cada donación (misma posición que en {@link #donaciones}). */
    public List<String> donantes = new ArrayList<>();
    /** Nivel de meta comunitaria alcanzado por el árbol (0-3), para anunciar cada nivel una sola vez. */
    public int nivelArbol = 0;
    public Map<String, Integer> donacionesPorJugador = new HashMap<>();
    public int ultimoRepartoArbol = 0;
    /** Regalos pendientes de entregar (JSON de ItemStack) a jugadores que no estaban conectados. */
    public Map<String, List<String>> pendientes = new HashMap<>();
    /** Jugadores que se han conectado durante el evento. */
    public Set<String> participantes = new HashSet<>();
    /** Carreras: salida, meta y victorias. */
    public Posicion salidaCarrera = null;
    public Posicion metaCarrera = null;
    public Map<String, Integer> victoriasCarrera = new HashMap<>();
    /** Victorias en guerras de bolas. */
    public Map<String, Integer> victoriasBolas = new HashMap<>();

    public record Posicion(String dimension, int x, int y, int z) {
    }

    public static DatosEvento get() {
        return actual;
    }

    public static void cargar(MinecraftServer server) {
        ruta = server.getWorldPath(LevelResource.ROOT).resolve("pastaland-eventos-datos.json");
        actual = new DatosEvento();
        if (Files.exists(ruta)) {
            try (Reader reader = Files.newBufferedReader(ruta, StandardCharsets.UTF_8)) {
                DatosEvento leidos = GSON.fromJson(reader, DatosEvento.class);
                if (leidos != null) actual = leidos;
            } catch (IOException | JsonParseException e) {
                PastaLandEventos.LOGGER.error("No se pudieron leer los datos del evento ({})", ruta, e);
            }
        }
        actual.completar();
    }

    private void completar() {
        if (nombres == null) nombres = new HashMap<>();
        if (regalosEncontrados == null) regalosEncontrados = new HashMap<>();
        if (calendario == null) calendario = new HashMap<>();
        if (buenas == null) buenas = new HashMap<>();
        if (malas == null) malas = new HashMap<>();
        if (donaciones == null) donaciones = new ArrayList<>();
        if (donacionesPorJugador == null) donacionesPorJugador = new HashMap<>();
        if (donantes == null) donantes = new ArrayList<>();
        while (donantes.size() < donaciones.size()) donantes.add("");
        if (pendientes == null) pendientes = new HashMap<>();
        if (participantes == null) participantes = new HashSet<>();
        if (victoriasCarrera == null) victoriasCarrera = new HashMap<>();
        if (victoriasBolas == null) victoriasBolas = new HashMap<>();
    }

    /** Marca los datos para guardarlos en el próximo guardado periódico. */
    public static void marcar() {
        sucio = true;
    }

    public static void guardarSiHaceFalta() {
        if (sucio) guardar();
    }

    public static void guardar() {
        if (ruta == null) return;
        try {
            Path temporal = ruta.resolveSibling(ruta.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
                GSON.toJson(actual, writer);
            }
            Files.move(temporal, ruta, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            sucio = false;
        } catch (IOException e) {
            PastaLandEventos.LOGGER.error("No se pudieron guardar los datos del evento", e);
        }
    }

    public static int sumar(Map<String, Integer> mapa, String clave, int cantidad) {
        int nuevo = mapa.getOrDefault(clave, 0) + cantidad;
        mapa.put(clave, nuevo);
        marcar();
        return nuevo;
    }
}

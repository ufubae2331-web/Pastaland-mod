package net.pastaland.mate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Datos del mate que pertenecen al mundo: récord de ronda y pases. En {@code <mundo>/pastaland-mate-datos.json}. */
public final class Datos {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Datos actual = new Datos();
    private static Path ruta;
    private static boolean sucio = false;

    /** Ronda más larga: cantidad de pases, quiénes estaban y cuándo. */
    public int recordPases = 0;
    public List<String> recordGente = new ArrayList<>();
    public String recordFecha = "";
    /** Mates pasados en rondas por cada jugador (uuid -> pases). */
    public Map<String, Integer> pases = new HashMap<>();
    public Map<String, String> nombres = new HashMap<>();

    public static Datos get() {
        return actual;
    }

    public static void cargar(MinecraftServer server) {
        ruta = server.getWorldPath(LevelResource.ROOT).resolve("pastaland-mate-datos.json");
        actual = new Datos();
        if (Files.exists(ruta)) {
            try (Reader r = Files.newBufferedReader(ruta, StandardCharsets.UTF_8)) {
                Datos d = GSON.fromJson(r, Datos.class);
                if (d != null) actual = d;
            } catch (IOException | JsonParseException e) {
                PastaLandMate.LOGGER.error("No se pudieron leer los datos del mate ({})", ruta, e);
            }
        }
        if (actual.recordGente == null) actual.recordGente = new ArrayList<>();
        if (actual.recordFecha == null) actual.recordFecha = "";
        if (actual.pases == null) actual.pases = new HashMap<>();
        if (actual.nombres == null) actual.nombres = new HashMap<>();
    }

    public static void marcar() {
        sucio = true;
    }

    public static void guardarSiHaceFalta() {
        if (sucio) guardar();
    }

    public static void guardar() {
        if (ruta == null) return;
        try {
            Path tmp = ruta.resolveSibling(ruta.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(actual, w);
            }
            Files.move(tmp, ruta, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            sucio = false;
        } catch (IOException e) {
            PastaLandMate.LOGGER.error("No se pudieron guardar los datos del mate", e);
        }
    }
}

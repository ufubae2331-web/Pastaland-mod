package net.pastaland.mate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Configuración del mod, en {@code config/pastaland-mate.json}. */
public final class Config {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path RUTA = FabricLoader.getInstance().getConfigDir().resolve("pastaland-mate.json");

    /** Enlace directo al paquete de recursos del mate (se pone con /mate paquete <enlace>). */
    public String paqueteUrl = "";
    /** Si es true, quien rechace el paquete no puede entrar al servidor. */
    public boolean paqueteObligatorio = false;
    /** Probabilidad (0-1) de que al cortar pasto o helechos salga un yuyo (cedrón, menta o burrito). */
    public double yuyosProbabilidad = 0.03;
    /** Aldeano matero: aparece a veces en las aldeas y vende yerba, mates, termos y yuyos. */
    public boolean matero = true;
    /** Cada cuántos minutos se intenta que aparezca un matero en la aldea de algún jugador. */
    public int materoCadaMinutos = 20;
    /** Materos cargados a la vez, como máximo. */
    public int materoMaximo = 3;

    public static Config cargar() {
        Config c = null;
        if (Files.exists(RUTA)) {
            try (Reader r = Files.newBufferedReader(RUTA, StandardCharsets.UTF_8)) {
                c = GSON.fromJson(r, Config.class);
            } catch (IOException | JsonParseException e) {
                PastaLandMate.LOGGER.error("No se pudo leer {}; se usan valores por defecto", RUTA, e);
            }
        }
        if (c == null) c = new Config();
        if (c.paqueteUrl == null) c.paqueteUrl = "";
        c.paqueteUrl = c.paqueteUrl.trim();
        c.yuyosProbabilidad = Math.clamp(c.yuyosProbabilidad, 0.0, 1.0);
        c.materoCadaMinutos = Math.clamp(c.materoCadaMinutos, 1, 1440);
        c.materoMaximo = Math.clamp(c.materoMaximo, 0, 20);
        c.guardar();
        return c;
    }

    public void guardar() {
        try {
            Files.createDirectories(RUTA.getParent());
            try (Writer w = Files.newBufferedWriter(RUTA, StandardCharsets.UTF_8)) {
                GSON.toJson(this, w);
            }
        } catch (IOException e) {
            PastaLandMate.LOGGER.error("No se pudo guardar {}", RUTA, e);
        }
    }
}

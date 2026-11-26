package net.pastaland.eventos.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import net.pastaland.eventos.PastaLandEventos;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DateTimeException;
import java.time.MonthDay;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Configuración persistente del evento, guardada en {@code config/pastaland-eventos.json}.
 * <p>
 * Los nombres de los campos son las claves del JSON, por eso están en español y sin tildes.
 */
public final class ConfigEvento {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path RUTA = FabricLoader.getInstance().getConfigDir().resolve("pastaland-eventos.json");
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("MM-dd");

    /** Modo de funcionamiento del evento. */
    public enum Modo {
        /** Se activa solo dentro del rango de fechas configurado. */
        AUTO,
        /** Forzado encendido por un OP, sin importar la fecha. */
        ACTIVADO,
        /** Forzado apagado por un OP, sin importar la fecha. */
        DESACTIVADO
    }

    // ---- Claves del JSON -------------------------------------------------------------------

    /** AUTO, ACTIVADO o DESACTIVADO. */
    public Modo modo = Modo.AUTO;
    /** Primer día del evento en modo AUTO (formato MM-dd). */
    public String fechaInicio = "12-20";
    /** Último día del evento en modo AUTO (formato MM-dd). Puede ser del año siguiente. */
    public String fechaFin = "01-06";
    /** Zona horaria para las fechas y la medianoche de Año Nuevo. Vacío = la del servidor. */
    public String zonaHoraria = "";

    /** Mantiene el cielo nevando durante todo el evento. */
    public boolean nevadaContinua = true;
    /** Columnas extra por jugador y tick en las que se acumula nieve (0 = ritmo vanilla). */
    public int aceleradorNieve = 6;
    /** Radio en bloques alrededor de cada jugador donde actúa el acelerador. */
    public int radioAcelerador = 64;
    /** Envía copos de nieve visibles a los jugadores al aire libre (funciona sin reconectar). */
    public boolean particulasCopos = true;
    /** Permite que el agua de biomas cálidos se congele. Desactivado por defecto para no romper granjas ni canales. */
    public boolean congelarAgua = false;
    /** Al terminar el evento, la nieve de biomas cálidos se derrite poco a poco. */
    public boolean derretirAlTerminar = true;

    /** Celebración de Año Nuevo (cuenta atrás + fuegos artificiales) a medianoche del 1 de enero. */
    public boolean celebrarAnoNuevo = true;
    /** Cohetes lanzados alrededor de cada jugador en la celebración. */
    public int cohetesPorJugador = 12;
    /** Último año celebrado, para no repetir la celebración si el servidor se reinicia. */
    public int ultimoAnoCelebrado = 0;

    // ---- Carga y guardado ------------------------------------------------------------------

    public static ConfigEvento cargar() {
        if (Files.notExists(RUTA)) {
            ConfigEvento nueva = new ConfigEvento();
            nueva.guardar();
            return nueva;
        }
        try (Reader reader = Files.newBufferedReader(RUTA, StandardCharsets.UTF_8)) {
            ConfigEvento leida = GSON.fromJson(reader, ConfigEvento.class);
            if (leida == null) {
                leida = new ConfigEvento();
            }
            leida.normalizar();
            leida.guardar(); // Añade al archivo las claves nuevas de futuras versiones.
            return leida;
        } catch (IOException | JsonParseException e) {
            PastaLandEventos.LOGGER.error("No se pudo leer {}; se usan valores por defecto. Corrige el archivo y usa /pastaland navidad recargar.", RUTA, e);
            return new ConfigEvento();
        }
    }

    public void guardar() {
        try {
            Files.createDirectories(RUTA.getParent());
            Path temporal = RUTA.resolveSibling(RUTA.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
            Files.move(temporal, RUTA, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            PastaLandEventos.LOGGER.error("No se pudo guardar {}", RUTA, e);
        }
    }

    private void normalizar() {
        if (modo == null) modo = Modo.AUTO;
        if (parsearFecha(fechaInicio) == null) {
            PastaLandEventos.LOGGER.warn("fechaInicio '{}' no es válida (usa MM-dd); se usa 12-20", fechaInicio);
            fechaInicio = "12-20";
        }
        if (parsearFecha(fechaFin) == null) {
            PastaLandEventos.LOGGER.warn("fechaFin '{}' no es válida (usa MM-dd); se usa 01-06", fechaFin);
            fechaFin = "01-06";
        }
        if (zonaHoraria == null) zonaHoraria = "";
        if (!zonaHoraria.isBlank()) {
            try {
                ZoneId.of(zonaHoraria);
            } catch (DateTimeException e) {
                PastaLandEventos.LOGGER.warn("zonaHoraria '{}' no es válida (ejemplo: Europe/Madrid); se usa la del servidor", zonaHoraria);
                zonaHoraria = "";
            }
        }
        aceleradorNieve = Math.clamp(aceleradorNieve, 0, 64);
        radioAcelerador = Math.clamp(radioAcelerador, 16, 160);
        cohetesPorJugador = Math.clamp(cohetesPorJugador, 0, 64);
    }

    // ---- Utilidades ------------------------------------------------------------------------

    public ZoneId zona() {
        return zonaHoraria.isBlank() ? ZoneId.systemDefault() : ZoneId.of(zonaHoraria);
    }

    public MonthDay inicio() {
        return parsearFecha(fechaInicio);
    }

    public MonthDay fin() {
        return parsearFecha(fechaFin);
    }

    /** ¿Está la fecha dentro del rango? Soporta rangos que cruzan el cambio de año (p. ej. 12-20 → 01-06). */
    public boolean dentroDeFechas(MonthDay hoy) {
        MonthDay inicio = inicio();
        MonthDay fin = fin();
        if (!inicio.isAfter(fin)) {
            return !hoy.isBefore(inicio) && !hoy.isAfter(fin);
        }
        return !hoy.isBefore(inicio) || !hoy.isAfter(fin);
    }

    private static MonthDay parsearFecha(String texto) {
        if (texto == null) return null;
        try {
            return MonthDay.parse(texto.trim(), FORMATO_FECHA);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}

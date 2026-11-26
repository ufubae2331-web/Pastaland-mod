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

    /** Durante el evento, el comerciante ambulante es Papá Noel. */
    public boolean papaNoelActivo = true;
    /** Minutos que se queda Papá Noel antes de despedirse. */
    public int papaNoelMinutos = 20;
    /** Cada cuántos minutos llega Papá Noel solo junto a algún jugador (0 = solo con los comerciantes naturales o por comando). */
    public int papaNoelVisitaCadaMinutos = 60;
    /** Veces que se puede hacer el trato (1 cubo de leche → 10 galletas) con cada Papá Noel. */
    public int papaNoelUsos = 32;

    /** Gorro de Navidad en todos los mobs y Creepers vestidos de Krampus (necesita el paquete de recursos). */
    public boolean gorrosActivos = true;
    /** Radio alrededor de cada jugador en el que los mobs llevan gorro. */
    public int radioGorros = 48;
    /** Máximo de gorros a la vez en todo el servidor (protege el rendimiento con granjas grandes). */
    public int maxGorros = 400;

    /** Enlace directo al paquete de recursos que viste a Papá Noel. Vacío = sin traje (solo nombre). */
    public String paqueteUrl = "";
    /** SHA-1 del paquete. Vacío = el del paquete incluido en el mod (lo normal). */
    public String paqueteSha1 = "";
    /** Si es true, quien rechace el paquete no puede entrar durante el evento. */
    public boolean paqueteObligatorio = false;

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
        papaNoelMinutos = Math.clamp(papaNoelMinutos, 1, 240);
        papaNoelVisitaCadaMinutos = Math.clamp(papaNoelVisitaCadaMinutos, 0, 1440);
        papaNoelUsos = Math.clamp(papaNoelUsos, 1, 999);
        radioGorros = Math.clamp(radioGorros, 8, 128);
        maxGorros = Math.clamp(maxGorros, 0, 5000);
        if (paqueteUrl == null) paqueteUrl = "";
        paqueteUrl = paqueteUrl.trim();
        if (paqueteSha1 == null) paqueteSha1 = "";
        paqueteSha1 = paqueteSha1.trim().toLowerCase(java.util.Locale.ROOT);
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

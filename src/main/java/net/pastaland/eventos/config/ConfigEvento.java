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

    /**
     * Solo para pruebas: simula otra fecha y hora (formato "2026-12-05 21:30"). Vacío = la fecha real.
     * Sirve para probar el calendario, el reparto del árbol o el Año Nuevo antes de tiempo.
     */
    public String fechaPrueba = "";
    /** Hay que tener el mod PastaLand Eventos en el juego para entrar (el cliente dibuja el Krampus, los efectos...). */
    public boolean exigirModCliente = true;
    /** Nombres que pueden entrar sin el mod (bots de prueba). Un * al final vale como prefijo: "Bot*". */
    public java.util.List<String> sinModPermitidos = new java.util.ArrayList<>();
    /** Dónde bajar el mod (se muestra a quien intenta entrar sin él). */
    public String enlaceModCliente = "";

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
    /** Veces que se puede hacer el trato (1 cubo de leche → 6-8 galletas de Papá Noel) con cada Papá Noel. */
    public int papaNoelUsos = 8;

    /** Gorro de Navidad en todos los mobs y Creepers vestidos de Krampus (necesita el paquete de recursos). */
    public boolean gorrosActivos = true;
    /** Radio alrededor de cada jugador en el que los mobs llevan gorro. */
    public int radioGorros = 48;
    /** Máximo de gorros a la vez en todo el servidor (protege el rendimiento con granjas grandes). */
    public int maxGorros = 400;

    // ---- Panel de funciones (se cambian desde /pastaland panel) -------------------------
    /** Regalos escondidos que aparecen cerca de los jugadores. */
    public boolean regalosEscondidos = true;
    /** Minutos entre regalos escondidos para cada jugador. */
    public int regalosCadaMinutos = 10;
    /** Calendario de Adviento (del 1 al 24 de diciembre, aunque el evento no haya empezado). */
    public boolean calendarioAdviento = true;
    /** Permite abrir más tarde los días del calendario que un jugador se perdió (hasta el 24). */
    public boolean calendarioRecuperar = true;
    /** Retroceso extra de las bolas de nieve entre jugadores y guerras de bolas. */
    public boolean guerraBolas = true;
    /** Minutos que dura una guerra de bolas. */
    public int guerraBolasMinutos = 5;
    /** Bendición al construir un gólem de nieve. */
    public boolean munecoSuerte = true;
    /** Noches del Krampus. */
    public boolean nocheKrampus = true;
    /** Probabilidad (0-1) de que una noche del evento sea Noche del Krampus. */
    public double nocheKrampusProbabilidad = 0.2;
    /** Lista de niños buenos y malos (Papá Noel da carbón a los malos). */
    public boolean buenosMalos = true;
    /** Trineo de Papá Noel cruzando el cielo cada noche. */
    public boolean trineo = true;
    /** Carreras de renos. */
    public boolean carreras = true;
    /** Probabilidad (0-1) de que un potro o caballo salvaje sea un Rudolph Dorado. */
    public boolean rudolphDorado = true;
    public double rudolphDoradoProbabilidad = 0.03;
    /** Luces de Navidad en las vallas de las aldeas. */
    public boolean lucesNavidad = true;
    /** Árbol de Navidad comunitario. */
    public boolean arbolComunitario = true;
    /** Hora (0-23) de Nochebuena a la que el árbol reparte los regalos. */
    public int arbolHoraReparto = 21;
    /** Si es true, la ceremonia de reparto se hace sola en Nochebuena (si no se hizo antes a mano). */
    public boolean arbolRepartoAutomatico = true;
    /** Villancicos de fondo cerca del árbol (solo para quien tiene el paquete de recursos). */
    public boolean arbolMusica = true;
    /** Objetos que el árbol no acepta como donación (para que no se llene de cosas sin valor). */
    public java.util.List<String> arbolNoAcepta = new java.util.ArrayList<>(java.util.List.of(
            "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:grass_block", "minecraft:cobblestone", "minecraft:stone",
            "minecraft:cobbled_deepslate", "minecraft:deepslate", "minecraft:netherrack", "minecraft:gravel", "minecraft:sand",
            "minecraft:red_sand", "minecraft:andesite", "minecraft:diorite", "minecraft:granite", "minecraft:tuff",
            "minecraft:calcite", "minecraft:cobblestone_slab", "minecraft:rotten_flesh", "minecraft:poisonous_potato",
            "minecraft:spider_eye", "minecraft:bone", "minecraft:string", "minecraft:wheat_seeds", "minecraft:stick",
            "minecraft:dead_bush", "minecraft:short_grass", "minecraft:snowball", "minecraft:end_stone", "minecraft:blackstone",
            "minecraft:basalt", "minecraft:soul_sand", "minecraft:soul_soil", "minecraft:mud", "minecraft:clay_ball"));
    /** Villancicos en discos (necesitan el paquete de recursos para oírse). */
    public boolean villancicos = true;
    /** Cuenta atrás dibujada en el cielo en Nochevieja. */
    public boolean cuentaAtrasCielo = true;

    /** Misiones diarias (3 al día, con puntos y regalos). */
    public boolean misionesDiarias = true;
    /** Duendes de Papá Noel con encargos en las aldeas. */
    public boolean duendes = true;
    /** Coro de aldeanos: villancicos junto a la campana por la noche. */
    public boolean coroAldeanos = true;
    /** Premios PastaLand (resumen final) automáticos al terminar el evento en modo AUTO. */
    public boolean resumenAutomatico = true;
    /** Cartel del salón de la fama junto al árbol. */
    public boolean salonFama = true;

    // ---- Actividades nuevas (página "Más actividades" del panel) ---------------------------

    /** Búsqueda del tesoro: cada día se esconden tesoros por el mapa y el chat da pistas. */
    public boolean busquedaTesoro = true;
    public int tesorosPorDia = 5;
    /** Distancia máxima al spawn (en bloques) a la que se esconden los tesoros. */
    public int tesorosRadio = 600;
    /** Papá Noel perdido: un día al azar se le escapan 4 renos y hay que encontrarlos. */
    public boolean papaNoelPerdido = true;
    /** Minutos que tienen los jugadores para encontrar los renos. */
    public int renosMinutos = 90;
    /** Krampus Gigante: jefe de Nochevieja que se derrota entre todos. */
    public boolean krampusGigante = true;
    /** Hora (0-23) del 31 de diciembre a la que aparece el Krampus Gigante. */
    public int krampusGiganteHora = 22;
    /** Mercadillo navideño: canjear galletas y puntos de buenas acciones. */
    public boolean mercadillo = true;
    /** Concurso de casas iluminadas: se registra la casa y los demás votan visitándola. */
    public boolean casasIluminadas = true;
    /** Chimeneas: las fogatas echan chispas de colores y en Nochebuena Papá Noel baja por algunas. */
    public boolean chimeneas = true;
    /** Hora (0-23) de Nochebuena a la que Papá Noel baja por las chimeneas. */
    public int chimeneasHora = 23;
    /** Villancicos suaves cerca de los duendes y del rincón de la foto. */
    public boolean musicaZonas = true;
    /** Objeto de colección del año (una bola de árbol distinta cada año). */
    public boolean coleccionable = true;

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
        if (fechaPrueba == null) fechaPrueba = "";
        if (sinModPermitidos == null) sinModPermitidos = new java.util.ArrayList<>();
        if (enlaceModCliente == null) enlaceModCliente = "";
        cargadaEn = System.currentTimeMillis();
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
        regalosCadaMinutos = Math.clamp(regalosCadaMinutos, 1, 120);
        guerraBolasMinutos = Math.clamp(guerraBolasMinutos, 1, 30);
        nocheKrampusProbabilidad = Math.clamp(nocheKrampusProbabilidad, 0.0, 1.0);
        if (rudolphDoradoProbabilidad == 0.10) rudolphDoradoProbabilidad = 0.03; // el 10 % era demasiado: vuelve al 3 %
        if (papaNoelUsos == 32) papaNoelUsos = 8; // el valor viejo por defecto: 32 tratos daban galletas casi infinitas
        rudolphDoradoProbabilidad = Math.clamp(rudolphDoradoProbabilidad, 0.0, 1.0);
        arbolHoraReparto = Math.clamp(arbolHoraReparto, 0, 23);
        tesorosPorDia = Math.clamp(tesorosPorDia, 1, 20);
        tesorosRadio = Math.clamp(tesorosRadio, 150, 5000);
        renosMinutos = Math.clamp(renosMinutos, 10, 600);
        krampusGiganteHora = Math.clamp(krampusGiganteHora, 0, 23);
        chimeneasHora = Math.clamp(chimeneasHora, 0, 23);
        if (arbolNoAcepta == null) arbolNoAcepta = new java.util.ArrayList<>();
        maxGorros = Math.clamp(maxGorros, 0, 5000);
        if (paqueteUrl == null) paqueteUrl = "";
        paqueteUrl = paqueteUrl.trim();
        if (paqueteSha1 == null) paqueteSha1 = "";
        paqueteSha1 = paqueteSha1.trim().toLowerCase(java.util.Locale.ROOT);
    }

    // ---- Utilidades ------------------------------------------------------------------------

    /** Fecha y hora actuales del evento (la real, o la de {@link #fechaPrueba} si está puesta). */
    public java.time.ZonedDateTime ahora() {
        if (fechaPrueba != null && !fechaPrueba.isBlank()) {
            try {
                java.time.LocalDateTime base = java.time.LocalDateTime.parse(fechaPrueba.trim(),
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                // La hora avanza a partir del momento en que se cargó la configuración.
                long transcurrido = System.currentTimeMillis() - cargadaEn;
                return base.atZone(zona()).plusNanos(transcurrido * 1_000_000L);
            } catch (DateTimeParseException e) {
                return java.time.ZonedDateTime.now(zona());
            }
        }
        return java.time.ZonedDateTime.now(zona());
    }

    private transient long cargadaEn = System.currentTimeMillis();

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

    /** Día en que empezó (o empezará) el evento en curso: el último {@link #fechaInicio} que no está en el futuro. */
    public java.time.LocalDate inicioDelEvento() {
        java.time.LocalDate hoy = ahora().toLocalDate();
        MonthDay md = parsearFecha(fechaInicio);
        if (md == null) md = MonthDay.of(12, 20);
        java.time.LocalDate d = md.atYear(hoy.getYear());
        return d.isAfter(hoy) ? md.atYear(hoy.getYear() - 1) : d;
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

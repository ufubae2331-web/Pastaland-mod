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
    /** El archivo existía pero no se pudo leer: no se pisa nunca; lo nuevo va a un archivo aparte. */
    private static boolean bloqueado = false;
    private static MinecraftServer servidor;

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
    /** Misiones fijadas para el día {@link #misionesDia} (índices en la lista de misiones): no cambian a mitad del día. */
    public String misionesDia = "";
    public List<Integer> misionesIds = new ArrayList<>();
    /** Jugadores que se han conectado durante el evento. */
    public Set<String> participantes = new HashSet<>();
    /** Carreras: salida, meta y victorias. */
    public Posicion salidaCarrera = null;
    public Posicion metaCarrera = null;
    public Map<String, Integer> victoriasCarrera = new HashMap<>();
    /** Victorias en guerras de bolas. */
    public Map<String, Integer> victoriasBolas = new HashMap<>();

    // ---- Estadísticas y actividades ------------------------------------------------------

    /** Estadísticas del evento por jugador: uuid -> (clave -> cantidad). Ver {@code Estadisticas}. */
    public Map<String, Map<String, Integer>> estadisticas = new HashMap<>();
    /** Progreso de las misiones diarias: uuid -> ("fecha|n" -> progreso). */
    public Map<String, Map<String, Integer>> misiones = new HashMap<>();
    /** Misiones ya cobradas: uuid -> {"fecha|n"} (y "fecha|todas" para el premio por completar las 3). */
    public Map<String, Set<String>> misionesCobradas = new HashMap<>();
    /** Encargos de duendes hechos: uuid -> {"fecha|uuidDuende"}. */
    public Map<String, Set<String>> encargos = new HashMap<>();

    /** Amigo invisible: quien regala -> a quién le regala. */
    public Map<String, String> amigoAsignado = new HashMap<>();
    /** Amigo invisible: quien regala -> objetos entregados (JSON de ItemStack). */
    public Map<String, List<String>> amigoRegalos = new HashMap<>();

    /** Concurso (de muñecos, casas o del duelo de construcción). */
    public String concursoTema = "";
    /** NADA, INSCRIPCION o VOTACION. */
    public String concursoFase = "NADA";
    public List<Entrada> concursoEntradas = new ArrayList<>();
    /** Votos: quien vota -> uuid del dueño de la entrada. */
    public Map<String, String> concursoVotos = new HashMap<>();
    /** Victorias en concursos y duelos. */
    public Map<String, Integer> victoriasConcurso = new HashMap<>();

    /** Centro de la arena del duelo de construcción. */
    public Posicion duelArena = null;

    /** Copia de seguridad de inventario, modo y posición de quien está en el duelo de construcción. */
    public Map<String, Respaldo> respaldos = new HashMap<>();

    /** Salón de la fama del último resumen (se muestra junto al árbol). */
    public List<String> salonFama = new ArrayList<>();
    public int ultimoResumen = 0;

    // ---- Búsqueda del tesoro ---------------------------------------------------------------

    /** Tesoros del día. {@code encontradoPor} vacío = sin encontrar. */
    public List<Tesoro> tesoros = new ArrayList<>();
    public String tesorosDia = "";
    /** Tesoros encontrados por semana: "2026-W49" -> (uuid -> cantidad). */
    public Map<String, Map<String, Integer>> tesorosSemana = new HashMap<>();
    /** Semanas ya premiadas. */
    public Set<String> tesorosSemanasPremiadas = new HashSet<>();

    // ---- Papá Noel perdido -------------------------------------------------------------------

    /** Fecha (yyyy-MM-dd) elegida para que se pierdan los renos. */
    public String renosDia = "";
    /** NADA, EN_CURSO, HECHO o FALLIDO. */
    public String renosEstado = "NADA";
    public List<Reno> renos = new ArrayList<>();
    /** Hora (milisegundos) a la que termina la búsqueda. */
    public long renosFin = 0;

    // ---- Krampus Gigante ---------------------------------------------------------------------

    /** Año en que ya salió el Krampus Gigante (para que salga una sola vez). */
    public int krampusGiganteAno = 0;
    /** Daño hecho al Krampus Gigante en la última batalla (uuid -> daño). */
    public Map<String, Integer> krampusGiganteDano = new HashMap<>();

    // ---- Mercadillo ---------------------------------------------------------------------------

    public Posicion mercadillo = null;

    // ---- Casas iluminadas -------------------------------------------------------------------

    public Map<String, Posicion> casas = new HashMap<>();
    /** Votos: quien vota -> dueño de la casa votada. */
    public Map<String, String> casasVotos = new HashMap<>();
    /** Ganador del último concurso (para el cartel del spawn). */
    public String casasGanador = "";
    public int casasAno = 0;

    // ---- Chimeneas, foto y colección -------------------------------------------------------

    /** Año en que Papá Noel ya bajó por las chimeneas. */
    public int chimeneasAno = 0;
    /** Rincón de la foto de Navidad. */
    public Posicion foto = null;
    public float fotoGiro = 0F;
    /** Quién recibió ya el objeto de colección de cada año: "2026" -> {uuid}. */
    public Map<String, Set<String>> coleccion = new HashMap<>();

    // Pesadilla del Krampus
    /** Versión de los escenarios ya construidos en sus dimensiones (0 = sin construir). */
    public int pesadillaVersion = 0;
    /** Dónde estaba cada jugador (y en qué modo de juego) antes de entrar: para devolverlo aunque se reinicie el servidor. */
    public Map<String, Regreso> pesadillaRegresos = new HashMap<>();

    /** Mejores tiempos de la Pesadilla del Krampus (de la primera campana al Krampus vencido). */
    public List<Marca> pesadillaRecords = new ArrayList<>();

    /** Objetos que robaron los diablillos y siguen en el saco del Krampus (uuid del dueño → objetos en JSON). */
    public Map<String, List<String>> pesadillaRobados = new HashMap<>();
    /** Logros de la Pesadilla conseguidos por cada jugador (uuid → ids de logro). */
    public Map<String, List<String>> pesadillaLogros = new HashMap<>();

    /** {@code jugadores} y {@code fecha} (aaaa-mm-dd) pueden faltar en marcas viejas (0 / null). */
    public record Marca(String grupo, int segundos, boolean dificil, int ano, int jugadores, String fecha) {
    }

    public record Regreso(String dimension, double x, double y, double z, float yaw, String modo) {
    }

    public record Posicion(String dimension, int x, int y, int z) {
    }

    public record Tesoro(int x, int z, String pista, String encontradoPor) {
    }

    public record Reno(String nombre, int x, int z, boolean encontrado, String encontradoPor) {
    }

    public record Entrada(String uuid, String nombre, Posicion pos) {
    }

    public record Respaldo(List<String> inventario, String modo, Posicion pos, float yaw, List<String> ender, int nivel, float progreso) {
    }

    public static DatosEvento get() {
        return actual;
    }

    public static void cargar(MinecraftServer server) {
        servidor = server;
        ruta = server.getWorldPath(LevelResource.ROOT).resolve("pastaland-eventos-datos.json");
        actual = new DatosEvento();
        bloqueado = false;
        if (Files.exists(ruta)) {
            // Antes de nada, una copia tal como está (si algo sale mal con una versión nueva, se vuelve a esta).
            Respaldos.copiar(ruta, "arranque");
            try (Reader reader = Files.newBufferedReader(ruta, StandardCharsets.UTF_8)) {
                DatosEvento leidos = GSON.fromJson(reader, DatosEvento.class);
                if (leidos != null) actual = leidos;
                else bloqueado = Files.size(ruta) > 0;
            } catch (IOException | JsonParseException e) {
                bloqueado = true;
                PastaLandEventos.LOGGER.error("No se pudieron leer los datos del evento ({})", ruta, e);
            }
            if (bloqueado) {
                Respaldos.apartarRoto(ruta);
                PastaLandEventos.LOGGER.error("[Respaldos] ¡OJO! {} no se pudo leer. NO se va a sobrescribir: lo nuevo se guarda en {}. "
                        + "Revisalo (o recuperá una copia de pastaland-respaldos/) y reiniciá.", ruta.getFileName(), archivoSeguro().getFileName());
            }
        }
        actual.completar();
        if (!bloqueado) Respaldos.registro(server);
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
        if (estadisticas == null) estadisticas = new HashMap<>();
        if (misiones == null) misiones = new HashMap<>();
        if (misionesCobradas == null) misionesCobradas = new HashMap<>();
        if (encargos == null) encargos = new HashMap<>();
        if (amigoAsignado == null) amigoAsignado = new HashMap<>();
        if (amigoRegalos == null) amigoRegalos = new HashMap<>();
        if (concursoTema == null) concursoTema = "";
        if (concursoFase == null) concursoFase = "NADA";
        if (concursoEntradas == null) concursoEntradas = new ArrayList<>();
        if (concursoVotos == null) concursoVotos = new HashMap<>();
        if (victoriasConcurso == null) victoriasConcurso = new HashMap<>();
        if (respaldos == null) respaldos = new HashMap<>();
        if (salonFama == null) salonFama = new ArrayList<>();
        if (tesoros == null) tesoros = new ArrayList<>();
        if (tesorosDia == null) tesorosDia = "";
        if (tesorosSemana == null) tesorosSemana = new HashMap<>();
        if (tesorosSemanasPremiadas == null) tesorosSemanasPremiadas = new HashSet<>();
        if (renosDia == null) renosDia = "";
        if (renosEstado == null) renosEstado = "NADA";
        if (renos == null) renos = new ArrayList<>();
        if (krampusGiganteDano == null) krampusGiganteDano = new HashMap<>();
        if (casas == null) casas = new HashMap<>();
        if (casasVotos == null) casasVotos = new HashMap<>();
        if (casasGanador == null) casasGanador = "";
        if (coleccion == null) coleccion = new HashMap<>();
        if (pesadillaRegresos == null) pesadillaRegresos = new HashMap<>();
        if (pesadillaRecords == null) pesadillaRecords = new ArrayList<>();
        if (pesadillaRobados == null) pesadillaRobados = new HashMap<>();
        if (pesadillaLogros == null) pesadillaLogros = new HashMap<>();
    }

    /** Marca los datos para guardarlos en el próximo guardado periódico. */
    public static void marcar() {
        sucio = true;
    }

    public static void guardarSiHaceFalta() {
        if (sucio) guardar();
    }

    /** Si el archivo de siempre está dañado, se guarda aquí para no pisarlo. */
    private static Path archivoSeguro() {
        return ruta.resolveSibling("pastaland-eventos-datos.nuevo.json");
    }

    /** True si al arrancar no se pudieron leer los datos (para avisar a los OP). */
    public static boolean bloqueado() {
        return bloqueado;
    }

    public static void guardar() {
        if (ruta == null) return;
        Path destino = bloqueado ? archivoSeguro() : ruta;
        if (!bloqueado && servidor != null) Respaldos.diario(servidor, ruta);
        try {
            Path temporal = destino.resolveSibling(destino.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
                GSON.toJson(actual, writer);
            }
            Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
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

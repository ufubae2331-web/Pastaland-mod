package net.pastaland.eventos.krampus;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.BuenosMalos;
import net.pastaland.eventos.funciones.Estadisticas;
import net.pastaland.eventos.funciones.Lugares;
import net.pastaland.eventos.funciones.Piezas;
import net.pastaland.eventos.funciones.Premios;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * La Pesadilla del Krampus (Nochevieja, o cuando un OP la activa):
 * <ol>
 *   <li>Se abre un portal helado delante del OP (o en el spawn). Quien lo cruza aparece en la esfera de nieve.</li>
 *   <li>En la esfera hay una casa abandonada: hay que encontrar las 4 campanas del trineo del Krampus
 *   (cocina, cuarto de los niños, desván y cobertizo) mientras la casa intenta asustarte.</li>
 *   <li>Con las 4 colgadas en el árbol del salón suena la cajita de música: hay que repetir su melodía tocando
 *   las campanas (3 rondas). Si te equivocas, se apaga todo y aparece él.</li>
 *   <li>Al acertar, la chimenea se convierte en un portal a la guarida del Krampus. Ahí cae del cielo y empieza
 *   la pelea. Al vencerlo se abre el portal de vuelta y cada uno recibe su botín según el daño que hizo.</li>
 * </ol>
 * Dentro nadie pierde nada: quien "muere" vuelve al último punto seguro con su inventario. Se juega en modo
 * aventura (no se pueden romper bloques) y al salir cada uno recupera su modo y vuelve a donde estaba.
 */
public final class Pesadilla {

    public static final ResourceKey<Level> ESFERA = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("pastaland", "esfera"));
    public static final ResourceKey<Level> GUARIDA = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("pastaland", "guarida"));

    private static final DustParticleOptions ROJO = new DustParticleOptions(0xB00000, 1.4F);
    private static final DustParticleOptions HIELO = new DustParticleOptions(0x9FE8FF, 1.2F);
    private static final DustParticleOptions NIEVE_NEGRA = new DustParticleOptions(0x0A0A0A, 1.6F);
    /** Tonos de las 4 campanas (do, mi, sol, do agudo... en versión siniestra). */
    static final float[] TONOS = {0.5F, 0.63F, 0.75F, 1.0F};
    /** Color de cada campana (para jugar sin sonido): roja, verde, azul y dorada. */
    static final int[] COLORES = {0xFF2A2A, 0x2AFF4A, 0x3A7CFF, 0xFFD21E};
    private static final String[] NOMBRES_COLOR = {"roja", "verde", "azul", "amarilla"};
    static final String[] NOMBRE_COLOR = {"🔴 roja", "🟢 verde", "🔵 azul", "🟡 dorada"};
    static final DustParticleOptions[] POLVO = {
            new DustParticleOptions(COLORES[0], 1.6F), new DustParticleOptions(COLORES[1], 1.6F),
            new DustParticleOptions(COLORES[2], 1.6F), new DustParticleOptions(COLORES[3], 1.6F)};
    private static int sustoPendiente = -1;
    private static UUID sustoVictima;
    private static final int[] RONDAS = {4, 5, 7};
    private static final int[] RONDAS_DIFICIL = {5, 6, 8};
    private static final int LIMITE_TICKS = 20 * 60 * 45;
    private static final int LIMITE_PELEA = 20 * 60 * 20;

    enum Fase { NADA, CONSTRUYENDO, CASA, PELEA, VICTORIA }

    private static Fase fase = Fase.NADA;
    private static int t = 0;
    private static MinecraftServer server;

    // Construcción
    private static Obra obra;
    private static boolean obraGuarida;
    private static ServerLevel destinoPortal;
    private static Vec3 portalPos;
    private static float portalYaw;

    // Portales
    private static Portal portalEntrada;
    private static Portal portalChimenea;
    private static Portal portalSalida;

    private static final Set<UUID> PARTICIPANTES = new LinkedHashSet<>();

    // Casa
    private static final boolean[] CAMPANA_HALLADA = new boolean[4];
    private static final Interaction[] CAMPANA_INT = new Interaction[4];
    private static final Display.ItemDisplay[] CAMPANA_VISTA = new Display.ItemDisplay[4];
    private static final Interaction[] ARBOL_INT = new Interaction[4];
    private static final Display.ItemDisplay[] ARBOL_VISTA = new Display.ItemDisplay[4];
    private static final List<Entity> DECORADO = new ArrayList<>();
    private static int ronda = -1;           // -1: buscando campanas; 0..2 rondas; 3 resuelto
    private static final List<Integer> SECUENCIA = new ArrayList<>();
    private static int tocando = -1;         // índice de la nota que suena (cajita) o -1
    private static int entrada = 0;          // notas acertadas por los jugadores en esta ronda
    private static int esperaRonda = -1;
    private static Modelo susto;
    private static int sustoFin;
    private static int proximoSusto;
    private static boolean casaPresentada;

    // Pelea
    private static Jefe jefe;
    private static int arenaDesde = -1;
    private static int vacioDesde = -1;
    private static int victoriaDesde = -1;
    private static boolean botinDado;
    /** Modo «pesadilla»: Krampus más duro, sustos más seguidos, melodías más largas y mejor botín. */
    static boolean dificil;
    private static boolean siguienteDificil;
    // Entrada desde el trono, final en paz y récords.
    private static Modelo entronado;
    private static boolean enPaz;
    private static int inicioPartida = -1;
    private static final List<Object[]> ESCOMBROS = new ArrayList<>();

    private Pesadilla() {
    }

    public static boolean enCurso() {
        return fase != Fase.NADA;
    }

    /** Para el OP: el acertijo final de la próxima partida (null = al azar). */
    public static String forzarAcertijo(String modo) {
        Acertijos.forzado = modo == null ? null : Acertijos.Modo.valueOf(modo);
        return modo == null ? "El acertijo de la próxima partida será al azar." : "La próxima partida tendrá el acertijo " + modo.toLowerCase() + ".";
    }

    public static String estado() {
        return switch (fase) {
            case NADA -> "sin empezar";
            case CONSTRUYENDO -> "preparando los escenarios (" + Math.round((obra == null ? 0 : obra.progreso()) * 100) + "%)";
            case CASA -> (ronda < 0 ? "buscando campanas (" + campanasHalladas() + "/4)" : ronda < 3 ? "acertijo, ronda " + (ronda + 1) : "chimenea abierta")
                    + " · " + Acertijos.describir() + " · campanas en: " + donde();
            case PELEA -> jefe == null ? "esperando al Krampus" : "¡pelea con el Krampus! (fase " + jefe.fase() + ")";
            case VICTORIA -> "Krampus derrotado";
        };
    }

    /** Dónde quedó cada campana sin encontrar (para el OP que ayuda a alguien trabado). */
    private static String donde() {
        List<String> s = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            if (ESCONDIDA[i] == null) continue;
            s.add(NOMBRES_COLOR[i] + ": " + ESCONDIDA[i].donde() + (CAMPANA_HALLADA[i] ? " ✔" : Jaulas.cerrada(ESCONDIDA[i].pos()) ? " (enjaulada)" : ""));
        }
        return String.join(", ", s);
    }

    /** Hay sitio para el portal (cuatro bloques de alto sin nada sólido). */
    private static boolean libre(ServerLevel l, BlockPos p) {
        for (int y = 0; y < 4; y++) {
            if (!l.getBlockState(p.above(y)).getCollisionShape(l, p.above(y)).isEmpty()) return false;
        }
        return true;
    }

    public static boolean esDimension(Level l) {
        return l.dimension() == ESFERA || l.dimension() == GUARIDA;
    }

    // =================================================================================================
    //  Empezar / terminar
    // =================================================================================================

    /** La próxima vez que se abra, en modo «pesadilla» (más difícil y con mejor botín). */
    public static void proximaDificil(boolean si) {
        siguienteDificil = si;
    }

    /**
     * Empieza la pesadilla. Si {@code op} no es null, el portal sale delante de él; si no, en el spawn.
     * Devuelve un error o null.
     */
    public static String abrir(MinecraftServer srv, ServerPlayer op) {
        if (fase != Fase.NADA) {
            siguienteDificil = false;
            return "La pesadilla ya está en marcha (" + estado() + ").";
        }
        server = srv;
        ServerLevel esfera = srv.getLevel(ESFERA), guarida = srv.getLevel(GUARIDA);
        if (esfera == null || guarida == null) {
            return "Faltan las dimensiones de la pesadilla: hay que reiniciar el servidor una vez con esta versión del mod.";
        }
        if (op != null) {
            if (esDimension(op.level())) return "Ábrela desde el mundo normal.";
            destinoPortal = (ServerLevel) op.level();
            Vec3 mira = Vec3.directionFromRotation(0, op.getYRot());
            // A 4 bloques delante, o más cerca si hay una pared; apoyado en el suelo.
            portalPos = op.position().add(mira.scale(2));
            for (int d = 4; d >= 2; d--) {
                Vec3 c = op.position().add(mira.scale(d));
                int suelo = destinoPortal.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        Mth.floor(c.x), Mth.floor(c.z));
                double y = Math.abs(suelo - op.getY()) <= 2 ? suelo : op.getY();
                if (libre(destinoPortal, BlockPos.containing(c.x, y, c.z))) {
                    portalPos = new Vec3(c.x, y, c.z);
                    break;
                }
            }
            portalYaw = op.getYRot();
        } else {
            destinoPortal = srv.overworld();
            BlockPos s = Lugares.spawn(srv);
            portalPos = Vec3.atBottomCenterOf(s).add(0, 0, 4);
            portalYaw = 180F;
        }
        t = 0;
        dificil = siguienteDificil;
        siguienteDificil = false;
        PARTICIPANTES.clear();
        VUELTO.clear();
        reiniciarCasa();
        jefe = null;
        arenaDesde = -1;
        victoriaDesde = -1;
        botinDado = false;
        enPaz = false;
        inicioPartida = -1;
        TOCADOS.clear();
        quitarFinal();
        restaurarChimenea();
        // Por si quedó algo robado de una pesadilla anterior (servidor caído a mitad), se devuelve ya.
        Ladrones.devolverTodo(srv, false);
        Ladrones.reiniciar();
        Rescate.quitarTodo(srv);
        Rescate.reiniciar();
        cargarChunks(true);
        if (DatosEvento.get().pesadillaVersion != Escenarios.VERSION) {
            fase = Fase.CONSTRUYENDO;
            obra = Escenarios.esfera();
            obraGuarida = false;
            avisarTodos(Component.literal("Algo se está formando… el aire se ha vuelto muy frío.").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        } else {
            if (Escenarios.LAMPARAS.isEmpty()) Escenarios.esfera(); // rellena la lista de lámparas (solo la primera vez)
            abrirPortal();
        }
        return null;
    }

    private static void abrirPortal() {
        fase = Fase.CASA;
        t = 0;
        proximoSusto = 20 * 40;
        portalEntrada = new Portal(destinoPortal, portalPos, portalYaw, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), ROJO, true);
        destinoPortal.playSound(null, BlockPos.containing(portalPos), SoundEvents.END_PORTAL_SPAWN, SoundSource.MASTER, 1.5F, 0.6F);
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(j, Component.literal("La Pesadilla del Krampus").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal(dificil ? "☠ MODO PESADILLA ☠ · ¿te atreves a cruzarlo?" : "Se abrió un portal… ¿te atreves a cruzarlo?")
                            .withStyle(dificil ? ChatFormatting.RED : ChatFormatting.GRAY));
            Premios.sonar(j, SoundEvents.AMBIENT_CAVE.value(), 1F, 0.5F);
        }
        BlockPos b = BlockPos.containing(portalPos);
        avisarTodos(Component.literal("😈 Se abrió el portal de la Pesadilla del Krampus en " + b.getX() + ", " + b.getY() + ", " + b.getZ()
                + ". Entrad juntos: dentro no se pierde nada al morir." + (dificil ? " ☠ Modo pesadilla: más difícil, mejor botín." : ""))
                .withStyle(ChatFormatting.RED));
    }

    /** Lo quita todo y devuelve a cada uno a donde estaba. */
    public static void cancelar(MinecraftServer srv) {
        if (fase == Fase.NADA) return;
        server = srv;
        terminar(Component.literal("La pesadilla se desvanece…").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /**
     * El servidor se apaga a mitad de pesadilla: se limpia lo que se guardaría en el mundo (jefe, diablillos,
     * chunks forzados, chimenea encendida). Los jugadores se quedan donde estén; al volver a entrar los devuelve
     * {@link #alConectar}.
     */
    public static void alDetener(MinecraftServer srv) {
        if (fase == Fase.NADA) return;
        server = srv;
        if (jefe != null) jefe.quitar();
        jefe = null;
        Ladrones.devolverTodo(srv, false);
        Rescate.quitarTodo(srv);
        Linterna.quitarTodo(srv);
        Plano.quitarTodo(srv);
        Muneco.quitar();
        Jaulas.quitar();
        Acertijos.quitar();
        Embrujo.quitar(srv);
        quitarFinal();
        restaurarChimenea();
        cargarChunks(false);
        fase = Fase.NADA;
        obra = null;
    }

    private static void terminar(Component mensaje) {
        if (jefe != null) jefe.quitar();
        jefe = null;
        Ladrones.devolverTodo(server, false);
        Rescate.quitarTodo(server);
        if (portalEntrada != null) portalEntrada.quitar();
        if (portalChimenea != null) portalChimenea.quitar();
        if (portalSalida != null) portalSalida.quitar();
        portalEntrada = portalChimenea = portalSalida = null;
        quitarCasa();
        Embrujo.quitar(server);
        AdornosCasa.quitarGuarida();
        Llegada.quitarTodo();
        quitarFinal();
        restaurarChimenea();
        for (ServerPlayer j : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (esDimension(j.level())) devolver(j);
        }
        cargarChunks(false);
        fase = Fase.NADA;
        obra = null;
        if (mensaje != null) avisarTodos(mensaje);
    }

    private static void cargarChunks(boolean si) {
        for (ResourceKey<Level> k : List.of(ESFERA, GUARIDA)) {
            ServerLevel l = server.getLevel(k);
            if (l == null) continue;
            for (int cx = -3; cx <= 2; cx++) for (int cz = -3; cz <= 2; cz++) l.setChunkForced(cx, cz, si);
        }
    }

    // =================================================================================================
    //  Tick
    // =================================================================================================

    public static void alTick(MinecraftServer srv) {
        tickPrueba();
        if (!AL_CONECTAR.isEmpty()) {
            server = srv;
            AL_CONECTAR.entrySet().removeIf(e -> {
                if (e.getValue() > 0) {
                    e.setValue(e.getValue() - 1);
                    return false;
                }
                ServerPlayer j = srv.getPlayerList().getPlayer(e.getKey());
                // Se quedó dentro de una pesadilla que ya no existe (o en la guarida de otra que aún no llegó a la pelea).
                boolean guaridaSinPelea = j != null && j.level().dimension() == GUARIDA && fase != Fase.PELEA && fase != Fase.VICTORIA;
                if (j != null && esDimension(j.level()) && (fase == Fase.NADA || fase == Fase.CONSTRUYENDO || guaridaSinPelea)) devolver(j);
                return true;
            });
        }
        if (srv.getTickCount() % 20 == 0) Records.mantenerCartel(srv);
        if (fase == Fase.NADA) return;
        server = srv;
        t++;
        if (fase != Fase.CONSTRUYENDO && !enPaz) Embrujo.ambiente(srv, srv.getLevel(ESFERA), t);
        Llegada.tick();
        AdornosCasa.tickGuarida(t);
        switch (fase) {
            case CONSTRUYENDO -> construir();
            case CASA -> {
                tickPortales();
                tickCasa();
            }
            case PELEA -> {
                tickPortales();
                tickPelea();
            }
            case VICTORIA -> {
                tickPortales();
                if (jefe != null) {
                    jefe.tick();
                    if (jefe.terminado()) jefe = null;
                }
                tickFinal();
                if (t - victoriaDesde > 20 * 150) {
                    terminar(Component.literal("La pesadilla terminó. PastaLand está a salvo… por este año.").withStyle(ChatFormatting.GOLD));
                }
            }
            default -> {
            }
        }
        if (fase != Fase.NADA && fase != Fase.CONSTRUYENDO && t > LIMITE_TICKS) {
            terminar(Component.literal("Amanece. La pesadilla se desvanece…").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    private static void construir() {
        ServerLevel l = server.getLevel(obraGuarida ? GUARIDA : ESFERA);
        if (l == null || obra.avanzar(l, 6000)) {
            if (!obraGuarida) {
                obra = Escenarios.guarida();
                obraGuarida = true;
            } else {
                DatosEvento.get().pesadillaVersion = Escenarios.VERSION;
                DatosEvento.marcar();
                obra = null;
                abrirPortal();
            }
        }
    }

    private static final java.util.Map<UUID, Integer> VUELTO = new java.util.HashMap<>();

    private static void tickPortales() {
        if (portalEntrada != null) {
            portalEntrada.tick(t);
            for (ServerPlayer j : portalEntrada.dentro()) {
                // Recién vuelto a casa: el portal no lo vuelve a tragar enseguida.
                Integer vuelta = VUELTO.get(j.getUUID());
                if (vuelta != null && t - vuelta < 100) continue;
                if (enPaz) entrarPaz(j, 0);
                else if (fase == Fase.PELEA || fase == Fase.VICTORIA) entrarGuarida(j);
                else entrarEsfera(j);
            }
        }
        if (portalChimenea != null) {
            portalChimenea.tick(t);
            for (ServerPlayer j : portalChimenea.dentro()) entrarGuarida(j);
        }
        if (portalSalida != null) {
            portalSalida.tick(t);
            for (ServerPlayer j : portalSalida.dentro()) {
                VUELTO.put(j.getUUID(), t);
                devolver(j);
                j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("Volviste a casa. ¡Feliz Año Nuevo!").withStyle(ChatFormatting.GOLD)));
            }
        }
    }

    // =================================================================================================
    //  Viajes
    // =================================================================================================

    private static void entrarEsfera(ServerPlayer j) {
        ServerLevel l = server.getLevel(ESFERA);
        guardarRegreso(j);
        llevar(j, l, Escenarios.LLEGADA_ESFERA, 0F);
        j.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
        Premios.sonar(j, SoundEvents.PORTAL_TRAVEL, 0.4F, 0.6F);
        GestorEvento.titulo(j, Component.literal("La esfera de nieve").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.literal("Algo no está bien en esta casa…").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                "🔔 El Krampus escondió las 4 campanas de su trineo en la casa y en el patio. Encontradlas y colgadlas "
                        + "en el árbol del salón. Si escucháis un cascabel… estáis cerca.").withStyle(ChatFormatting.GRAY)));
        if (!casaPresentada) {
            casaPresentada = true;
            crearCasa();
        }
        Llegada.empezar(j, l);
        Linterna.dar(j);
        Plano.dar(j);
    }

    private static void entrarGuarida(ServerPlayer j) {
        ServerLevel l = server.getLevel(GUARIDA);
        guardarRegreso(j);
        Linterna.quitar(j);
        Plano.quitar(j);
        llevar(j, l, Escenarios.LLEGADA_GUARIDA, 180F);
        j.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
        Premios.sonar(j, SoundEvents.PORTAL_TRAVEL, 0.4F, 0.4F);
        GestorEvento.titulo(j, Component.literal("La guarida del Krampus").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Component.literal("No hay vuelta atrás").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (fase == Fase.CASA) {
            fase = Fase.PELEA;
            arenaDesde = t;
            vacioDesde = -1;
            quitarSusto();
            SustosCasa.quitar();
            Muneco.quitar();
            Jaulas.quitar();
            Acertijos.quitar();
            Linterna.quitarTodo(server);
            Plano.quitarTodo(server);
            Embrujo.quitar(server);
            AdornosCasa.guarida(l);
        }
    }

    private static void llevar(ServerPlayer j, ServerLevel l, Vec3 p, float yaw) {
        j.teleportTo(l, p.x, p.y, p.z, Set.of(), yaw, 0F, true);
    }

    private static void guardarRegreso(ServerPlayer j) {
        PARTICIPANTES.add(j.getUUID());
        Map<String, DatosEvento.Regreso> r = DatosEvento.get().pesadillaRegresos;
        String id = j.getUUID().toString();
        if (!esDimension(j.level()) || !r.containsKey(id)) {
            if (!esDimension(j.level())) {
                r.put(id, new DatosEvento.Regreso(j.level().dimension().identifier().toString(), j.getX(), j.getY(), j.getZ(), j.getYRot(),
                        j.gameMode.getGameModeForPlayer().getName()));
                DatosEvento.marcar();
            }
        }
        if (j.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) j.setGameMode(GameType.ADVENTURE);
    }

    /** Devuelve al jugador a donde estaba antes de entrar (o al spawn) con su modo de juego. */
    public static void devolver(ServerPlayer j) {
        Rescate.soltar(j);
        Linterna.quitar(j);
        Plano.quitar(j);
        DatosEvento.Regreso r = DatosEvento.get().pesadillaRegresos.remove(j.getUUID().toString());
        DatosEvento.marcar();
        ServerLevel l = null;
        Vec3 p;
        float yaw = 0;
        if (r != null) {
            l = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(r.dimension())));
            p = new Vec3(r.x(), r.y(), r.z());
            yaw = r.yaw();
            GameType modo = GameType.byName(r.modo(), GameType.SURVIVAL);
            if (j.gameMode.getGameModeForPlayer() != modo) j.setGameMode(modo);
        } else {
            p = Vec3.atBottomCenterOf(Lugares.spawn(server));
            if (j.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) j.setGameMode(GameType.SURVIVAL);
        }
        if (l == null) l = server.overworld();
        // Si estaba pegado al portal de entrada (lo normal: es donde lo cruzó), aparece unos pasos por delante.
        if (portalEntrada != null && l == destinoPortal && p.distanceToSqr(portalPos) < 9) {
            Vec3 atras = Vec3.directionFromRotation(0, portalYaw).scale(-3);
            p = new Vec3(portalPos.x + atras.x, p.y, portalPos.z + atras.z);
            yaw = portalYaw + 180F;
        }
        j.removeEffect(MobEffects.DARKNESS);
        llevar(j, l, p, yaw);
    }

    /** Al conectarse: si se quedó dentro de una pesadilla que ya terminó, vuelve a casa. */
    public static void alConectar(ServerPlayer j) {
        // No se le puede cambiar de dimensión en pleno login: se hace un segundo después.
        if (esDimension(j.level())) AL_CONECTAR.put(j.getUUID(), 20);
    }

    private static final java.util.Map<UUID, Integer> AL_CONECTAR = new java.util.HashMap<>();

    /** "Morir" dentro: no se muere. Vuelve al último punto seguro, con todo su inventario. Devuelve false si se evita la muerte. */
    public static boolean permitirMuerte(Entity e, net.minecraft.world.damagesource.DamageSource fuente, float dano) {
        if (jefe != null && jefe.es(e)) {
            // Ya está muriendo (golpe en creativo, /kill, vacío...): se ignora; si no, saldría un segundo portal.
            if (jefe.muerto()) {
                if (e instanceof net.minecraft.world.entity.LivingEntity v) v.setHealth(1F);
                return false;
            }
            // El último golpe se cuenta solo hasta la vida que le quedaba (que un mazazo final no dé el primer puesto).
            if (e instanceof net.minecraft.world.entity.LivingEntity v) alDanar(e, fuente, Math.min(dano, Math.max(1F, v.getHealth())));
            jefe.morir();
            if (fase == Fase.PELEA) alVencer();
            return false;
        }
        if (!(e instanceof ServerPlayer j) || !esDimension(j.level())) return true;
        boolean guarida = j.level().dimension() == GUARIDA;
        if (guarida) TOCADOS.add(j.getUUID());
        // En la pelea con compañeros: queda congelado hasta que alguien lo saque.
        if (guarida && fase == Fase.PELEA && jefe != null && !jefe.muerto()) {
            j.setHealth(j.getMaxHealth());
            if (Rescate.congelar(j, t)) return false;
        }
        arrastrar(j);
        return false;
    }

    /** Lo de siempre al "morir" dentro: vuelve al punto seguro con su inventario. */
    private static void arrastrar(ServerPlayer j) {
        j.setHealth(j.getMaxHealth());
        j.clearFire();
        j.removeAllEffects();
        j.getFoodData().setFoodLevel(20);
        boolean guarida = j.level().dimension() == GUARIDA;
        if (guarida && jefe != null) jefe.alCaer(j);
        llevar(j, (ServerLevel) j.level(), guarida ? Escenarios.LLEGADA_GUARIDA : Escenarios.LLEGADA_ESFERA, guarida ? 180F : 0F);
        j.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
        j.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 4, false, false));
        GestorEvento.titulo(j, Component.literal("El Krampus te arrastró").withStyle(ChatFormatting.DARK_RED),
                Component.literal("…pero todavía no ha terminado contigo").withStyle(ChatFormatting.GRAY));
        Premios.sonar(j, SoundEvents.WITCH_CELEBRATE, 1F, 0.4F);
    }

    /** Quien se cayó o se congeló en la guarida (para el logro «Intocable»). */
    private static final Set<UUID> TOCADOS = new java.util.HashSet<>();

    static boolean congelado(ServerPlayer j) {
        return Rescate.congelado(j);
    }

    static void enGuaridaPublico(Component c) {
        if (server != null) enGuarida(server.getLevel(GUARIDA), c);
    }

    // =================================================================================================
    //  La casa
    // =================================================================================================

    private static void reiniciarCasa() {
        java.util.Arrays.fill(CAMPANA_HALLADA, false);
        ronda = -1;
        SECUENCIA.clear();
        tocando = -1;
        entrada = 0;
        esperaRonda = -1;
        casaPresentada = false;
        sustoPendiente = -1;
        APAGAR.clear();
        quitarCasa();
    }

    /** Escondite elegido en esta partida para cada campana. */
    private static final Escenarios.Escondite[] ESCONDIDA = {
            Escenarios.ESCONDITES[0][0], Escenarios.ESCONDITES[1][0], Escenarios.ESCONDITES[2][0], Escenarios.ESCONDITES[3][0]};

    /** Dónde estaba la campana {@code i} si ya la encontraron (para el plano), o null. */
    static Vec3 campanaEncontrada(int i) {
        return CAMPANA_HALLADA[i] && ESCONDIDA[i] != null ? ESCONDIDA[i].pos() : null;
    }

    private static Vec3 campana(int i) {
        return ESCONDIDA[i].pos();
    }

    private static int campanasHalladas() {
        int n = 0;
        for (boolean b : CAMPANA_HALLADA) if (b) n++;
        return n;
    }

    private static void crearCasa() {
        ServerLevel l = server.getLevel(ESFERA);
        inicioPartida = t;
        // Cada partida, las campanas en otro sitio (uno de los escondites posibles de cada una).
        net.minecraft.util.RandomSource r = l.getRandom();
        // Y cada noche cambia también qué color va con qué grupo de escondites, y el acertijo final.
        List<Integer> orden = new ArrayList<>(List.of(0, 1, 2, 3));
        java.util.Collections.shuffle(orden, new java.util.Random(r.nextLong()));
        for (int i = 0; i < 4; i++) {
            Escenarios.Escondite[] g = Escenarios.ESCONDITES[orden.get(i)];
            ESCONDIDA[i] = g[r.nextInt(g.length)];
        }
        Acertijos.elegir(r);
        fallos = 0;
        Plano.reiniciar();
        for (int i = 0; i < 4; i++) {
            if (CAMPANA_HALLADA[i]) continue;
            Vec3 p = campana(i);
            CAMPANA_VISTA[i] = Piezas.objeto(l, p, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BELL), new Vector3f(0, 0.25F, 0), 0.55F, i * 70F);
            CAMPANA_VISTA[i].setBrightnessOverride(new Brightness(9, 9));
            Piezas.anadir(l, CAMPANA_VISTA[i]);
            CAMPANA_INT[i] = Piezas.interaccion(l, p, 0.7F, 0.6F);
            Piezas.anadir(l, CAMPANA_INT[i]);
        }
        // Mensajes escritos en las paredes.
        texto(l, new Vec3(-1.4, 68, 7), -90, "NO MIRES ATRÁS");
        texto(l, new Vec3(1.95, 72.5, 8), 90, "ÉL SABE SI TE HAS\nPORTADO MAL");
        texto(l, new Vec3(0.5, 68.2, 11.95), 180, "ya viene");
        texto(l, new Vec3(-6.95, 72.9, 6.5), 90, "🔔🔔🔔🔔");
        // Notas de los niños: una pista por campana, pegadas por la casa.
        String[] firmas = {"— Tomi", "— Lucía", "— Tomi", "— Lucía"};
        for (int i = 0; i < 4; i++) nota(l, Escenarios.NOTAS[i], Escenarios.NOTAS_YAW[i], ESCONDIDA[i].pista() + Acertijos.pista(i) + "\n" + firmas[i], COLORES[i]);
        // La lista de niños malos del Krampus, en el sótano, con los nombres de quienes están jugando.
        StringBuilder lista = new StringBuilder("LISTA DE NIÑOS MALOS\n");
        int n = 0;
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            if (n++ >= 8) break;
            lista.append("\n✘ ").append(j.getGameProfile().name());
        }
        lista.append("\n✘ …");
        Display.TextDisplay ld = Piezas.texto(l, new Vec3(7.94, 61.2, 6.5), Component.literal(lista.toString()).withStyle(ChatFormatting.DARK_RED));
        ld.setBillboardConstraints(Display.BillboardConstraints.FIXED);
        ld.setBackgroundColor(0xC8C9B28A);
        ld.setTransformation(new Transformation(new Matrix4f().rotateY(-(-90F) * Mth.DEG_TO_RAD).scale(0.55F)));
        ld.setViewRange(0.4F);
        Piezas.anadir(l, ld);
        DECORADO.add(ld);
        // Cajita de música sobre la chimenea.
        Display.BlockDisplay cajita = Piezas.bloque(l, Escenarios.CAJITA, Blocks.JUKEBOX.defaultBlockState(), new Vector3f(), 0.3F, false);
        Piezas.anadir(l, cajita);
        DECORADO.add(cajita);
        AdornosCasa.crear(l);
        List<Vec3> sinHallar = new ArrayList<>();
        for (int i = 0; i < 4; i++) if (!CAMPANA_HALLADA[i]) sinHallar.add(campana(i));
        Jaulas.crear(l, sinHallar);
        actualizarArbol();
    }

    /** Nota de papel escrita por los niños, con un borde del color de la campana de la que habla. */
    private static void nota(ServerLevel l, Vec3 p, float yaw, String s, int color) {
        Display.TextDisplay d = Piezas.texto(l, p, Component.literal(s).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        d.setBillboardConstraints(Display.BillboardConstraints.FIXED);
        d.setBackgroundColor(0xF0EFE4C8);
        d.setTransformation(new Transformation(new Matrix4f().rotateY(-yaw * Mth.DEG_TO_RAD).scale(0.42F)));
        d.setViewRange(0.35F);
        d.setGlowColorOverride(color);
        Piezas.anadir(l, d);
        DECORADO.add(d);
    }

    private static void texto(ServerLevel l, Vec3 p, float yaw, String s) {
        Display.TextDisplay d = Piezas.texto(l, p, Component.literal(s).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        d.setBillboardConstraints(Display.BillboardConstraints.FIXED);
        d.setBackgroundColor(0);
        d.setTransformation(new Transformation(new Matrix4f().rotateY(-yaw * Mth.DEG_TO_RAD).scale(0.9F)));
        d.setViewRange(0.4F);
        Piezas.anadir(l, d);
        DECORADO.add(d);
    }

    /** Las campanas ya encontradas, colgadas en el árbol (y clicables cuando empieza la música). */
    private static void actualizarArbol() {
        ServerLevel l = server.getLevel(ESFERA);
        Vec3 a = Escenarios.ARBOL;
        Vec3[] sitios = {a.add(-0.85, 1.2, -1.65), a.add(0.85, 1.25, -1.65), a.add(-0.75, 2.15, -1.3), a.add(0.75, 2.2, -1.3)};
        for (int i = 0; i < 4; i++) {
            if (!CAMPANA_HALLADA[i] || ARBOL_VISTA[i] != null) continue;
            ARBOL_VISTA[i] = Piezas.objeto(l, sitios[i], new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BELL), new Vector3f(), 0.5F, 0F);
            ARBOL_VISTA[i].setBrightnessOverride(new Brightness(7, 7));
            Piezas.anadir(l, ARBOL_VISTA[i]);
            ARBOL_INT[i] = Piezas.interaccion(l, sitios[i].add(0, -0.25, 0), 0.55F, 0.55F);
            Piezas.anadir(l, ARBOL_INT[i]);
        }
    }

    private static void quitarCasa() {
        for (int i = 0; i < 4; i++) {
            if (CAMPANA_VISTA[i] != null) Piezas.quitar(CAMPANA_VISTA[i]);
            if (CAMPANA_INT[i] != null) Piezas.quitar(CAMPANA_INT[i]);
            if (ARBOL_VISTA[i] != null) Piezas.quitar(ARBOL_VISTA[i]);
            if (ARBOL_INT[i] != null) Piezas.quitar(ARBOL_INT[i]);
            CAMPANA_VISTA[i] = ARBOL_VISTA[i] = null;
            CAMPANA_INT[i] = ARBOL_INT[i] = null;
        }
        AdornosCasa.quitar();
        SustosCasa.quitar();
        Acertijos.quitar();
        Jaulas.quitar();
        Linterna.quitarTodo(server);
        Plano.quitarTodo(server);
        Muneco.quitar();
        DECORADO.forEach(Piezas::quitar);
        DECORADO.clear();
        quitarSusto();
    }

    /** Clic en una campana escondida o en una del árbol. */
    public static boolean alInteractuar(ServerPlayer j, Entity e) {
        if (fase == Fase.PELEA && jefe != null) return jefe.alInteractuar(j, e);
        if (fase != Fase.CASA) return false;
        if (Acertijos.alInteractuar(j, e)) return true;
        for (int i = 0; i < 4; i++) {
            if (e == CAMPANA_INT[i]) {
                if (Jaulas.cerrada(ESCONDIDA[i].pos())) {
                    j.displayClientMessage(Component.literal("🔒 La campana está enjaulada: alguien tiene que pisar la placa").withStyle(ChatFormatting.GRAY), true);
                    return true;
                }
                encontrar(j, i);
                return true;
            }
            if (e == ARBOL_INT[i]) {
                tocarCampana(j, i);
                return true;
            }
        }
        return false;
    }

    private static void encontrar(ServerPlayer j, int i) {
        if (CAMPANA_HALLADA[i]) return;
        CAMPANA_HALLADA[i] = true;
        Plano.cambio();
        Jaulas.liberar(ESCONDIDA[i].pos());
        Piezas.quitar(CAMPANA_VISTA[i]);
        Piezas.quitar(CAMPANA_INT[i]);
        CAMPANA_VISTA[i] = null;
        CAMPANA_INT[i] = null;
        ServerLevel l = (ServerLevel) j.level();
        l.playSound(null, j.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.MASTER, 1F, TONOS[i] * 1.5F);
        int n = campanasHalladas();
        enCasa(Component.literal("🔔 " + j.getGameProfile().name() + " encontró la campana " + NOMBRE_COLOR[i] + " en " + ESCONDIDA[i].donde() + " (" + n + "/4)")
                .withStyle(ChatFormatting.GOLD));
        actualizarArbol();
        // Una página del diario de los niños por cada campana encontrada.
        enCasa(SustosCasa.pagina(n - 1));
        // Encontrar una campana siempre trae algo: un susto propio del sitio, o el Krampus asomándose.
        if (n < 4 && SustosCasa.alCoger(l, j, ESCONDIDA[i].pos())) susto(l, j, false);
        if (n == 4) {
            // El Krampus oyó la última campana: entra en la casa y hay que llegar al árbol.
            quitarSusto();
            SustosCasa.empezarPersecucion(l, t);
        }
    }

    private static void nuevaRonda() {
        SECUENCIA.clear();
        java.util.Random r = new java.util.Random();
        for (int k = 0; k < (dificil ? RONDAS_DIFICIL : RONDAS)[ronda]; k++) SECUENCIA.add(r.nextInt(4));
        tocando = 0;
        entrada = 0;
        enCasa(Component.literal("🎵 Ronda " + (ronda + 1) + "/3: escuchad la cajita… y repetid la melodía tocando las campanas del árbol.")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void tocarCampana(ServerPlayer j, int i) {
        ServerLevel l = (ServerLevel) j.level();
        sonarNota(l, i, false);
        if (Acertijos.modo != Acertijos.Modo.MELODIA) return;
        if (ronda < 0 || ronda >= 3 || tocando >= 0 || esperaRonda >= 0) return;
        if (SECUENCIA.get(entrada) == i) {
            entrada++;
            if (entrada >= SECUENCIA.size()) {
                l.playSound(null, BlockPos.containing(Escenarios.CAJITA), SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.8F, 0.6F);
                ronda++;
                if (ronda >= 3) acertijoResuelto(l);
                else {
                    enCasa(Component.literal("✔ ¡Bien! La cajita gira más rápido…").withStyle(ChatFormatting.GREEN));
                    esperaRonda = t + 50;
                }
            }
        } else {
            fallos++;
            enCasa(Component.literal("✘ " + j.getGameProfile().name() + " tocó la campana equivocada…").withStyle(ChatFormatting.DARK_RED));
            apagon(l);
            susto(l, j, true);
            esperaRonda = t + 90;
        }
    }

    private static void sonarNota(ServerLevel l, int i, boolean cajita) {
        Vec3 p = ARBOL_VISTA[i] != null ? ARBOL_VISTA[i].position() : Escenarios.ARBOL;
        l.playSound(null, BlockPos.containing(p), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.MASTER, 1.2F, TONOS[i]);
        l.playSound(null, BlockPos.containing(p), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.MASTER, 0.5F, TONOS[i] * 0.5F);
        l.sendParticles(ParticleTypes.NOTE, p.x, p.y + 0.4, p.z, 3, 0.2, 0.2, 0.2, 0);
        l.sendParticles(POLVO[i], p.x, p.y + 0.1, p.z, 16, 0.25, 0.3, 0.25, 0);
        if (cajita) {
            Vec3 c = Escenarios.CAJITA;
            // Fuerte: se oye desde toda la casa (y guía hasta la chimenea).
            Sonidos.en(l, c, Sonidos.CAJITA, 2.6F, TONOS[i] * 1.6F);
            l.sendParticles(POLVO[i], c.x, c.y + 0.4, c.z, 14, 0.15, 0.25, 0.15, 0);
        }
        if (ARBOL_VISTA[i] != null) {
            Display.ItemDisplay d = ARBOL_VISTA[i];
            d.setBrightnessOverride(new Brightness(15, 15));
            d.setGlowingTag(true);
            d.setGlowColorOverride(COLORES[i]);
            APAGAR.add(new int[]{i, t + 12});
        }
    }

    private static final List<int[]> APAGAR = new ArrayList<>();
    private static int fallos;

    /** El acertijo de la casa (el que sea) quedó resuelto. */
    static void acertijoResuelto(ServerLevel l) {
        ronda = 3;
        tocando = -1;
        if (fallos == 0 && Acertijos.modo == Acertijos.Modo.MELODIA) {
            for (ServerPlayer j : l.players()) if (!j.isSpectator()) Logros.dar(server, j, Logros.OIDO);
        }
        resolverCasa(l);
    }

    private static void resolverCasa(ServerLevel l) {
        enCasa(Component.literal("La melodía termina. Se oye una risa dentro de la chimenea… El fuego se vuelve rojo.")
                .withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        Sonidos.en(l, Escenarios.CHIMENEA, Sonidos.RISA, 2F, 0.8F);
        Sonidos.en(l, Escenarios.CHIMENEA, Sonidos.CADENAS, 1.5F, 0.7F);
        l.playSound(null, BlockPos.containing(Escenarios.CHIMENEA), SoundEvents.END_PORTAL_SPAWN, SoundSource.MASTER, 1F, 0.5F);
        // Fuego del alma y portal en la boca de la chimenea.
        for (int z = 5; z <= 7; z++) {
            l.setBlock(new BlockPos(-10, 65, z), Blocks.SOUL_SOIL.defaultBlockState(), 2);
            l.setBlock(new BlockPos(-9, 65, z), Blocks.SOUL_SOIL.defaultBlockState(), 2);
        }
        l.setBlock(new BlockPos(-9, 66, 6), Blocks.SOUL_CAMPFIRE.defaultBlockState(), 2);
        portalChimenea = new Portal(l, new Vec3(-8.1, 66, 6.5), 90F, null, ROJO, false);
        apagon(l);
        for (ServerPlayer j : l.players()) {
            GestorEvento.titulo(j, Component.literal("La chimenea").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal("Él os espera al otro lado").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    private static void restaurarChimenea() {
        ServerLevel l = server.getLevel(ESFERA);
        if (l == null) return;
        for (int z = 5; z <= 7; z++) {
            l.setBlock(new BlockPos(-10, 65, z), Blocks.NETHERRACK.defaultBlockState(), 2);
            l.setBlock(new BlockPos(-9, 65, z), Blocks.NETHERRACK.defaultBlockState(), 2);
        }
        l.setBlock(new BlockPos(-9, 66, 6), Blocks.CAMPFIRE.defaultBlockState(), 2);
        for (BlockPos p : Escenarios.LAMPARAS) lampara(l, p, true);
    }

    private static void tickCasa() {
        ServerLevel l = server.getLevel(ESFERA);
        if (l == null) return;
        // Las campanas escondidas tintinean de vez en cuando (para orientarse).
        if (t % (dificil ? 140 : 70) == 0) {
            for (int i = 0; i < 4; i++) {
                if (CAMPANA_VISTA[i] == null) continue;
                Vec3 p = campana(i);
                l.playSound(null, BlockPos.containing(p), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.MASTER, 0.7F, 1.6F + i * 0.1F);
                l.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 0.3, p.z, 2, 0.15, 0.15, 0.15, 0.01);
                l.sendParticles(POLVO[i], p.x, p.y + 0.3, p.z, 4, 0.15, 0.15, 0.15, 0);
            }
        }
        // Cada campana del árbol suelta de vez en cuando polvo de su color (para aprenderse los colores).
        if (t % 25 == 0) {
            for (int i = 0; i < 4; i++) {
                if (ARBOL_VISTA[i] == null) continue;
                Vec3 p = ARBOL_VISTA[i].position();
                l.sendParticles(POLVO[i], p.x, p.y, p.z, 2, 0.12, 0.12, 0.12, 0);
            }
        }
        Embrujo.tick(l, t);
        AdornosCasa.tick(t);
        SustosCasa.tick(l, t);
        Jaulas.tick(l, t);
        Linterna.tick(l, t);
        Plano.tick(l, t);
        Muneco.tick(l, t);
        SustosCasa.ambienteZonas(l, t);
        // Mientras se buscan las campanas, la cajita de la chimenea suena sola de vez en cuando, llamando.
        if (ronda < 0 && !SustosCasa.persiguiendo() && t % 900 == 450) {
            Sonidos.en(l, Escenarios.CAJITA, Sonidos.CAJITA, 2.2F, 0.75F);
            l.sendParticles(ParticleTypes.NOTE, Escenarios.CAJITA.x, Escenarios.CAJITA.y + 0.5, Escenarios.CAJITA.z, 3, 0.2, 0.1, 0.2, 0.5);
        }
        if (SustosCasa.persiguiendo() && SustosCasa.tickPersecucion(l, t, dificil)) {
            int a = SustosCasa.atrapados();
            enCasa(Component.literal(a == 0 ? "El Krampus se desvanece entre las sombras… ¡nadie cayó en sus garras!"
                    : "El Krampus se desvanece con una risa… (" + a + " atrapado" + (a == 1 ? "" : "s") + ")").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            enCasa(Acertijos.anuncio().copy().withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            esperaRonda = t + 60;
        }
        if (sustoPendiente >= 0 && t >= sustoPendiente) {
            sustoPendiente = -1;
            ServerPlayer v = server.getPlayerList().getPlayer(sustoVictima);
            if (v != null && v.level() == l) susto(l, v, false);
        }
        // Apagar el brillo de las campanas del árbol después de sonar.
        APAGAR.removeIf(a -> {
            if (t < a[1]) return false;
            if (ARBOL_VISTA[a[0]] != null) {
                ARBOL_VISTA[a[0]].setBrightnessOverride(new Brightness(7, 7));
                ARBOL_VISTA[a[0]].setGlowingTag(false);
            }
            return true;
        });
        // Cajita de música.
        if (esperaRonda >= 0 && t >= esperaRonda) {
            esperaRonda = -1;
            if (ronda < 0 && Acertijos.modo != Acertijos.Modo.MELODIA) {
                ronda = 0;
                Acertijos.empezar(l);
            } else if (Acertijos.modo == Acertijos.Modo.MELODIA) {
                if (ronda < 0) ronda = 0;
                if (ronda < 3) nuevaRonda();
            }
            restaurarLuces(l);
        }
        if (tocando >= 0 && t % 16 == 0) {
            if (tocando < SECUENCIA.size()) {
                sonarNota(l, SECUENCIA.get(tocando), true);
                l.sendParticles(ParticleTypes.NOTE, Escenarios.CAJITA.x, Escenarios.CAJITA.y + 0.5, Escenarios.CAJITA.z, 2, 0.1, 0.1, 0.1, 0.5);
                tocando++;
            } else {
                tocando = -1;
                enCasa(Component.literal("Vuestro turno…").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
        }
        // Muñeco de nieve que gira la cabeza hacia el jugador más cercano.
        if (t % 30 == 0) {
            BlockPos c = Escenarios.CABEZA_MUNECO;
            net.minecraft.world.entity.player.Player cerca = l.getNearestPlayer(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 20, false);
            if (cerca != null) {
                Direction d = Direction.getApproximateNearest(cerca.getX() - c.getX() - 0.5, 0, cerca.getZ() - c.getZ() - 0.5);
                if (d.getAxis().isHorizontal()) {
                    BlockState s = Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
                    if (!l.getBlockState(c).equals(s)) {
                        l.setBlock(c, s, 2);
                        l.playSound(null, c, SoundEvents.SNOW_STEP, SoundSource.BLOCKS, 0.8F, 0.5F);
                    }
                }
            }
        }
        // Sustos al azar.
        if (susto != null) {
            Modelo.Pose p = Animaciones.acechar(t);
            if ((t / 3) % 5 == 0) Animaciones.tic(p, (t / 15) % 2 == 0 ? 1 : -1);
            if (t % 2 == 0) susto.aplicar(p, 2);
            if (t >= sustoFin) quitarSusto();
        }
        if (--proximoSusto <= 0 && !l.players().isEmpty() && !SustosCasa.persiguiendo()) {
            proximoSusto = 20 * ((dificil ? 15 : 25) + l.getRandom().nextInt(dificil ? 30 : 40));
            sustoAlAzar(l);
        }
    }

    private static void sustoAlAzar(ServerLevel l) {
        ServerPlayer j = l.players().get(l.getRandom().nextInt(l.players().size()));
        switch (l.getRandom().nextInt(4)) {
            case 0 -> apagon(l);
            case 1 -> {
                Sonidos.para(j, Sonidos.SUSURRO, SoundSource.HOSTILE, 1F, 0.9F);
                Sonidos.para(j, Sonidos.LATIDO, SoundSource.HOSTILE, 0.8F, 1.1F);
                j.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            }
            default -> {
                // Primero parpadean las luces… y después aparece.
                Embrujo.parpadear(l, t, 16);
                sustoPendiente = t + 16;
                sustoVictima = j.getUUID();
            }
        }
    }

    /** El Krampus se asoma: cerca de alguien (o de golpe justo delante de su cara si {@code detras}). */
    private static void susto(ServerLevel l, ServerPlayer j, boolean detras) {
        quitarSusto();
        Vec3 pos;
        float escala;
        if (detras) {
            // Delante, a la distancia que deje la pared (si hay una, se pega a ella).
            Vec3 dir = Vec3.directionFromRotation(0, j.getYRot());
            double dist = 2.1;
            while (dist > 1.1 && !l.getBlockState(BlockPos.containing(j.position().add(dir.scale(dist)).add(0, 1.2, 0))).isAir()) dist -= 0.2;
            pos = j.position().add(dir.scale(dist));
            escala = 0.6F;
        } else {
            pos = null;
            double mejor = 1e9;
            for (Vec3 s : Escenarios.SUSTOS) {
                double d = s.distanceTo(j.position());
                if (d > 5 && d < 22 && d < mejor) {
                    mejor = d;
                    pos = s;
                }
            }
            if (pos == null) return;
            escala = 0.55F;
        }
        Vec3 d = j.position().subtract(pos);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        susto = Modelo.crear(l, pos, yaw, escala, null);
        sustoFin = t + (detras ? 26 : 34);
        if (detras) {
            Sonidos.para(j, Sonidos.RUGIDO, SoundSource.HOSTILE, 1.4F, 1.1F);
            Sonidos.para(j, Sonidos.CADENAS, SoundSource.HOSTILE, 1F, 1F);
            l.playSound(null, j.blockPosition(), SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 0.8F, 0.4F);
            j.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false));
        } else {
            Sonidos.en(l, pos, Sonidos.GRUNIDO, 1.4F, 0.9F);
            Sonidos.en(l, pos, Sonidos.RISA, 0.9F, 0.8F);
        }
        l.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.5, pos.z, 30, 0.5, 1, 0.5, 0.02);
    }

    private static void quitarSusto() {
        if (susto == null) return;
        susto.quitar();
        susto = null;
    }

    private static void apagon(ServerLevel l) {
        for (BlockPos p : Escenarios.LAMPARAS) lampara(l, p, false);
        AdornosCasa.luces(false);
        l.playSound(null, BlockPos.containing(Escenarios.ARBOL), SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 1.5F, 0.5F);
        for (ServerPlayer j : l.players()) j.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
    }

    private static void restaurarLuces(ServerLevel l) {
        for (BlockPos p : Escenarios.LAMPARAS) lampara(l, p, true);
        AdornosCasa.luces(true);
    }

    private static void lampara(ServerLevel l, BlockPos p, boolean on) {
        BlockState s = l.getBlockState(p);
        if (s.hasProperty(BlockStateProperties.LIT)) l.setBlock(p, s.setValue(BlockStateProperties.LIT, on), 2);
    }

    // =================================================================================================
    //  La pelea
    // =================================================================================================

    private static void tickPelea() {
        ServerLevel l = server.getLevel(GUARIDA);
        if (l == null) return;
        brasas(l);
        if (jefe == null) {
            // Unos segundos de tensión antes de que caiga del cielo.
            int espera = t - arenaDesde;
            entradaTrono(l, espera);
            if (espera == 60) enGuarida(l, Component.literal("El suelo tiembla…").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            if (espera > 40 && espera % 20 == 0) {
                for (ServerPlayer j : l.players()) Sonidos.para(j, Sonidos.LATIDO, SoundSource.HOSTILE, 1.3F, 0.8F + espera / 500F);
            }
            if (espera >= 200 && l.players().stream().anyMatch(p -> !p.isSpectator())) {
                jefe = Jefe.aparecer(l, Escenarios.CENTRO_GUARIDA, (int) l.players().stream().filter(p -> !p.isSpectator()).count());
                arenaDesde = t;
            }
            return;
        }
        if (entronado != null) {
            entronado.quitar();
            entronado = null;
        }
        jefe.tick();
        if (!jefe.muerto()) {
            Ladrones.tick(l, t);
            Rescate.tick(l, t, Pesadilla::arrastrar);
        }
        if (jefe.terminado()) {
            // Alguien borró el cuerpo o el modelo (comando, limpiador de entidades...): no dejar a nadie encerrado.
            terminar(Component.literal("El Krampus se desvaneció entre la niebla…").withStyle(ChatFormatting.DARK_RED));
            return;
        }
        boolean hayAlguien = l.players().stream().anyMatch(p -> !p.isSpectator());
        if (hayAlguien) vacioDesde = -1;
        else if (vacioDesde < 0) vacioDesde = t;
        if (vacioDesde >= 0 && t - vacioDesde > 20 * 60) {
            terminar(Component.literal("Nadie se quedó a pelear: el Krampus se fue con su saco…").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!jefe.muerto() && t - arenaDesde > LIMITE_PELEA) {
            jefe.escapar();
            terminar(Component.literal("El Krampus se cansó de jugar y desapareció entre la niebla…").withStyle(ChatFormatting.DARK_RED));
        }
    }

    /** Brasas y chispas que suben por toda la arena: dan luz y movimiento a la guarida. */
    private static void brasas(ServerLevel l) {
        if (t % 4 != 0 || l.players().isEmpty()) return;
        var r = l.getRandom();
        for (int i = 0; i < 3; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * (Escenarios.RADIO_ARENA - 6);
            double x = Escenarios.CENTRO_GUARIDA.x + Math.cos(a) * d, z = Escenarios.CENTRO_GUARIDA.z + Math.sin(a) * d;
            l.sendParticles(ParticleTypes.SMALL_FLAME, x, Escenarios.SUELO + 1.1, z, 1, 0.1, 0.4, 0.1, 0.01);
            if (r.nextFloat() < 0.3F) l.sendParticles(ParticleTypes.LAVA, x, Escenarios.SUELO + 1.1, z, 1, 0, 0, 0, 0);
        }
    }

    public static void alDanar(Entity e, net.minecraft.world.damagesource.DamageSource fuente, float dano) {
        if (jefe == null || !jefe.es(e) || jefe.muerto()) return;
        Entity a = fuente.getEntity();
        if (a instanceof ServerPlayer j) jefe.alDanar(j, dano);
    }

    /** Lo llama el mixin de LivingEntity.hurtServer antes de nada: false = se ignora el golpe. */
    public static boolean permitirGolpeJefe(Entity e, net.minecraft.world.damagesource.DamageSource fuente) {
        if (e instanceof ServerPlayer j && Rescate.congelado(j)) return false;
        return jefe == null || !jefe.es(e) || jefe.permitirGolpe(fuente);
    }

    /** Lo llama el mixin de LivingEntity.hurtServer: al jefe le entra menos daño cuantos más jugadores hay. */
    public static float escalarDanoJefe(Entity e, float dano) {
        return jefe != null && jefe.es(e) ? jefe.escalarDano(dano) : dano;
    }

    public static boolean esJefe(Entity e) {
        return jefe != null && jefe.es(e);
    }

    private static void alVencer() {
        fase = Fase.VICTORIA;
        victoriaDesde = t;
        ServerLevel l = server.getLevel(GUARIDA);
        if (!botinDado) {
            botinDado = true;
            recompensar();
        }
        AdornosCasa.victoria(l);
        Rescate.quitarTodo(server);
        Ladrones.devolverTodo(server, true);
        int segundos = inicioPartida >= 0 ? (t - inicioPartida) / 20 : Integer.MAX_VALUE;
        for (ServerPlayer j : l.players()) {
            if (j.isSpectator() || !PARTICIPANTES.contains(j.getUUID())) continue;
            if (!TOCADOS.contains(j.getUUID())) Logros.dar(server, j, Logros.INTOCABLE);
            if (segundos < 240) Logros.dar(server, j, Logros.RELAMPAGO);
        }
        for (ServerPlayer j : l.players()) {
            GestorEvento.titulo(j, Component.literal("¡Victoria!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Los regalos vuelven a casa…").withStyle(ChatFormatting.WHITE));
        }
        if (inicioPartida >= 0) {
            List<String> nombres = new ArrayList<>();
            for (UUID u : PARTICIPANTES) nombres.add(Lugares.nombre(u.toString()));
            Records.registrar(server, nombres, (t - inicioPartida) / 20, dificil);
        }
    }

    private static void recompensar() {
        Map<UUID, Float> dano = jefe.dano;
        float total = (float) dano.values().stream().mapToDouble(Float::doubleValue).sum();
        if (total <= 0) return;
        // Participantes: quien le pegó y quien ayudó (campanas, rescates) aunque no pegara.
        java.util.Set<UUID> todos = new java.util.LinkedHashSet<>(dano.keySet());
        todos.addAll(jefe.campanario.aciertos.keySet());
        todos.addAll(jefe.rescates.keySet());
        todos.addAll(Rescate.RESCATES.keySet());
        todos.addAll(Ladrones.RECUPERADOS.keySet());
        List<UUID> orden = todos.stream().sorted(Comparator.comparing((UUID u) -> dano.getOrDefault(u, 0F)).reversed()).toList();
        UUID companero = null;
        int maxAyuda = 0;
        for (UUID u : orden) {
            int a = ayudas(u);
            if (a > maxAyuda) {
                maxAyuda = a;
                companero = u;
            }
        }
        DatosEvento d = DatosEvento.get();
        d.krampusGiganteDano.clear();
        d.krampusGiganteAno = PastaLandEventos.config().ahora().getYear();
        int ano = d.krampusGiganteAno;
        List<Component> tabla = new ArrayList<>();
        tabla.add(Component.literal("━━━━━━ 😈 Resumen de la pelea" + (dificil ? " ☠ MODO PESADILLA" : "") + " ━━━━━━").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        for (int i = 0; i < orden.size(); i++) {
            UUID u = orden.get(i);
            String id = u.toString();
            float mio = dano.getOrDefault(u, 0F);
            float parte = mio / total;
            int pts = Math.round(mio);
            int ayuda = ayudas(u);
            // Corona y vara solo con participación real: un 3 % del daño o haber ayudado (no vale quedarse mirando).
            boolean participo = parte >= 0.03F || ayuda > 0;
            if (pts > 0) d.krampusGiganteDano.put(id, pts);
            List<ItemStack> premio = new ArrayList<>();
            if (participo) {
                premio.addAll(List.of(new ItemStack(Items.FIREWORK_ROCKET, 16), new ItemStack(Items.GOLDEN_APPLE, 3),
                        new ItemStack(Items.EMERALD, 10), new ItemStack(Items.DIAMOND, Math.min(8, 2 + Math.round(parte * 10)))));
                premio.add(vara(ano));
                premio.add(corona(ano));
            } else {
                premio.addAll(List.of(new ItemStack(Items.FIREWORK_ROCKET, 8), new ItemStack(Items.GOLDEN_APPLE, 1), new ItemStack(Items.EMERALD, 4)));
            }
            if (i == 0) {
                premio.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
                premio.add(cuerno(ano));
            }
            if (dificil && participo) {
                premio.add(new ItemStack(Items.DIAMOND, 4));
                premio.add(new ItemStack(Items.NETHERITE_SCRAP, 2));
                premio.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
            }
            if (u.equals(companero)) {
                premio.add(new ItemStack(Items.TOTEM_OF_UNDYING));
                premio.add(new ItemStack(Items.DIAMOND, 3));
            }
            Lugares.entregar(server, id, Premios.saco("Botín del Krampus", premio));
            ServerPlayer j = server.getPlayerList().getPlayer(u);
            if (j != null) {
                if (participo) titulo(j, ano);
                Estadisticas.sumar(j, Estadisticas.KRAMPUS_GIGANTE, pts);
                BuenosMalos.ajustar(j.getUUID(), j.getGameProfile().name(), true, participo ? 8 : 2);
            }
            String medalla = i == 0 ? "🥇" : i == 1 ? "🥈" : i == 2 ? "🥉" : " " + (i + 1) + ".";
            tabla.add(Component.literal(medalla + " " + Lugares.nombre(id)).withStyle(i == 0 ? ChatFormatting.GOLD : ChatFormatting.WHITE)
                    .append(Component.literal("  ⚔ " + Math.round(parte * 100) + "%"
                            + "  ❤ " + jefe.golpesRecibidos.getOrDefault(u, 0) + " golpes"
                            + "  ☠ " + jefe.caidasJugador.getOrDefault(u, 0)
                            + "  🔔 " + jefe.campanario.aciertos.getOrDefault(u, 0)
                            + "  🤝 " + jefe.rescates.getOrDefault(u, 0)).withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(u.equals(companero) ? "  ★ Mejor compañero" : participo ? "" : "  (poca participación)")
                            .withStyle(u.equals(companero) ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY)));
        }
        DatosEvento.marcar();
        ServerLevel l = server.getLevel(GUARIDA);
        if (l != null) for (ServerPlayer j : l.players()) for (Component c : tabla) j.sendSystemMessage(c);
        StringBuilder podio = new StringBuilder();
        for (int i = 0; i < Math.min(3, orden.size()); i++) {
            float mio = dano.getOrDefault(orden.get(i), 0F);
            podio.append(i == 0 ? "🥇 " : i == 1 ? "  🥈 " : "  🥉 ").append(Lugares.nombre(orden.get(i).toString()))
                    .append(" (").append(Math.round(mio * 100 / total)).append("%)");
        }
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("😈 ¡El Krampus fue derrotado! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(podio.toString()).withStyle(ChatFormatting.WHITE)), false);
    }

    private static int ayudas(UUID u) {
        return jefe.campanario.aciertos.getOrDefault(u, 0) + 2 * jefe.rescates.getOrDefault(u, 0)
                + 2 * Rescate.RESCATES.getOrDefault(u, 0) + Ladrones.RECUPERADOS.getOrDefault(u, 0);
    }

    private static ItemStack cuerno(int ano) {
        ItemStack s = new ItemStack(Items.GOAT_HORN);
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Cuerno del Krampus")
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.DARK_RED).withBold(true)));
        s.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                Component.literal("Para quien más daño le hizo · Nochevieja " + ano).withStyle(ChatFormatting.GOLD),
                Component.literal("PastaLand").withStyle(ChatFormatting.GRAY))));
        s.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    /** Corona de cuernos del Krampus: se pone en la cabeza (modelo 3D del paquete de recursos). */
    static ItemStack corona(int ano) {
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("pastaland", "corona_krampus"));
        s.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 1);
        s.set(net.minecraft.core.component.DataComponents.EQUIPPABLE,
                net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD)
                        .setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER).setSwappable(true).build());
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Corona del Krampus")
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.DARK_RED).withBold(true)));
        s.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                Component.literal("Vencedor del Krampus " + ano).withStyle(ChatFormatting.GOLD),
                Component.literal("Póntela en la cabeza").withStyle(ChatFormatting.GRAY))));
        s.set(net.minecraft.core.component.DataComponents.RARITY, net.minecraft.world.item.Rarity.EPIC);
        return s;
    }

    /**
     * Título "😈 Vencedor del Krampus AÑO" delante del nombre (chat, lista de jugadores y encima de la cabeza).
     * Usa un equipo del marcador; si el jugador ya está en otro equipo no se toca.
     */
    static void titulo(ServerPlayer j, int ano) {
        net.minecraft.server.ServerScoreboard sb = server.getScoreboard();
        String nombre = "pl_krampus_" + ano;
        net.minecraft.world.scores.PlayerTeam eq = sb.getPlayerTeam(nombre);
        if (eq == null) {
            eq = sb.addPlayerTeam(nombre);
            eq.setPlayerPrefix(Component.literal("😈 Vencedor del Krampus " + ano + " ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        }
        net.minecraft.world.scores.PlayerTeam actual = sb.getPlayersTeam(j.getScoreboardName());
        if (actual != null && actual != eq && !actual.getName().startsWith("pl_krampus_")) return;
        sb.addPlayerToTeam(j.getScoreboardName(), eq);
    }

    private static ItemStack vara(int ano) {
        ItemStack s = new ItemStack(Items.STICK);
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Vara del Krampus")
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.RED)));
        s.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                Component.literal("Sobreviviste a la Pesadilla del Krampus · " + ano).withStyle(ChatFormatting.GRAY))));
        s.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        s.set(net.minecraft.core.component.DataComponents.RARITY, net.minecraft.world.item.Rarity.EPIC);
        return s;
    }

    // =================================================================================================
    //  Entrada desde el trono y final en paz
    // =================================================================================================

    /**
     * Mientras los jugadores llegan a la arena, el Krampus está sentado en su trono: abre los ojos, ruge, y salta
     * tan alto que se pierde en el cielo… del que cae unos segundos después (la caída de {@link Jefe}).
     */
    private static void entradaTrono(ServerLevel l, int e) {
        Vec3 tr = Escenarios.TRONO;
        if (e == 10) {
            if (entronado != null) entronado.quitar();
            entronado = Modelo.crearMovil(l, tr, 0F, 1F);
            entronado.aplicar(Animaciones.quieto(t), 0);
        }
        if (entronado == null) return;
        if (e < 100) {
            if (e % 2 == 0) entronado.aplicar(Animaciones.quieto(t), 2);
            if (e == 40) Sonidos.en(l, tr, Sonidos.RESPIRACION, 3F, 0.7F);
            if (e == 75) {
                entronado.ojosBrillantes(true, 0xFF2020);
                enGuarida(l, Component.literal("En el trono, algo abre los ojos…").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
                Sonidos.en(l, tr, Sonidos.GRUNIDO, 4F, 0.8F);
            }
        } else if (e < 150) {
            if (e % 2 == 0) entronado.aplicar(Animaciones.rugir(t, (e - 100) / 50F), 2);
            if (e == 104) {
                Sonidos.en(l, tr, Sonidos.RUGIDO, 6F, 0.85F);
                Sonidos.en(l, tr, Sonidos.CADENAS, 3F, 0.7F);
                for (ServerPlayer j : l.players()) j.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false));
            }
            if (e % 4 == 0) l.sendParticles(ParticleTypes.LARGE_SMOKE, tr.x, tr.y + 4.5, tr.z + 0.5, 6, 0.4, 0.3, 0.4, 0.02);
        } else if (e < 176) {
            float k = (e - 150) / 26F;
            Vec3 c = Escenarios.CENTRO_GUARIDA;
            Vec3 p = new Vec3(Mth.lerp(k, tr.x, c.x), tr.y + 34 * k * k + 3 * k, Mth.lerp(k, tr.z, c.z));
            if (e == 150) {
                Sonidos.en(l, tr, Sonidos.PISOTON, 5F, 0.7F);
                l.sendParticles(ParticleTypes.EXPLOSION, tr.x, tr.y + 0.5, tr.z, 3, 0.8, 0.2, 0.8, 0);
                l.sendParticles(ParticleTypes.LARGE_SMOKE, tr.x, tr.y + 0.5, tr.z, 40, 1.2, 0.3, 1.2, 0.05);
            }
            if (e % 2 == 0) {
                entronado.mover(p, 0F, 2);
                entronado.aplicar(Animaciones.salto(t, 0.3F + 0.45F * k, 0F), 2);
            }
        } else {
            entronado.quitar();
            entronado = null;
        }
    }

    private static void tickFinal() {
        int k = t - victoriaDesde;
        ServerLevel g = server.getLevel(GUARIDA);
        if (!enPaz && g != null && k >= 110 && k < 210) derrumbe(g, k - 110);
        if (!enPaz && k >= 210) irAPaz();
        tickEscombros();
        if (enPaz) tickPaz(k);
    }

    /** La guarida se viene abajo: temblores, polvo y rocas que caen (solo visuales: la arena no se rompe). */
    private static void derrumbe(ServerLevel l, int k) {
        Vec3 c = Escenarios.CENTRO_GUARIDA;
        if (k == 0) {
            for (ServerPlayer j : l.players()) {
                GestorEvento.titulo(j, Component.literal("¡La guarida se derrumba!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        Component.literal("Sin su dueño, la pesadilla se deshace…").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                j.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false));
            }
        }
        if (k % 12 == 0) {
            for (ServerPlayer j : l.players()) Sonidos.para(j, Sonidos.PISOTON, SoundSource.HOSTILE, 1.2F, 0.5F + k / 200F);
            l.playSound(null, BlockPos.containing(c), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6F, 0.4F);
        }
        var r = l.getRandom();
        if (k % 3 == 0) {
            for (int i = 0; i < 3; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = r.nextDouble() * (Escenarios.RADIO_ARENA - 2);
                Vec3 p = new Vec3(c.x + Math.cos(a) * d, Escenarios.SUELO + 16, c.z + Math.sin(a) * d);
                BlockState b = (r.nextBoolean() ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState();
                float tam = 0.5F + r.nextFloat() * 0.9F;
                Display.BlockDisplay e = Piezas.bloque(l, p, b, new Vector3f(), tam, false);
                Piezas.anadir(l, e);
                ESCOMBROS.add(new Object[]{e, t, tam});
                l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST, b), p.x, p.y, p.z, 8, 0.6, 0.2, 0.6, 0);
            }
        }
    }

    /** Las rocas del derrumbe: aparecen arriba, caen en 12 ticks y se deshacen en polvo al llegar al suelo. */
    private static void tickEscombros() {
        ESCOMBROS.removeIf(o -> {
            Display.BlockDisplay e = (Display.BlockDisplay) o[0];
            int edad = t - (int) o[1];
            float tam = (float) o[2];
            if (edad == 2) {
                e.setTransformationInterpolationDelay(0);
                e.setTransformationInterpolationDuration(12);
                e.setTransformation(new Transformation(new Matrix4f().translate(0, -15.5F, 0).rotateXYZ(0.6F, 0.3F, 0.5F)
                        .scale(tam).translate(-0.5F, -0.5F, -0.5F)));
            }
            if (edad >= 15) {
                if (e.level() instanceof ServerLevel l) {
                    Vec3 p = e.position();
                    l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, e.getBlockState()), p.x, Escenarios.SUELO + 1, p.z, 20, 0.4, 0.1, 0.4, 0.1);
                }
                Piezas.quitar(e);
                return true;
            }
            return false;
        });
    }

    /** Sitio libre en el salón, delante del árbol, para el jugador número {@code n}. */
    /** Sitios de la foto: fila de delante (z 5.5) y fila de atrás (z 6.75), del centro hacia los lados. */
    private static List<Vec3> sitiosFoto(ServerLevel l, int n) {
        List<Vec3> libres = new ArrayList<>();
        double[][] filas = {{5.5, -3.5, -2.5, -4.5, -1.5, -5.5, -0.5, -6.5}, {6.75, -3.0, -4.0, -2.0, -5.0, -1.0, -6.0}, {7.75, -3.5, -2.5, -4.5, -1.5, -5.5}};
        for (double[] f : filas) {
            for (int i = 1; i < f.length; i++) {
                BlockPos b = BlockPos.containing(f[i], 66, f[0]);
                if (l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty()) {
                    libres.add(new Vec3(f[i], 66, f[0]));
                }
            }
        }
        List<Vec3> r = new ArrayList<>();
        for (int i = 0; i < n; i++) r.add(libres.isEmpty() ? sitioSalon(l, i) : libres.get(i % libres.size()));
        return r;
    }

    /** La cámara, enfrente de las filas: lo más lejos posible sin meterse en una pared. */
    private static Vec3 camaraFoto(ServerLevel l) {
        for (double z : new double[]{1.5, 2.5, 3.5}) {
            BlockPos b = BlockPos.containing(-3.5, 67.6, z);
            if (l.getBlockState(b).getCollisionShape(l, b).isEmpty()) return new Vec3(-3.5, 67.6, z);
        }
        return new Vec3(-3.5, 67.6, 3.5);
    }

    private static Vec3 sitioSalon(ServerLevel l, int n) {
        List<Vec3> libres = new ArrayList<>();
        for (double z : new double[]{7.5, 6.5, 5.5}) {
            for (double x : new double[]{-3.5, -4.5, -2.5, -5.5, -1.5, -6.5, -0.5}) {
                BlockPos b = BlockPos.containing(x, 66, z);
                if (l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty()) {
                    libres.add(new Vec3(x, 66, z));
                }
            }
        }
        return libres.isEmpty() ? Escenarios.LLEGADA_ESFERA : libres.get(n % libres.size());
    }

    /** Todos a la casa, que ya está en paz: luces, chimenea normal, regalos devueltos y una salida dorada. */
    private static void irAPaz() {
        enPaz = true;
        ServerLevel e = server.getLevel(ESFERA), g = server.getLevel(GUARIDA);
        if (e == null || g == null) return;
        if (portalChimenea != null) portalChimenea.quitar();
        portalChimenea = null;
        quitarSusto();
        SustosCasa.quitar();
        Embrujo.quitar(server);
        restaurarChimenea();
        restaurarLuces(e);
        AdornosCasa.paz(e);
        if (portalSalida != null) portalSalida.quitar();
        portalSalida = new Portal(e, new Vec3(0.5, 65, -14.5), 180F, Blocks.GOLD_BLOCK.defaultBlockState(), HIELO, true);
        int n = 0;
        for (ServerPlayer j : new ArrayList<>(g.players())) entrarPaz(j, n++);
        for (ServerPlayer j : e.players()) Sonidos.parar(j, Sonidos.AMBIENTE);
    }

    private static void entrarPaz(ServerPlayer j, int n) {
        ServerLevel e = server.getLevel(ESFERA);
        guardarRegreso(j);
        Sonidos.parar(j, Sonidos.MUSICA);
        Sonidos.parar(j, Sonidos.AMBIENTE);
        Vec3 p = sitioSalon(e, n);
        llevar(j, e, p, 0F);
        j.removeAllEffects();
        j.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20, 0, false, false));
        GestorEvento.titulo(j, Component.literal("La nieve vuelve a ser blanca").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.literal("Los regalos volvieron a casa · ¡Feliz Año Nuevo!").withStyle(ChatFormatting.WHITE));
    }

    /** Notas de «Jingle Bells» para la cajita en paz (tonos de bloque musical, 0..24). */
    private static final int[] VILLANCICO = {10, 10, 10, -1, 10, 10, 10, -1, 10, 13, 6, 8, 10, -1, -1, 11, 11, 11, 11, 11, 10, 10, 10, 10, 8, 8, 10, 8, -1, 13};

    private static void tickPaz(int k) {
        ServerLevel e = server.getLevel(ESFERA);
        if (e == null) return;
        AdornosCasa.tick(t);
        int desde = k - 220;
        // La cajita toca un villancico alegre.
        if (desde >= 0 && desde % 5 == 0 && desde / 5 < VILLANCICO.length) {
            int nota = VILLANCICO[desde / 5];
            if (nota >= 0) {
                float tono = (float) Math.pow(2, (nota - 12) / 12.0);
                Vec3 c = Escenarios.CAJITA;
                e.playSound(null, BlockPos.containing(c), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.RECORDS, 1.6F, tono);
                e.playSound(null, BlockPos.containing(c), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.RECORDS, 0.6F, tono);
                e.sendParticles(ParticleTypes.NOTE, c.x, c.y + 0.5, c.z, 1, 0.2, 0.1, 0.2, nota / 24.0);
            }
        }
        // Fuegos artificiales sobre la casa (por la ventana se ven).
        if (desde >= 0 && desde < 20 * 40 && desde % 14 == 0) {
            var r = e.getRandom();
            double x = -12 + r.nextDouble() * 24, z = -14 + r.nextDouble() * 28, y = 80 + r.nextDouble() * 6;
            e.sendParticles(ParticleTypes.FIREWORK, x, y, z, 40, 0.2, 0.2, 0.2, 0.25);
            e.sendParticles(POLVO[r.nextInt(4)], x, y, z, 30, 1.2, 1.2, 1.2, 0);
            e.playSound(null, BlockPos.containing(x, y, z), r.nextBoolean() ? SoundEvents.FIREWORK_ROCKET_BLAST : SoundEvents.FIREWORK_ROCKET_LARGE_BLAST,
                    SoundSource.AMBIENT, 3F, 0.9F + r.nextFloat() * 0.2F);
        }
        // Foto de grupo delante del árbol.
        if (desde == 200) {
            int n = 0;
            List<ServerPlayer> todos = new ArrayList<>(e.players());
            todos.removeIf(ServerPlayer::isSpectator);
            // Dos filas delante del árbol, todos mirando a la misma cámara.
            List<Vec3> sitios = sitiosFoto(e, todos.size());
            for (ServerPlayer j : todos) {
                Vec3 p = sitios.get(n++);
                llevar(j, e, p, 180F);
                j.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 10, false, false));
                j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                        "📸 ¡Foto de grupo delante del árbol! Pulsá F1 para quitar la interfaz y F2 para sacarla.").withStyle(ChatFormatting.AQUA)));
            }
            Llegada.foto(e, camaraFoto(e), 0F, 9F, todos, 105);
        }
        if (desde >= 220 && desde <= 280 && (desde - 220) % 20 == 0) {
            int cuenta = 3 - (desde - 220) / 20;
            for (ServerPlayer j : e.players()) {
                if (cuenta > 0) {
                    GestorEvento.titulo(j, Component.literal(String.valueOf(cuenta)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), Component.empty());
                    Premios.sonar(j, SoundEvents.NOTE_BLOCK_HAT.value(), 1F, 1F);
                } else {
                    GestorEvento.titulo(j, Component.literal("📸 ¡Clic!").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD),
                            Component.literal("Gracias por salvar la Navidad").withStyle(ChatFormatting.GRAY));
                    Premios.sonar(j, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1F, 1.2F);
                    e.sendParticles(ParticleTypes.END_ROD, j.getX(), j.getY() + 1.2, j.getZ(), 15, 0.6, 0.6, 0.6, 0.05);
                }
            }
        }
        if (desde == 320) {
            for (ServerPlayer j : e.players()) {
                j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                        "Cuando queráis, salid por la puerta: el portal dorado del camino os lleva a casa.").withStyle(ChatFormatting.GOLD)));
            }
        }
    }

    private static void quitarFinal() {
        Furia.restaurar(server);
        if (entronado != null) entronado.quitar();
        entronado = null;
        ESCOMBROS.forEach(o -> Piezas.quitar((Entity) o[0]));
        ESCOMBROS.clear();
        enPaz = false;
    }

    // =================================================================================================
    //  Utilidades
    // =================================================================================================

    private static void avisarTodos(Component c) {
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(c), false);
    }

    private static void enCasa(Component c) {
        ServerLevel l = server.getLevel(ESFERA);
        if (l != null) for (ServerPlayer j : l.players()) j.sendSystemMessage(GestorEvento.prefijo().append(c));
    }

    private static void enGuarida(ServerLevel l, Component c) {
        for (ServerPlayer j : l.players()) j.sendSystemMessage(GestorEvento.prefijo().append(c));
    }

    /** Para el OP: pasa a la siguiente etapa (por si algo se atasca o para probar). */
    public static String saltar(MinecraftServer srv) {
        server = srv;
        switch (fase) {
            case NADA -> {
                return "La pesadilla no está en marcha.";
            }
            case CONSTRUYENDO -> {
                return "Todavía se están construyendo los escenarios.";
            }
            case CASA -> {
                ServerLevel l = srv.getLevel(ESFERA);
                if (!casaPresentada) {
                    casaPresentada = true;
                    crearCasa();
                }
                if (ronda < 0 && campanasHalladas() < 4 && !l.players().isEmpty()) {
                    // De una en una, como si la cogiera alguien (con su susto, su página del diario y, con la
                    // cuarta, la persecución).
                    for (int i = 0; i < 4; i++) {
                        if (CAMPANA_HALLADA[i]) continue;
                        encontrar(l.players().get(0), i);
                        return "Campana " + (i + 1) + " encontrada (" + campanasHalladas() + "/4).";
                    }
                }
                if (ronda < 0 && SustosCasa.persiguiendo()) {
                    SustosCasa.quitarPersecucion();
                    esperaRonda = t + 20;
                    return "Persecución terminada: empieza la cajita de música.";
                }
                if (ronda < 0 && campanasHalladas() < 4) {
                    for (int i = 0; i < 4; i++) {
                        if (CAMPANA_HALLADA[i]) continue;
                        CAMPANA_HALLADA[i] = true;
                        Plano.cambio();
                        if (CAMPANA_VISTA[i] != null) Piezas.quitar(CAMPANA_VISTA[i]);
                        if (CAMPANA_INT[i] != null) Piezas.quitar(CAMPANA_INT[i]);
                        CAMPANA_VISTA[i] = null;
                        CAMPANA_INT[i] = null;
                    }
                    actualizarArbol();
                    esperaRonda = t + 40;
                    return "Campanas encontradas: empieza la cajita de música.";
                }
                if (portalChimenea == null) {
                    SustosCasa.quitarPersecucion();
                    Acertijos.quitar();
                    ronda = 3;
                    tocando = -1;
                    esperaRonda = -1;
                    resolverCasa(l);
                    return "Puzzle resuelto: la chimenea es un portal.";
                }
                for (ServerPlayer j : new ArrayList<>(l.players())) entrarGuarida(j);
                return "Todos a la guarida.";
            }
            case PELEA -> {
                if (jefe == null) {
                    arenaDesde = t - 199;
                    return "El Krampus cae ya.";
                }
                return "La pelea ya empezó.";
            }
            default -> {
                return "Ya terminó.";
            }
        }
    }

    // ---- Vista del modelo para probar animaciones -------------------------------------------------

    private static Modelo prueba;
    private static int pruebaT;

    /** Pone el Krampus delante del OP y le hace todas las animaciones seguidas (una vuelta, unos 25 s). */
    public static void verModelo(ServerPlayer op) {
        if (prueba != null) prueba.quitar();
        Vec3 p = op.position().add(Vec3.directionFromRotation(0, op.getYRot()).scale(7));
        prueba = Modelo.crear((ServerLevel) op.level(), p, op.getYRot() + 180F, 1F, null);
        pruebaT = 0;
    }

    public static void tickPrueba() {
        if (prueba == null) return;
        int k = pruebaT++;
        Modelo.Pose p;
        if (k < 60) p = Animaciones.quieto(k);
        else if (k < 140) p = Animaciones.caminar(k, 1.3F);
        else if (k < 190) p = Animaciones.rugir(k, (k - 140) / 50F);
        else if (k < 230) p = Animaciones.zarpazo(k, (k - 190) / 40F);
        else if (k < 270) p = Animaciones.latigazo(k, (k - 230) / 40F);
        else if (k < 320) p = Animaciones.salto(k, (k - 270) / 50F, 7F);
        else if (k < 350) p = Animaciones.cayendo(k, 0F);
        else if (k < 400) p = Animaciones.aterrizaje(k, (k - 350) / 50F);
        else if (k < 440) p = Animaciones.acechar(k);
        else if (k < 520) p = Animaciones.morir(k, Math.min(1F, (k - 440) / 70F));
        else {
            prueba.quitar();
            prueba = null;
            return;
        }
        if (k % 2 == 0) prueba.aplicar(p, 2);
    }

    /** Lista de participantes (para el estado). */
    public static Set<UUID> participantes() {
        return new HashSet<>(PARTICIPANTES);
    }

    // =================================================================================================
    //  Portal
    // =================================================================================================

    /** Un portal: marco de bloques (opcional), la "lámina" de portal y partículas. Detecta a quien lo cruza. */
    private static final class Portal {
        private final ServerLevel level;
        private final Vec3 centro;
        private final float yaw;
        private final List<Entity> partes = new ArrayList<>();
        private final ParticleOptions particula;
        private final AABB caja;
        private final Set<UUID> recientes = new HashSet<>();
        private final java.util.Map<UUID, Integer> desde = new java.util.HashMap<>();

        Portal(ServerLevel level, Vec3 centro, float yaw, BlockState marco, ParticleOptions particula, boolean grande) {
            this.level = level;
            this.centro = centro;
            this.yaw = yaw;
            this.particula = particula;
            float ancho = grande ? 3F : 2.6F, alto = grande ? 4F : 2F;
            Quaternionf q = new Quaternionf().rotationY(-yaw * Mth.DEG_TO_RAD);
            Vec3 base = centro;
            // Lámina del portal (bloque de portal del Nether, estirado y girado).
            Display.BlockDisplay lamina = Piezas.bloque(level, base,
                    Blocks.NETHER_PORTAL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X),
                    new Vector3f(0, alto / 2, 0), new Vector3f(ancho, alto, 1F), q, true);
            lamina.setViewRange(3F);
            partes.add(lamina);
            if (marco != null) {
                Vector3f der = new Vector3f(-Mth.cos(yaw * Mth.DEG_TO_RAD), 0, -Mth.sin(yaw * Mth.DEG_TO_RAD));
                for (float k = -ancho / 2 - 0.5F; k <= ancho / 2 + 0.51F; k += 1F) {
                    partes.add(Piezas.bloque(level, base, marco, new Vector3f(der).mul(k).add(0, -0.5F, 0), new Vector3f(1F), q, false));
                    partes.add(Piezas.bloque(level, base, marco, new Vector3f(der).mul(k).add(0, alto + 0.5F, 0), new Vector3f(1F), q, false));
                }
                for (float y = 0.5F; y < alto; y += 1F) {
                    for (int s : new int[]{-1, 1}) {
                        partes.add(Piezas.bloque(level, base, marco, new Vector3f(der).mul(s * (ancho / 2 + 0.5F)).add(0, y, 0), new Vector3f(1F), q, false));
                    }
                }
                if (grande && marco.is(Blocks.POLISHED_BLACKSTONE_BRICKS)) decorarKrampus(base, der, q, ancho, alto); // solo el de entrada
                else for (int s : new int[]{-1, 1}) {
                    partes.add(Piezas.bloque(level, base, Blocks.SOUL_LANTERN.defaultBlockState(),
                            new Vector3f(der).mul(s * (ancho / 2 + 0.5F)).add(0, alto + 1.3F, 0), new Vector3f(0.8F), q, true));
                }
            }
            for (Entity e : partes) {
                if (e instanceof Display d) d.setViewRange(3F);
                Piezas.anadir(level, e);
            }
            // Zona de detección: un bloque de grosor en el plano del portal.
            Vec3 der = new Vec3(-Mth.cos(yaw * Mth.DEG_TO_RAD), 0, -Mth.sin(yaw * Mth.DEG_TO_RAD));
            Vec3 a = centro.add(der.scale(ancho / 2)), b = centro.add(der.scale(-ancho / 2));
            caja = new AABB(Math.min(a.x, b.x), centro.y, Math.min(a.z, b.z), Math.max(a.x, b.x), centro.y + alto, Math.max(a.z, b.z)).inflate(0.45, 0, 0.45);
        }

        /** Velas encendidas del portal de entrada (para la llamita, que un bloque de exhibición no tiene). */
        private final List<Vec3> llamas = new ArrayList<>();

        /**
         * El portal de entrada con la marca del Krampus: marco de hielo y piedra negra, cuernos enormes encima,
         * cadenas colgando, velas rojas en el suelo y nieve negra (ceniza) cayendo alrededor.
         */
        private void decorarKrampus(Vec3 base, Vector3f der, Quaternionf q, float ancho, float alto) {
            Vector3f frente = new Vector3f(der).cross(0, 1, 0).normalize(); // perpendicular al portal
            float lado = ancho / 2 + 0.5F;
            // Escalón de piedra delante y detrás, más ancho que el marco.
            for (int c : new int[]{-1, 1}) {
                bloque(Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState(), new Vector3f(frente).mul(c * 1.0F).add(0, -0.25F, 0),
                        new Vector3f(ancho + 3F, 0.5F, 1F), q);
            }
            for (int s : new int[]{-1, 1}) {
                // Columnas de basalto pulido por fuera del marco, con basa y capitel tallado.
                Vector3f col = new Vector3f(der).mul(s * (lado + 1F));
                bloque(Blocks.POLISHED_BLACKSTONE.defaultBlockState(), new Vector3f(col).add(0, -0.5F, 0), new Vector3f(1.2F, 1F, 1.2F), q);
                for (float y = 0.5F; y < alto + 1; y += 1F) bloque(Blocks.POLISHED_BASALT.defaultBlockState(), new Vector3f(col).add(0, y, 0), new Vector3f(0.8F, 1F, 0.8F), q);
                bloque(Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(), new Vector3f(col).add(0, alto + 1.5F, 0), new Vector3f(1.1F), q);
                bloque(Blocks.WITHER_SKELETON_SKULL.defaultBlockState(), new Vector3f(col).add(0, alto + 2.3F, 0), new Vector3f(0.7F), q);
                // Oro manchado en el marco y piedra agrietada.
                bloque(Blocks.GILDED_BLACKSTONE.defaultBlockState(), new Vector3f(der).mul(s * lado).add(0, 1.5F, 0), new Vector3f(1.02F), q);
                bloque(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), new Vector3f(der).mul(s * lado).add(0, 3.5F, 0), new Vector3f(1.02F), q);
                // Arco apuntado sobre el dintel.
                BlockState esc = Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, s > 0 ? Direction.EAST : Direction.WEST);
                bloque(esc, new Vector3f(der).mul(s * 1.5F).add(0, alto + 1.5F, 0), new Vector3f(1F), q);
                bloque(esc, new Vector3f(der).mul(s * (lado + 1F)).add(0, alto + 0.5F, 0), new Vector3f(1F), q);
                // Faroles de almas colgando dentro del arco.
                Display.BlockDisplay farol = bloque(Blocks.SOUL_LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true),
                        new Vector3f(der).mul(s * 1.0F).add(0, alto - 0.45F, 0), new Vector3f(0.7F), q);
                farol.setBrightnessOverride(new net.minecraft.util.Brightness(15, 15));
                // Cadenas que cuelgan delante y detrás del marco, a los lados de la lámina.
                for (int c : new int[]{-1, 1}) {
                    for (float y = alto - 0.3F; y > alto - 2.6F; y -= 1F) {
                        bloque(Blocks.IRON_CHAIN.defaultBlockState(),
                                new Vector3f(der).mul(s * (ancho / 2 - 0.35F)).add(new Vector3f(frente).mul(c * 0.62F)).add(0, y, 0), new Vector3f(0.8F, 1F, 0.8F), q);
                    }
                }
                // Velas rojas en el escalón, delante y detrás.
                for (int c : new int[]{-1, 1}) {
                    for (int k = 0; k < 2; k++) {
                        Vector3f v = new Vector3f(der).mul(s * (ancho / 2 + 0.2F - k * 0.9F)).add(new Vector3f(frente).mul(c * (1.4F + k * 0.4F)));
                        partes.add(Piezas.bloque(level, base, Obra.velas(Blocks.RED_CANDLE, 2 + k), v.add(0, -0.05F, 0), new Vector3f(1F), q, true));
                        llamas.add(base.add(v.x, 0.55, v.z));
                    }
                }
            }
            // Clave del arco.
            bloque(Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(), new Vector3f(0, alto + 1.5F, 0), new Vector3f(1F), q);
            // Cuernos del Krampus encima (modelo 3D de la corona, a lo grande)...
            Quaternionf giro = new Quaternionf().rotationY((float) Math.PI - yaw * Mth.DEG_TO_RAD);
            partes.add(Piezas.modelo(level, base, "corona_krampus", new Vector3f(0, alto - 0.2F, 0), giro, 4.5F, true));
            // ...y para quien no tiene el paquete, cuernos de hueso hechos con bloques.
            for (int s : new int[]{-1, 1}) {
                float[][] curva = {{0.9F, 0.9F}, {1.5F, 1.6F}, {2.3F, 2.1F}, {3.2F, 2.2F}, {3.9F, 1.7F}};
                for (int k = 0; k < curva.length; k++) {
                    float tam = 0.75F - k * 0.1F;
                    Display.BlockDisplay h = Piezas.bloque(level, base, Blocks.BONE_BLOCK.defaultBlockState(),
                            new Vector3f(der).mul(s * curva[k][0]).add(0, alto + 0.5F + curva[k][1], 0), new Vector3f(tam), q, false);
                    partes.add(Piezas.sinPaquete(h));
                }
            }
        }

        private Display.BlockDisplay bloque(BlockState b, Vector3f off, Vector3f tam, Quaternionf q) {
            Display.BlockDisplay d = Piezas.bloque(level, centro, b, off, tam, q, false);
            partes.add(d);
            return d;
        }

        void tick(int t) {
            if (!llamas.isEmpty() && t % 8 == 0) {
                for (Vec3 l : llamas) level.sendParticles(ParticleTypes.SMALL_FLAME, l.x, l.y, l.z, 1, 0.05, 0.02, 0.05, 0.002);
                // Nieve negra: ceniza que cae alrededor del portal.
                level.sendParticles(ParticleTypes.ASH, centro.x, centro.y + 4, centro.z, 40, 5, 2.5, 5, 0);
                level.sendParticles(NIEVE_NEGRA, centro.x, centro.y + 3, centro.z, 10, 4.5, 2.5, 4.5, 0);
            }
            if (t % 4 == 0) {
                level.sendParticles(particula, centro.x, centro.y + 1.5, centro.z, 6, 0.8, 1.2, 0.8, 0);
                level.sendParticles(ParticleTypes.PORTAL, centro.x, centro.y + 1.5, centro.z, 6, 0.6, 1, 0.6, 0.4);
            }
            if (t % 60 == 0) level.playSound(null, BlockPos.containing(centro), SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 0.6F, 0.6F);
        }

        /** Jugadores que han entrado en el portal (un par de ticks dentro, para que al cruzarlo andando también cuente). */
        List<ServerPlayer> dentro() {
            List<ServerPlayer> l = new ArrayList<>();
            for (ServerPlayer j : level.players()) {
                if (j.isSpectator() || !j.getBoundingBox().intersects(caja)) {
                    desde.remove(j.getUUID());
                    continue;
                }
                int n = desde.merge(j.getUUID(), 1, Integer::sum);
                if (n == 1) level.playSound(null, j.blockPosition(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.3F, 1.4F);
                if (n >= 2) {
                    desde.remove(j.getUUID());
                    l.add(j);
                }
            }
            return l;
        }

        void quitar() {
            partes.forEach(Piezas::quitar);
            partes.clear();
        }
    }
}

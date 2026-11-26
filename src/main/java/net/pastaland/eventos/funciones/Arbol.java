package net.pastaland.eventos.funciones;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Month;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Árbol de Navidad comunitario: un OP elige un árbol; los jugadores le donan objetos con clic derecho
 * en sus hojas o su tronco y, cuantas más donaciones, más adornos tiene. En Nochebuena reparte todo lo donado
 * (mezclado) entre todos los jugadores del evento, más un regalo para cada uno.
 */
public final class Arbol {

    private static final int MAX_ADORNOS = 70;
    private static final BlockState[] BOLAS = {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(),
            Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState(), Blocks.MAGENTA_CONCRETE.defaultBlockState(),
            Blocks.YELLOW_CONCRETE.defaultBlockState(), Blocks.WHITE_CONCRETE.defaultBlockState(), Blocks.ORANGE_CONCRETE.defaultBlockState()};

    private static final List<Display> ADORNOS = new ArrayList<>();
    private static Display.TextDisplay cartel;
    private static Interaction caja;
    private static int alturaActual = 8;
    private static int adornosPuestos = -1;

    private Arbol() {
    }

    private static boolean activo() {
        return GestorEvento.activo() && PastaLandEventos.config().arbolComunitario;
    }

    /**
     * Elige el árbol: busca el tronco más cercano al OP (a 3 bloques o menos) y toma como base su bloque más
     * bajo. Devuelve un mensaje de error, o null si todo fue bien.
     */
    public static String colocar(ServerPlayer op) {
        ServerLevel level = (ServerLevel) op.level();
        BlockPos pie = op.blockPosition();
        BlockPos mejor = null;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -2; dy <= 3; dy++) {
                    BlockPos p = pie.offset(dx, dy, dz);
                    if (!level.getBlockState(p).is(BlockTags.LOGS)) continue;
                    if (mejor == null || p.distSqr(pie) < mejor.distSqr(pie)) mejor = p;
                }
            }
        }
        if (mejor == null) {
            return "No encuentro ningún tronco a tu lado. Ponte pegado al tronco del árbol y vuelve a usar el comando.";
        }
        while (level.getBlockState(mejor.below()).is(BlockTags.LOGS)) mejor = mejor.below();
        quitar();
        DatosEvento.get().arbol = new DatosEvento.Posicion(level.dimension().identifier().toString(), mejor.getX(), mejor.getY(), mejor.getZ());
        DatosEvento.marcar();
        return null;
    }

    public static void borrar() {
        quitar();
        DatosEvento.get().arbol = null;
        DatosEvento.marcar();
    }

    private static ServerLevel nivel(MinecraftServer server) {
        DatosEvento.Posicion a = DatosEvento.get().arbol;
        if (a == null) return null;
        for (ServerLevel l : server.getAllLevels()) {
            if (l.dimension().identifier().toString().equals(a.dimension())) return l;
        }
        return null;
    }

    public static void alTick(MinecraftServer server, int tick) {
        repartoAutomatico(server);
        DatosEvento.Posicion a = DatosEvento.get().arbol;
        ServerLevel level = nivel(server);
        if (!activo() || a == null || level == null) {
            quitar();
            return;
        }
        Vec3 base = new Vec3(a.x() + 0.5, a.y(), a.z() + 0.5);
        boolean cerca = level.players().stream().anyMatch(j -> j.position().distanceToSqr(base) < 80 * 80);
        if (!cerca || !level.isLoaded(BlockPos.containing(base))) {
            quitar();
            return;
        }
        int donaciones = DatosEvento.get().donaciones.size();
        int queridos = Math.min(MAX_ADORNOS, 8 + donaciones * 2);
        if (cartel == null || adornosPuestos != queridos) construir(level, base, queridos, donaciones);
        if (tick % 20 == 0) {
            long hora = level.getDayTime() % 24000;
            boolean noche = hora >= 12500 && hora < 23500;
            int seg = tick / 20;
            for (int i = 0; i < ADORNOS.size(); i++) {
                boolean on = !noche || ((i + seg) % 3 != 0);
                ADORNOS.get(i).setBrightnessOverride(on && noche ? new Brightness(15, 15) : null);
            }
            level.sendParticles(ParticleTypes.END_ROD, base.x, base.y + alturaActual + 1.4, base.z, 2, 0.3, 0.3, 0.3, 0.01);
        }
    }

    /** Altura de la copa: el bloque de hojas o tronco más alto sobre la base. */
    private static int alturaArbol(ServerLevel level, BlockPos base) {
        int alto = 0;
        for (int y = 0; y < 40; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockState b = level.getBlockState(base.offset(dx, y, dz));
                    if (b.is(BlockTags.LEAVES) || b.is(BlockTags.LOGS)) alto = y;
                }
            }
        }
        return Math.max(alto, 3);
    }

    private static void construir(ServerLevel level, Vec3 base, int n, int donaciones) {
        quitar();
        BlockPos pie = BlockPos.containing(base);
        int alto = alturaArbol(level, pie);
        // Cada adorno cuelga de una cara de hoja que da al aire: así sigue la forma real del árbol (sea del
        // tamaño que sea) y nunca queda escondido entre las hojas. El orden es fijo para cada árbol.
        List<Vector3f> huecos = new ArrayList<>();
        Direction[] lados = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (int dy = 1; dy <= alto; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    BlockPos hoja = pie.offset(dx, dy, dz);
                    if (!level.getBlockState(hoja).is(BlockTags.LEAVES)) continue;
                    for (Direction d : lados) {
                        BlockState delante = level.getBlockState(hoja.relative(d));
                        // Solo caras que miran hacia fuera del tronco.
                        if ((!delante.isAir() && !delante.is(Blocks.SNOW)) || d.getStepX() * dx + d.getStepZ() * dz <= 0) continue;
                        huecos.add(new Vector3f((float) (hoja.getX() + 0.5 + d.getStepX() * 0.62 - base.x),
                                (float) (hoja.getY() + 0.32 - base.y), (float) (hoja.getZ() + 0.5 + d.getStepZ() * 0.62 - base.z)));
                    }
                }
            }
        }
        Collections.shuffle(huecos, new java.util.Random(pie.asLong()));
        List<Vector3f> elegidos = new ArrayList<>();
        for (Vector3f h : huecos) {
            if (elegidos.size() >= n) break;
            if (elegidos.stream().anyMatch(e -> e.distanceSquared(h) < 1.3F)) continue;
            elegidos.add(h);
        }
        for (Vector3f h : elegidos) {
            BlockState b = BOLAS[ADORNOS.size() % BOLAS.length];
            ADORNOS.add(Piezas.bloque(level, base, b, h, 0.34F, false));
        }
        // Estrella en la punta (más grande cuantas más donaciones).
        float est = donaciones >= 20 ? 0.75F : 0.5F;
        Quaternionf giro = new Quaternionf().rotationXYZ(0.62F, 0.0F, 0.785F);
        ADORNOS.add(Piezas.bloque(level, base, Blocks.GOLD_BLOCK.defaultBlockState(), new Vector3f(0F, alto + 1.3F, 0F),
                new Vector3f(est), giro, true));
        for (Display d : ADORNOS) Piezas.anadir(level, d);
        cartel = Piezas.texto(level, base.add(0, alto + 2.6, 0), Component.literal("🎄 Árbol de PastaLand 🎄\n").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Clic derecho en el tronco con un objeto para donarlo\n").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(donaciones + " donaciones · se reparte en Nochebuena").withStyle(ChatFormatting.GRAY)));
        Piezas.anadir(level, cartel);
        // Zona de clic invisible alrededor de la parte baja del tronco. Sirve para donar aunque el árbol
        // esté dentro de la protección del spawn (allí los jugadores sin OP no pueden usar bloques).
        boolean grueso = level.getBlockState(pie.offset(1, 0, 0)).is(BlockTags.LOGS)
                && level.getBlockState(pie.offset(0, 0, 1)).is(BlockTags.LOGS);
        Vec3 centro = grueso ? base.add(0.5, 0, 0.5) : base;
        caja = Piezas.interaccion(level, centro, grueso ? 2.3F : 1.3F, Math.min(3F, alto));
        Piezas.anadir(level, caja);
        alturaActual = alto;
        adornosPuestos = n;
    }

    private static void quitar() {
        ADORNOS.forEach(Piezas::quitar);
        ADORNOS.clear();
        if (cartel != null) Piezas.quitar(cartel);
        if (caja != null) Piezas.quitar(caja);
        cartel = null;
        caja = null;
        adornosPuestos = -1;
    }

    /** ¿Es este bloque (hoja o tronco) parte del árbol comunitario? */
    private static boolean esDelArbol(ServerLevel level, BlockPos pos) {
        DatosEvento.Posicion a = DatosEvento.get().arbol;
        if (a == null || cartel == null || !level.dimension().identifier().toString().equals(a.dimension())) return false;
        BlockState b = level.getBlockState(pos);
        if (!b.is(BlockTags.LEAVES) && !b.is(BlockTags.LOGS)) return false;
        int dx = pos.getX() - a.x(), dz = pos.getZ() - a.z(), dy = pos.getY() - a.y();
        return dx * dx + dz * dz <= 36 && dy >= -1 && dy <= alturaActual + 1;
    }

    /** Clic derecho en una hoja o en el tronco del árbol: dona lo que lleva en la mano. */
    public static boolean alUsarBloque(ServerPlayer j, BlockPos pos, InteractionHand mano) {
        if (!activo() || !(j.level() instanceof ServerLevel level) || !esDelArbol(level, pos)) return false;
        if (mano == InteractionHand.MAIN_HAND) donar(j, level, pos);
        return true;
    }

    /** Clic en la zona invisible del tronco. */
    public static boolean alInteractuar(ServerPlayer j, Entity e, InteractionHand mano) {
        if (caja == null || e != caja || !activo()) return false;
        if (mano == InteractionHand.MAIN_HAND) donar(j, (ServerLevel) j.level(), caja.blockPosition().above());
        return true;
    }

    private static void donar(ServerPlayer j, ServerLevel level, BlockPos pos) {
        ItemStack enMano = j.getMainHandItem();
        if (enMano.isEmpty()) {
            j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                    "🎄 Ten un objeto en la mano y haz clic derecho en el tronco para donarlo.").withStyle(ChatFormatting.YELLOW)));
            return;
        }
        ItemStack donado = enMano.copy();
        enMano.setCount(0);
        DatosEvento d = DatosEvento.get();
        d.donaciones.add(aJson(level.getServer(), donado));
        String id = j.getUUID().toString();
        d.nombres.put(id, j.getGameProfile().name());
        DatosEvento.sumar(d.donacionesPorJugador, id, 1);
        d.participantes.add(id);
        BuenosMalos.alDonar(j);
        Vec3 p = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.x, p.y, p.z, 25, 1.0, 1.0, 1.0, 0.0);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1.3F);
        level.getServer().getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎄 " + j.getGameProfile().name() + " ha donado ").withStyle(ChatFormatting.GREEN))
                .append(Calendario.describir(List.of(donado)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" al árbol (" + d.donaciones.size() + " en total)").withStyle(ChatFormatting.GREEN)), false);
        adornosPuestos = -2; // fuerza a rehacer los adornos con el nuevo total
    }

    // ---- Reparto de Nochebuena -----------------------------------------------------------

    private static void repartoAutomatico(MinecraftServer server) {
        if (!PastaLandEventos.config().arbolComunitario || DatosEvento.get().arbol == null) return;
        ZonedDateTime ahora = PastaLandEventos.config().ahora();
        if (ahora.getMonth() == Month.DECEMBER && ahora.getDayOfMonth() == 24
                && ahora.getHour() >= PastaLandEventos.config().arbolHoraReparto
                && DatosEvento.get().ultimoRepartoArbol != ahora.getYear()) {
            repartir(server);
        }
    }

    public static void repartir(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        d.ultimoRepartoArbol = PastaLandEventos.config().ahora().getYear();
        for (ServerPlayer j : server.getPlayerList().getPlayers()) d.participantes.add(j.getUUID().toString());
        List<String> destinatarios = new ArrayList<>(d.participantes);
        if (destinatarios.isEmpty()) return;
        List<String> objetos = new ArrayList<>(d.donaciones);
        Collections.shuffle(objetos);
        Collections.shuffle(destinatarios);
        for (int i = 0; i < objetos.size(); i++) {
            d.pendientes.computeIfAbsent(destinatarios.get(i % destinatarios.size()), k -> new ArrayList<>()).add(objetos.get(i));
        }
        for (String id : destinatarios) {
            ItemStack saco = Premios.saco("Regalo del Árbol de PastaLand",
                    Premios.contenidoRegalo(net.minecraft.util.RandomSource.create()));
            d.pendientes.computeIfAbsent(id, k -> new ArrayList<>()).add(aJson(server, saco));
        }
        d.donaciones.clear();
        DatosEvento.marcar();
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎄 ¡Es Nochebuena! El Árbol de PastaLand reparte " + objetos.size()
                        + " regalos donados y un regalo extra para cada uno.").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)), false);
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            entregarPendientes(j);
            GestorEvento.titulo(j, Component.literal("🎄 ¡Feliz Nochebuena!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("El árbol te ha dejado regalos").withStyle(ChatFormatting.WHITE));
        }
        adornosPuestos = -2;
    }

    /** Entrega lo que tenga pendiente (al conectarse o en el reparto). */
    public static void entregarPendientes(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        d.participantes.add(j.getUUID().toString());
        d.nombres.put(j.getUUID().toString(), j.getGameProfile().name());
        List<String> lista = d.pendientes.remove(j.getUUID().toString());
        DatosEvento.marcar();
        if (lista == null || lista.isEmpty()) return;
        for (String json : lista) deJson(j.level().getServer(), json).ifPresent(s -> Premios.dar(j, s));
        j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                "🎁 Has recibido " + lista.size() + " regalo(s) del Árbol de PastaLand.").withStyle(ChatFormatting.GOLD)));
    }

    private static String aJson(MinecraftServer server, ItemStack s) {
        RegistryOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return ItemStack.CODEC.encodeStart(ops, s).result().map(JsonElement::toString).orElse("{}");
    }

    private static Optional<ItemStack> deJson(MinecraftServer server, String json) {
        try {
            RegistryOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            return ItemStack.CODEC.parse(ops, JsonParser.parseString(json)).result();
        } catch (RuntimeException e) {
            PastaLandEventos.LOGGER.warn("Regalo del árbol ilegible: {}", json);
            return Optional.empty();
        }
    }

    public static int donaciones() {
        return DatosEvento.get().donaciones.size();
    }
}

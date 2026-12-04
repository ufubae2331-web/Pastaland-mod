package net.pastaland.eventos.funciones;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Brightness;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.evento.GorrosNavidad;
import net.pastaland.eventos.evento.PapaNoel;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Month;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Árbol de Navidad comunitario.
 * <ul>
 *   <li>Un OP elige un árbol; los jugadores donan objetos con clic derecho en el tronco o las hojas.
 *       El primer clic pide confirmación; agachado se dona solo 1. Con la mano vacía se ve lo donado.</li>
 *   <li>Cuantas más donaciones, más adornos y más regalos bajo el árbol. Hay tres metas comunitarias
 *       (10, 25 y 50 donaciones) que desbloquean fuegos al anochecer, nieve dorada y un regalo extra.</li>
 *   <li>La ceremonia de reparto la lanza un OP cuando quiera, o se hace sola en Nochebuena: cuenta atrás,
 *       Papá Noel baja junto al árbol, fuegos artificiales y reparto justo (quien más dona, más recibe).</li>
 *   <li>Villancicos de fondo cerca del árbol para quien tiene el paquete de recursos.</li>
 * </ul>
 */
public final class Arbol {

    private static final int MAX_ADORNOS = 70;
    private static final int[] METAS = {10, 25, 50};
    private static final int CONFIRMACION_TICKS = 20 * 6;
    private static final BlockState[] BOLAS = {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(),
            Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState(), Blocks.MAGENTA_CONCRETE.defaultBlockState(),
            Blocks.YELLOW_CONCRETE.defaultBlockState(), Blocks.WHITE_CONCRETE.defaultBlockState(), Blocks.ORANGE_CONCRETE.defaultBlockState()};
    private static final BlockState[][] PAQUETES = {
            {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState()},
            {Blocks.GREEN_CONCRETE.defaultBlockState(), Blocks.RED_WOOL.defaultBlockState()},
            {Blocks.BLUE_CONCRETE.defaultBlockState(), Blocks.WHITE_WOOL.defaultBlockState()},
            {Blocks.WHITE_CONCRETE.defaultBlockState(), Blocks.RED_CONCRETE.defaultBlockState()},
            {Blocks.PURPLE_CONCRETE.defaultBlockState(), Blocks.YELLOW_WOOL.defaultBlockState()}};
    private static final DustParticleOptions NIEVE_DORADA = new DustParticleOptions(0xFFD34A, 1.0F);
    /** Villancicos de fondo y su duración en segundos (ver tools/generar_villancicos.py). */
    public static final int[] DURACION_VILLANCICOS = {44, 38, 41, 81};

    private static final List<Display> ADORNOS = new ArrayList<>();
    private static Display.ItemDisplay estrella;
    private static float estrellaTam;
    private static Display.TextDisplay cartel;
    private static Interaction caja;
    private static int alturaActual = 8;
    private static int adornosPuestos = -1;
    private static long ultimoDiaFuegos = -1;
    private static long huellaActual = 0;

    /** Donación pendiente de confirmar por cada jugador. */
    private record Pendiente(ItemStack objeto, int hasta) {
    }

    private static final Map<UUID, Pendiente> PENDIENTES = new HashMap<>();

    /** Música: siguiente tick en que toca empezar un villancico para cada oyente, y qué villancico. */
    private static final Map<UUID, int[]> OYENTES = new HashMap<>();
    private static int cancion = 0;

    /** Ceremonia en curso: ticks transcurridos, o -1 si no hay. */
    private static int ceremonia = -1;

    private static int tick = 0;

    private Arbol() {
    }

    private static boolean activo() {
        return GestorEvento.activo() && PastaLandEventos.config().arbolComunitario;
    }

    // ---- Elegir el árbol -------------------------------------------------------------------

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

    private static Vec3 base() {
        DatosEvento.Posicion a = DatosEvento.get().arbol;
        return a == null ? null : new Vec3(a.x() + 0.5, a.y(), a.z() + 0.5);
    }

    /** Nivel de meta comunitaria (0-3) según el número de donaciones. */
    public static int nivelMeta(int donaciones) {
        int n = 0;
        for (int meta : METAS) if (donaciones >= meta) n++;
        return n;
    }

    // ---- Tick ---------------------------------------------------------------------------

    public static void alTick(MinecraftServer server, int t) {
        tick = t;
        tickCeremonia(server);
        repartoAutomatico(server);
        Vec3 base = base();
        ServerLevel level = nivel(server);
        if (!activo() || base == null || level == null) {
            quitar();
            pararMusica(server);
            return;
        }
        boolean cerca = level.players().stream().anyMatch(j -> j.position().distanceToSqr(base) < 80 * 80);
        if (estrella != null && t % 40 == 0) {
            // La estrella gira despacio sobre sí misma.
            estrella.setTransformation(new com.mojang.math.Transformation(new org.joml.Matrix4f()
                    .rotateY((t / 40 % 8) * (float) Math.PI / 4F).scale(estrellaTam).rotateY((float) Math.PI)));
            estrella.setTransformationInterpolationDuration(40);
            estrella.setTransformationInterpolationDelay(0);
        }
        if (!cerca || !level.isLoaded(BlockPos.containing(base))) {
            quitar();
            pararMusica(server);
            return;
        }
        int donaciones = DatosEvento.get().donaciones.size();
        int queridos = Math.min(MAX_ADORNOS, 8 + donaciones * 2);
        // Cada 10 s se comprueba si cambió la forma del árbol (alguien puso o rompió hojas) para recolocar los adornos.
        if (t % 200 == 0 && cartel != null && huella(level, BlockPos.containing(base)) != huellaActual) adornosPuestos = -2;
        if (cartel == null || adornosPuestos != queridos) construir(level, base, queridos, donaciones);

        int nivel = nivelMeta(donaciones);
        long hora = level.getDayTime() % 24000;
        boolean noche = hora >= 12500 && hora < 23500;
        if (t % 20 == 0) {
            int seg = t / 20;
            for (int i = 0; i < ADORNOS.size(); i++) {
                boolean on = !noche || ((i + seg) % 3 != 0);
                ADORNOS.get(i).setBrightnessOverride(on && noche ? new Brightness(15, 15) : null);
            }
            level.sendParticles(ParticleTypes.END_ROD, base.x, base.y + alturaActual + 1.4, base.z, 2, 0.3, 0.3, 0.3, 0.01);
            musica(level, base);
        }
        // Meta 2: nieve dorada alrededor del árbol.
        if (nivel >= 2 && t % 5 == 0) {
            level.sendParticles(NIEVE_DORADA, base.x, base.y + alturaActual * 0.6, base.z, 6, 3.0, alturaActual * 0.4, 3.0, 0.0);
        }
        // Meta 1: fuegos artificiales cada anochecer.
        long dia = level.getDayTime() / 24000;
        if (nivel >= 1 && hora >= 13000 && hora < 13200 && dia != ultimoDiaFuegos) {
            ultimoDiaFuegos = dia;
            for (int i = 0; i < 6; i++) fuego(level, base, 4 + i % 3);
        }
    }

    // ---- Construcción --------------------------------------------------------------------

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

    /** Resumen de la forma del árbol (qué bloques son hoja o tronco), para notar si cambia. */
    private static long huella(ServerLevel level, BlockPos pie) {
        long h = 1;
        for (int dy = 0; dy <= 30; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    BlockState b = level.getBlockState(pie.offset(dx, dy, dz));
                    if (b.is(BlockTags.LEAVES) || b.is(BlockTags.LOGS)) h = h * 31 + (dy * 169L + (dx + 6) * 13L + dz + 6);
                }
            }
        }
        return h;
    }

    private static void construir(ServerLevel level, Vec3 base, int n, int donaciones) {
        quitar();
        BlockPos pie = BlockPos.containing(base);
        int alto = alturaArbol(level, pie);
        huellaActual = huella(level, pie);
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
        int k = 0;
        for (Vector3f h : elegidos) {
            BlockState b = BOLAS[ADORNOS.size() % BOLAS.length];
            ADORNOS.add(Piezas.sinPaquete(pieza(level, base, b, h, 0.34F, false)));
            // Bola 3D (con el paquete): colgando un poco más abajo, de un color distinto cada una.
            ADORNOS.add(Piezas.modelo(level, base.add(h.x, h.y, h.z), "bola_" + (k++ % 6), new Vector3f(0, -0.02F, 0),
                    new Quaternionf().rotationY(k * 0.9F), 0.5F, false));
        }
        // Estrella en la punta (más grande con la segunda meta).
        float est = nivelMeta(donaciones) >= 2 ? 0.75F : 0.5F;
        Quaternionf giro = new Quaternionf().rotationXYZ(0.62F, 0.0F, 0.785F);
        ADORNOS.add(Piezas.sinPaquete(pieza(level, base, Blocks.GOLD_BLOCK.defaultBlockState(), new Vector3f(0F, alto + 1.3F, 0F),
                new Vector3f(est), giro, true)));
        // Estrella 3D de cinco puntas que gira despacio (ver alTick).
        estrella = Piezas.modelo(level, base.add(0, alto + 1.35F, 0), "estrella", new Vector3f(), new Quaternionf(), est * 1.6F, true);
        estrellaTam = est * 1.6F;
        ADORNOS.add(estrella);
        regalosBajoElArbol(level, base, pie, donaciones);
        for (Display d : ADORNOS) Piezas.anadir(level, d);

        int nivel = nivelMeta(donaciones);
        String meta = nivel >= METAS.length ? "¡Todas las metas cumplidas!"
                : "Meta " + (nivel + 1) + ": " + donaciones + "/" + METAS[nivel] + " donaciones";
        cartel = Piezas.texto(level, base.add(0, alto + 2.6, 0), Component.literal("🎄 Árbol de PastaLand 🎄\n").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Clic derecho en el tronco con un objeto para donarlo\n").withStyle(ChatFormatting.WHITE))
                .append(Component.literal("Con la mano vacía ves lo donado\n").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(meta).withStyle(ChatFormatting.YELLOW)));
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

    /** Cajas de regalo decorativas en el suelo, alrededor del tronco: más cuantas más donaciones. */
    private static void regalosBajoElArbol(ServerLevel level, Vec3 base, BlockPos pie, int donaciones) {
        int n = Math.min(12, 1 + donaciones / 3);
        RandomSource r = RandomSource.create(pie.asLong());
        int puestos = 0;
        for (int i = 0; i < n * 4 && puestos < n; i++) {
            double ang = i * 2.39996 + r.nextDouble() * 0.3;
            double dist = 1.3 + r.nextDouble() * 1.3;
            BlockPos p = BlockPos.containing(base.x + Math.cos(ang) * dist, base.y, base.z + Math.sin(ang) * dist);
            BlockState aqui = level.getBlockState(p);
            if (!(aqui.isAir() || aqui.is(Blocks.SNOW) || aqui.canBeReplaced()) || !level.getBlockState(p.below()).isSolidRender()) continue;
            float tam = 0.38F + r.nextFloat() * 0.22F;
            float suelo = aqui.is(Blocks.SNOW) ? 0.125F * aqui.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) : 0F;
            Vector3f c = new Vector3f((float) (Math.cos(ang) * dist), suelo + tam / 2, (float) (Math.sin(ang) * dist));
            Quaternionf q = new Quaternionf().rotationY(r.nextFloat() * 3.1416F);
            BlockState[] colores = PAQUETES[puestos % PAQUETES.length];
            ADORNOS.add(Piezas.sinPaquete(pieza(level, base, colores[0], c, new Vector3f(tam), q, false)));
            ADORNOS.add(Piezas.sinPaquete(pieza(level, base, colores[1], c, new Vector3f(tam + 0.02F, tam + 0.02F, 0.08F), q, false)));
            ADORNOS.add(Piezas.sinPaquete(pieza(level, base, colores[1], c, new Vector3f(0.08F, tam + 0.02F, tam + 0.02F), q, false)));
            float s3 = tam / 0.75F;
            ADORNOS.add(Piezas.modelo(level, base.add(c.x, c.y - tam / 2, c.z), "regalo_" + (puestos % 5),
                    new Vector3f(0, 0.5F * s3, 0), q, s3, false));
            puestos++;
        }
    }

    /**
     * Una pieza decorativa situada en su posición real (base + desplazamiento). Así Minecraft calcula su luz
     * donde está la pieza y no dentro del tronco, que la dejaría negra.
     */
    private static Display.BlockDisplay pieza(ServerLevel level, Vec3 base, BlockState b, Vector3f off, Vector3f tam,
                                              Quaternionf giro, boolean brilla) {
        return Piezas.bloque(level, base.add(off.x, off.y, off.z), b, new Vector3f(), tam, giro, brilla);
    }

    private static Display.BlockDisplay pieza(ServerLevel level, Vec3 base, BlockState b, Vector3f off, float tam, boolean brilla) {
        return pieza(level, base, b, off, new Vector3f(tam), new Quaternionf(), brilla);
    }

    private static void quitar() {
        ADORNOS.forEach(Piezas::quitar);
        ADORNOS.clear();
        if (cartel != null) Piezas.quitar(cartel);
        if (caja != null) Piezas.quitar(caja);
        cartel = null;
        caja = null;
        adornosPuestos = -1;
        estrella = null;
    }

    // ---- Donaciones ----------------------------------------------------------------------

    /** ¿Es este bloque (hoja o tronco) parte del árbol comunitario? */
    private static boolean esDelArbol(ServerLevel level, BlockPos pos) {
        DatosEvento.Posicion a = DatosEvento.get().arbol;
        if (a == null || cartel == null || !level.dimension().identifier().toString().equals(a.dimension())) return false;
        BlockState b = level.getBlockState(pos);
        if (!b.is(BlockTags.LEAVES) && !b.is(BlockTags.LOGS)) return false;
        int dx = pos.getX() - a.x(), dz = pos.getZ() - a.z(), dy = pos.getY() - a.y();
        return dx * dx + dz * dz <= 36 && dy >= -1 && dy <= alturaActual + 1;
    }

    /** Clic derecho en una hoja o en el tronco del árbol. */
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

    private static void aviso(ServerPlayer j, Component texto) {
        j.sendSystemMessage(GestorEvento.prefijo().append(texto));
    }

    private static void donar(ServerPlayer j, ServerLevel level, BlockPos pos) {
        ItemStack enMano = j.getMainHandItem();
        if (enMano.isEmpty()) {
            verDonaciones(j);
            return;
        }
        if (ceremonia >= 0) {
            aviso(j, Component.literal("🎄 Espera a que termine la ceremonia del reparto.").withStyle(ChatFormatting.YELLOW));
            return;
        }
        String id = BuiltInRegistries.ITEM.getKey(enMano.getItem()).toString();
        if (PastaLandEventos.config().arbolNoAcepta.contains(id)) {
            aviso(j, Component.literal("🎄 El árbol no acepta ").withStyle(ChatFormatting.YELLOW)
                    .append(enMano.getHoverName())
                    .append(Component.literal(". ¡Dona algo que haga ilusión a los demás!").withStyle(ChatFormatting.YELLOW)));
            return;
        }
        // Tiene que ser algo que valga la pena: si no, se farmeaban puntos y metas donando tablones de uno en uno.
        if (!valioso(enMano, j.isShiftKeyDown() ? 1 : enMano.getCount())) {
            aviso(j, Component.literal("🎄 Para que cuente, dona al menos 8 de lo mismo, o algo especial (herramienta, armadura, "
                    + "libro, objeto encantado, diamantes, esmeraldas…).").withStyle(ChatFormatting.YELLOW));
            return;
        }
        // Agachado: dona solo 1, sin confirmar.
        if (j.isShiftKeyDown()) {
            registrar(j, level, pos, enMano.split(1));
            return;
        }
        Pendiente p = PENDIENTES.get(j.getUUID());
        if (enMano.getCount() == 1 || (p != null && tick <= p.hasta() && ItemStack.matches(p.objeto(), enMano))) {
            PENDIENTES.remove(j.getUUID());
            ItemStack donado = enMano.copy();
            enMano.setCount(0);
            registrar(j, level, pos, donado);
            return;
        }
        PENDIENTES.put(j.getUUID(), new Pendiente(enMano.copy(), tick + CONFIRMACION_TICKS));
        aviso(j, Component.literal("🎄 Vas a donar ").withStyle(ChatFormatting.YELLOW)
                .append(Calendario.describir(List.of(enMano)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(". Haz clic otra vez para confirmar, o agáchate y haz clic para donar solo 1.")
                        .withStyle(ChatFormatting.YELLOW)));
        Premios.sonar(j, SoundEvents.NOTE_BLOCK_PLING.value(), 0.6F, 1.6F);
    }

    private static final java.util.Set<net.minecraft.world.item.Item> PRECIOSOS = java.util.Set.of(
            net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.EMERALD, net.minecraft.world.item.Items.NETHERITE_INGOT,
            net.minecraft.world.item.Items.NETHERITE_SCRAP, net.minecraft.world.item.Items.ANCIENT_DEBRIS, net.minecraft.world.item.Items.GOLDEN_APPLE,
            net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE, net.minecraft.world.item.Items.TOTEM_OF_UNDYING, net.minecraft.world.item.Items.SHULKER_SHELL,
            net.minecraft.world.item.Items.NAME_TAG, net.minecraft.world.item.Items.EXPERIENCE_BOTTLE, net.minecraft.world.item.Items.ENDER_PEARL,
            net.minecraft.world.item.Items.DIAMOND_BLOCK, net.minecraft.world.item.Items.EMERALD_BLOCK, net.minecraft.world.item.Items.GOLD_BLOCK);

    private static boolean valioso(ItemStack s, int cantidad) {
        return cantidad >= 8 || s.getMaxStackSize() == 1 || s.isEnchanted() || s.has(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS)
                || PRECIOSOS.contains(s.getItem());
    }

    private static void registrar(ServerPlayer j, ServerLevel level, BlockPos pos, ItemStack donado) {
        DatosEvento d = DatosEvento.get();
        String id = j.getUUID().toString();
        int nivelAntes = nivelMeta(d.donaciones.size());
        d.donaciones.add(aJson(level.getServer(), donado));
        d.donantes.add(id);
        d.nombres.put(id, j.getGameProfile().name());
        DatosEvento.sumar(d.donacionesPorJugador, id, 1);
        d.participantes.add(id);
        BuenosMalos.alDonar(j);
        Estadisticas.sumar(j, Estadisticas.DONACIONES, 1);
        Vec3 p = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.x, p.y, p.z, 25, 1.0, 1.0, 1.0, 0.0);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1.3F);
        level.getServer().getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎄 " + j.getGameProfile().name() + " ha donado ").withStyle(ChatFormatting.GREEN))
                .append(Calendario.describir(List.of(donado)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" al árbol (" + d.donaciones.size() + " en total)").withStyle(ChatFormatting.GREEN)), false);
        int nivel = nivelMeta(d.donaciones.size());
        if (nivel > nivelAntes && nivel > d.nivelArbol) {
            d.nivelArbol = nivel;
            anunciarMeta(level.getServer(), level, nivel);
        }
        adornosPuestos = -2; // fuerza a rehacer los adornos con el nuevo total
    }

    private static void anunciarMeta(MinecraftServer server, ServerLevel level, int nivel) {
        String premio = switch (nivel) {
            case 1 -> "el árbol lanzará fuegos artificiales cada anochecer";
            case 2 -> "cae nieve dorada alrededor del árbol y la estrella crece";
            default -> "¡todos recibirán un regalo extra en el reparto!";
        };
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("⭐ ¡Meta " + nivel + " del árbol cumplida! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal("Gracias a todos: " + premio + ".").withStyle(ChatFormatting.YELLOW)), false);
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(j, Component.literal("⭐ Meta " + nivel + " del árbol ⭐").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal(premio).withStyle(ChatFormatting.YELLOW));
        }
        Vec3 b = base();
        if (b != null) for (int i = 0; i < 4; i++) fuego(level, b, 3 + i % 2);
    }

    // ---- Ver lo donado -------------------------------------------------------------------

    public static void verDonaciones(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        SimpleContainer cont = new SimpleContainer(54);
        int total = d.donaciones.size();
        int mostrados = 0;
        for (int i = total - 1; i >= 0 && mostrados < 53; i--) {
            Optional<ItemStack> s = deJson(j.level().getServer(), d.donaciones.get(i));
            if (s.isEmpty()) continue;
            ItemStack icono = s.get().copy();
            String quien = i < d.donantes.size() ? d.nombres.getOrDefault(d.donantes.get(i), "?") : "?";
            List<Component> lore = new ArrayList<>(icono.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
            lore.add(Component.literal("Donado por " + quien).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
            icono.set(DataComponents.LORE, new ItemLore(lore));
            cont.setItem(mostrados++, icono);
        }
        int nivel = nivelMeta(total);
        ItemStack info = Calendario.icono(Items.SPRUCE_SAPLING, "Árbol de PastaLand · " + total + " donaciones", ChatFormatting.GOLD,
                nivel >= METAS.length ? "Todas las metas cumplidas" : "Siguiente meta: " + METAS[nivel] + " donaciones",
                total > 53 ? "(se muestran las 53 más recientes)" : "Las más recientes primero",
                "Se reparte todo en la ceremonia de Nochebuena");
        cont.setItem(53, info);
        j.openMenu(new SimpleMenuProvider((id, inv, p) -> new SoloLectura(id, inv, cont),
                Component.literal("🎄 Donaciones del árbol")));
    }

    // ---- Gestión del OP -------------------------------------------------------------------

    /**
     * Ventana del OP para gestionar lo donado: clic izquierdo = sacar el objeto (va a su inventario),
     * clic derecho = eliminarlo. Muestra 45 por página, las más recientes primero.
     */
    public static void gestionar(ServerPlayer op, int pagina) {
        DatosEvento d = DatosEvento.get();
        int total = d.donaciones.size();
        int paginas = Math.max(1, (total + 44) / 45);
        int pag = Math.clamp(pagina, 0, paginas - 1);
        SimpleContainer cont = new SimpleContainer(54);
        int[] indices = new int[45];
        java.util.Arrays.fill(indices, -1);
        int hueco = 0;
        for (int k = pag * 45; k < total && hueco < 45; k++) {
            int i = total - 1 - k;
            Optional<ItemStack> s = deJson(op.level().getServer(), d.donaciones.get(i));
            ItemStack icono = s.map(ItemStack::copy).orElseGet(() -> Calendario.icono(Items.BARRIER, "Objeto ilegible", ChatFormatting.RED));
            String quien = i < d.donantes.size() ? d.nombres.getOrDefault(d.donantes.get(i), "?") : "?";
            List<Component> lore = new ArrayList<>(icono.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
            lore.add(Component.literal("Donado por " + quien).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
            lore.add(Component.literal("Clic izquierdo: sacarlo a tu inventario").withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GREEN)));
            lore.add(Component.literal("Clic derecho: eliminarlo").withStyle(st -> st.withItalic(false).withColor(ChatFormatting.RED)));
            icono.set(DataComponents.LORE, new ItemLore(lore));
            cont.setItem(hueco, icono);
            indices[hueco++] = i;
        }
        ItemStack relleno = Calendario.icono(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
        for (int i = 45; i < 54; i++) cont.setItem(i, relleno.copy());
        if (pag > 0) cont.setItem(45, Calendario.icono(Items.ARROW, "◀ Página anterior", ChatFormatting.YELLOW));
        if (pag < paginas - 1) cont.setItem(53, Calendario.icono(Items.ARROW, "Página siguiente ▶", ChatFormatting.YELLOW));
        cont.setItem(49, Calendario.icono(Items.SPRUCE_SAPLING, "Página " + (pag + 1) + "/" + paginas + " · " + total + " donaciones",
                ChatFormatting.GOLD, "Las más recientes primero"));
        String firma = d.donaciones.toString().hashCode() + ":" + total;
        op.openMenu(new SimpleMenuProvider((id, inv, p) -> new Gestion(id, inv, cont, op, pag, indices, firma),
                Component.literal("⚙ Gestionar el árbol")));
    }

    private static final class Gestion extends ChestMenu {
        private final ServerPlayer op;
        private final int pagina;
        private final int[] indices;
        private final String firma;

        Gestion(int id, Inventory inv, SimpleContainer cont, ServerPlayer op, int pagina, int[] indices, String firma) {
            super(MenuType.GENERIC_9x6, id, inv, cont, 6);
            this.op = op;
            this.pagina = pagina;
            this.indices = indices;
            this.firma = firma;
        }

        @Override
        public void clicked(int slot, int boton, ClickType tipo, Player player) {
            if (tipo != ClickType.PICKUP || slot < 0 || slot >= 54) {
                sendAllDataToRemote();
                return;
            }
            if (slot == 45 && pagina > 0) { gestionar(op, pagina - 1); return; }
            if (slot == 53) { gestionar(op, pagina + 1); return; }
            if (slot >= 45 || indices[slot] < 0) { sendAllDataToRemote(); return; }
            DatosEvento d = DatosEvento.get();
            // Si alguien donó mientras la ventana estaba abierta, los índices ya no valen: se recarga.
            if (!firma.equals(d.donaciones.toString().hashCode() + ":" + d.donaciones.size())) {
                gestionar(op, pagina);
                return;
            }
            int i = indices[slot];
            Optional<ItemStack> objeto = deJson(op.level().getServer(), d.donaciones.get(i));
            String donante = i < d.donantes.size() ? d.donantes.get(i) : "";
            d.donaciones.remove(i);
            if (i < d.donantes.size()) d.donantes.remove(i);
            if (!donante.isEmpty()) {
                int n = d.donacionesPorJugador.getOrDefault(donante, 0) - 1;
                if (n > 0) d.donacionesPorJugador.put(donante, n);
                else d.donacionesPorJugador.remove(donante);
            }
            DatosEvento.marcar();
            adornosPuestos = -2;
            String quien = d.nombres.getOrDefault(donante, "?");
            String que = objeto.map(o -> o.getCount() + "× " + o.getHoverName().getString()).orElse("objeto ilegible");
            Component nombre = objeto.<Component>map(o -> Calendario.describir(List.of(o))).orElse(Component.literal("objeto ilegible"));
            if (boton == 0 && objeto.isPresent()) {
                Premios.dar(op, objeto.get());
                aviso(op, Component.literal("🎄 Sacaste del árbol ").withStyle(ChatFormatting.GREEN).append(nombre)
                        .append(Component.literal(" (donado por " + quien + ")")));
                PastaLandEventos.LOGGER.info("{} sacó del árbol {} (donado por {})", op.getGameProfile().name(), que, quien);
            } else {
                aviso(op, Component.literal("🎄 Eliminaste del árbol ").withStyle(ChatFormatting.RED).append(nombre)
                        .append(Component.literal(" (donado por " + quien + ")")));
                PastaLandEventos.LOGGER.info("{} eliminó del árbol {} (donado por {})", op.getGameProfile().name(), que, quien);
            }
            gestionar(op, pagina);
        }

        @Override
        public ItemStack quickMoveStack(Player player, int i) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }

    private static final class SoloLectura extends ChestMenu {
        SoloLectura(int id, Inventory inv, SimpleContainer cont) {
            super(MenuType.GENERIC_9x6, id, inv, cont, 6);
        }

        @Override
        public void clicked(int slot, int boton, ClickType tipo, Player player) {
            sendAllDataToRemote();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int i) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }

    // ---- Música de fondo -----------------------------------------------------------------

    private static void musica(ServerLevel level, Vec3 base) {
        if (!PastaLandEventos.config().arbolMusica || ceremonia >= 0) {
            pararMusica(level.getServer());
            return;
        }
        for (ServerPlayer j : level.players()) {
            double d2 = j.position().distanceToSqr(base);
            int[] estado = OYENTES.get(j.getUUID());
            if (d2 > 40 * 40 || !GorrosNavidad.puedeVer(j)) {
                if (estado != null) parar(j);
                continue;
            }
            if (d2 > 28 * 28) continue;
            if (estado == null || tick >= estado[0]) {
                int c = cancion++ % DURACION_VILLANCICOS.length;
                Identifier id = Identifier.fromNamespaceAndPath("pastaland", "musica." + Premios.VILLANCICOS[c][0]);
                Holder<SoundEvent> sonido = Holder.direct(SoundEvent.createFixedRangeEvent(id, 32F));
                j.connection.send(new ClientboundSoundPacket(sonido, SoundSource.RECORDS, base.x, base.y + 2, base.z, 1.0F, 1.0F, 0L));
                OYENTES.put(j.getUUID(), new int[]{tick + (DURACION_VILLANCICOS[c] + 3) * 20});
            }
        }
    }

    private static void parar(ServerPlayer j) {
        OYENTES.remove(j.getUUID());
        j.connection.send(new ClientboundStopSoundPacket(null, SoundSource.RECORDS));
    }

    private static void pararMusica(MinecraftServer server) {
        if (OYENTES.isEmpty()) return;
        for (UUID id : List.copyOf(OYENTES.keySet())) {
            ServerPlayer j = server.getPlayerList().getPlayer(id);
            if (j != null) parar(j);
            else OYENTES.remove(id);
        }
    }

    // ---- Ceremonia de reparto ------------------------------------------------------------

    public static boolean ceremoniaEnCurso() {
        return ceremonia >= 0;
    }

    /** Empieza la ceremonia (la llama el OP o el reparto automático). Devuelve un error o null. */
    public static String empezarCeremonia(MinecraftServer server) {
        if (ceremonia >= 0) return "Ya hay una ceremonia en marcha.";
        ceremonia = 0;
        pararMusica(server);
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎄 ¡Empieza la ceremonia del Árbol de PastaLand! En 10 segundos se reparten los regalos.")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)), false);
        return null;
    }

    private static void tickCeremonia(MinecraftServer server) {
        if (ceremonia < 0) return;
        int t = ceremonia++;
        Vec3 base = base();
        ServerLevel level = nivel(server);
        boolean conArbol = base != null && level != null && level.isLoaded(BlockPos.containing(base))
                && level.players().stream().anyMatch(j -> j.position().distanceToSqr(base) < 80 * 80);

        if (t <= 200 && t % 20 == 0) {
            int n = 10 - t / 20;
            for (ServerPlayer j : server.getPlayerList().getPlayers()) {
                if (n > 0) {
                    GestorEvento.titulo(j, Component.literal(String.valueOf(n)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                            Component.literal("Ceremonia del Árbol de PastaLand").withStyle(ChatFormatting.YELLOW));
                }
                Premios.sonar(j, SoundEvents.NOTE_BLOCK_BELL.value(), 1F, n > 0 ? 1.0F : 1.5F);
            }
            if (conArbol && n <= 3 && n > 0) fuego(level, base, 2);
        }
        if (t == 200 && conArbol && GestorEvento.activo() && PastaLandEventos.config().papaNoelActivo) {
            // Papá Noel baja del cielo junto al árbol y se queda 3 minutos.
            BlockPos sitio = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    BlockPos.containing(base.x, base.y, base.z + 4));
            PapaNoel.invocarEn(level, sitio, 180F, 3);
            for (int i = 0; i < 6; i++) fuego(level, base, 3 + i % 3);
        }
        if (t == 320) {
            if (conArbol) for (int i = 0; i < 10; i++) fuego(level, base, 3 + i % 4);
            repartir(server);
            if (AmigoInvisible.enCurso()) AmigoInvisible.revelar(server);
        }
        if (t >= 320) ceremonia = -1;
    }

    private static void repartoAutomatico(MinecraftServer server) {
        if (ceremonia >= 0 || !PastaLandEventos.config().arbolComunitario || !PastaLandEventos.config().arbolRepartoAutomatico
                || DatosEvento.get().arbol == null) {
            return;
        }
        ZonedDateTime ahora = PastaLandEventos.config().ahora();
        if (ahora.getMonth() == Month.DECEMBER && ahora.getDayOfMonth() == 24
                && ahora.getHour() >= PastaLandEventos.config().arbolHoraReparto
                && DatosEvento.get().ultimoRepartoArbol != ahora.getYear()) {
            empezarCeremonia(server);
        }
    }

    /**
     * Reparto justo: cada jugador del evento tiene 1 "turno", y quien donó tiene turnos extra (hasta 5 más),
     * así que quien más aporta, más recibe. Se evita, si se puede, que a alguien le toque lo que él mismo donó.
     */
    private static void repartir(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        d.ultimoRepartoArbol = PastaLandEventos.config().ahora().getYear();
        for (ServerPlayer j : server.getPlayerList().getPlayers()) d.participantes.add(j.getUUID().toString());
        List<String> destinatarios = new ArrayList<>(d.participantes);
        if (destinatarios.isEmpty()) return;

        List<String> turnos = new ArrayList<>();
        for (String id : destinatarios) {
            int extra = Math.min(3, d.donacionesPorJugador.getOrDefault(id, 0));
            for (int k = 0; k <= extra; k++) turnos.add(id);
        }
        Collections.shuffle(turnos);
        List<Integer> orden = new ArrayList<>();
        for (int i = 0; i < d.donaciones.size(); i++) orden.add(i);
        Collections.shuffle(orden);
        int turno = 0;
        for (int i : orden) {
            String donante = i < d.donantes.size() ? d.donantes.get(i) : "";
            String para = turnos.get(turno % turnos.size());
            if (para.equals(donante) && destinatarios.size() > 1) {
                for (int k = 1; k < turnos.size(); k++) {
                    String otro = turnos.get((turno + k) % turnos.size());
                    if (!otro.equals(donante)) {
                        Collections.swap(turnos, turno % turnos.size(), (turno + k) % turnos.size());
                        para = otro;
                        break;
                    }
                }
            }
            d.pendientes.computeIfAbsent(para, k -> new ArrayList<>()).add(d.donaciones.get(i));
            turno++;
        }
        boolean extra = nivelMeta(d.donaciones.size()) >= 3;
        for (String id : destinatarios) {
            d.pendientes.computeIfAbsent(id, k -> new ArrayList<>()).add(aJson(server,
                    Premios.saco("Regalo del Árbol de PastaLand", Premios.contenidoRegalo(RandomSource.create()))));
            if (extra) {
                d.pendientes.get(id).add(aJson(server,
                        Premios.saco("Regalo extra · Meta del árbol", Premios.contenidoRegalo(RandomSource.create()))));
            }
        }
        int repartidos = d.donaciones.size();
        d.donaciones.clear();
        d.donantes.clear();
        d.nivelArbol = 0;
        DatosEvento.marcar();
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎄 ¡El Árbol de PastaLand reparte " + repartidos + " regalos donados"
                        + (extra ? " y dos regalos extra para cada uno!" : " y un regalo extra para cada uno!"))
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" Quien no esté conectado los recibirá al entrar.").withStyle(ChatFormatting.GRAY)), false);
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            entregarPendientes(j);
            GestorEvento.titulo(j, Component.literal("🎄 ¡Feliz Navidad!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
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
                "🎁 Has recibido " + lista.size() + " regalo(s) que te estaban esperando.").withStyle(ChatFormatting.GOLD)));
    }

    // ---- Utilidades ----------------------------------------------------------------------

    /** Lanza un cohete junto al árbol, por encima de la copa. {@code vuelo} decide cuánto sube. */
    private static void fuego(ServerLevel level, Vec3 base, int vuelo) {
        RandomSource r = level.getRandom();
        int[] colores = {0xFF1744, 0xFFD600, 0x00E676, 0x2979FF, 0xFFFFFF, 0xD500F9};
        FireworkExplosion e = new FireworkExplosion(r.nextBoolean() ? FireworkExplosion.Shape.LARGE_BALL : FireworkExplosion.Shape.STAR,
                IntList.of(colores[r.nextInt(colores.length)], colores[r.nextInt(colores.length)]), IntList.of(0xFFFFFF), true, r.nextBoolean());
        ItemStack cohete = new ItemStack(Items.FIREWORK_ROCKET);
        cohete.set(DataComponents.FIREWORKS, new Fireworks(1 + vuelo % 3, List.of(e)));
        double ang = r.nextDouble() * Math.PI * 2;
        double x = base.x + Math.cos(ang) * 3, z = base.z + Math.sin(ang) * 3;
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)) + 0.5;
        level.addFreshEntity(new FireworkRocketEntity(level, x, Math.max(y, base.y + alturaActual + 1), z, cohete));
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

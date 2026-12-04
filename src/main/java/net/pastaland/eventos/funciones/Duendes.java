package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Duendes de Papá Noel: durante el evento aparecen en las aldeas (aldeanos pequeños con gorro y nombre).
 * Cada duende tiene un encargo distinto cada día: si le llevas lo que pide, te da puntos de buenas
 * acciones y un regalo. Cada jugador puede hacer el encargo de cada duende una vez al día.
 */
public final class Duendes {

    public static final String ETIQUETA = "pastaland_duende";
    private static final int MAX_DUENDES = 8;

    private record Encargo(Item item, int cantidad) {
    }

    private static final List<Encargo> ENCARGOS = List.of(
            new Encargo(Items.SPRUCE_LOG, 16), new Encargo(Items.OAK_LOG, 16), new Encargo(Items.BIRCH_LOG, 16),
            new Encargo(Items.WHITE_WOOL, 8), new Encargo(Items.RED_WOOL, 4), new Encargo(Items.COAL, 16),
            new Encargo(Items.IRON_INGOT, 4), new Encargo(Items.GOLD_INGOT, 2), new Encargo(Items.COOKIE, 8),
            new Encargo(Items.PUMPKIN, 2), new Encargo(Items.GLASS, 16), new Encargo(Items.STRING, 8),
            new Encargo(Items.WHEAT, 16), new Encargo(Items.CARROT, 12), new Encargo(Items.SUGAR_CANE, 12),
            new Encargo(Items.RED_DYE, 4), new Encargo(Items.GREEN_DYE, 4), new Encargo(Items.SNOWBALL, 16),
            new Encargo(Items.APPLE, 4), new Encargo(Items.HONEY_BOTTLE, 2), new Encargo(Items.GLOWSTONE_DUST, 8),
            new Encargo(Items.REDSTONE, 16), new Encargo(Items.PAPER, 8), new Encargo(Items.FEATHER, 8),
            new Encargo(Items.LEATHER, 4), new Encargo(Items.SWEET_BERRIES, 12), new Encargo(Items.ICE, 8),
            new Encargo(Items.MILK_BUCKET, 1), new Encargo(Items.PUMPKIN_PIE, 2), new Encargo(Items.CANDLE, 3));

    private static final String[] FRASES = {"¡Hola! Para el taller de Papá Noel necesito", "¡Uf, qué lío en el taller! ¿Me traes",
            "Papá Noel me encargó juntar", "Para terminar los juguetes me faltan", "¡Psst! ¿Tienes"};

    private static final Set<Villager> CARGADOS = Collections.newSetFromMap(new IdentityHashMap<>());

    /** Etiqueta de lo que solo ven quienes tienen el paquete de recursos (el maniquí y el gorro). */
    public static final String SOLO_PAQUETE = "pastaland_solo_paquete";
    private static final float ESCALA = 0.5F;
    private static final ResolvableProfile PERFIL = perfil();
    private static final ItemStack GORRO = gorro();

    /** Aspecto de cada duende: un maniquí con la skin de duende y su gorro, que siguen al aldeano. */
    private record Aspecto(net.minecraft.world.entity.decoration.ArmorStand cuerpo, Display.ItemDisplay gorro) {
    }

    private static final java.util.Map<Villager, Aspecto> ASPECTOS = new IdentityHashMap<>();
    private static final java.util.Map<Entity, Villager> DE_MANIQUI = new IdentityHashMap<>();

    private static ResolvableProfile perfil() {
        var json = com.google.gson.JsonParser.parseString("{\"texture\":\"pastaland:entity/duende\",\"model\":\"wide\"}");
        return ResolvableProfile.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
    }

    private static ItemStack gorro() {
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath("pastaland", "gorro_duende"));
        return s;
    }

    /** El duende (aldeano) al que pertenece esta entidad, sea el aldeano o su maniquí. */
    public static Villager duendeDe(Entity e) {
        if (es(e)) return (Villager) e;
        return DE_MANIQUI.get(e);
    }

    /** ¿Tiene ahora mismo aspecto de duende (para ocultar el aldeano a quien tiene el paquete)? */
    public static boolean tieneAspecto(Entity e) {
        return e instanceof Villager v && ASPECTOS.containsKey(v);
    }

    /** Pieza de traje: armadura de cuero con el aspecto "pastaland:duende" del paquete de recursos. */
    private static ItemStack traje(net.minecraft.world.item.Item base, net.minecraft.world.entity.EquipmentSlot slot) {
        ItemStack s = new ItemStack(base);
        s.set(net.minecraft.core.component.DataComponents.EQUIPPABLE, net.minecraft.world.item.equipment.Equippable.builder(slot)
                .setAsset(net.minecraft.resources.ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("pastaland", "duende")))
                .build());
        return s;
    }

    /**
     * Aspecto del duende: un soporte de armadura pequeño con la cabeza del duende (cabeza de jugador con su
     * textura) y el traje como armadura. Se usa un soporte y no un maniquí porque algunos mods de cliente
     * (por ejemplo Cube Animals) tratan a los maniquíes como jugadores y cierran el juego.
     */
    private static void crearAspecto(Villager d) {
        if (!(d.level() instanceof ServerLevel level) || ASPECTOS.containsKey(d)) return;
        d.setNoAi(true); // El duende se queda en su puesto: así el soporte no "patina".
        net.minecraft.world.entity.decoration.ArmorStand m = new net.minecraft.world.entity.decoration.ArmorStand(EntityType.ARMOR_STAND, level);
        m.setSmall(true);
        m.setShowArms(true);
        m.setNoBasePlate(true);
        m.setNoGravity(true);
        m.setInvulnerable(true);
        m.setSilent(true);
        ItemStack cabeza = new ItemStack(Items.PLAYER_HEAD);
        cabeza.set(net.minecraft.core.component.DataComponents.PROFILE, PERFIL);
        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, cabeza);
        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, traje(Items.LEATHER_CHESTPLATE, net.minecraft.world.entity.EquipmentSlot.CHEST));
        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, traje(Items.LEATHER_LEGGINGS, net.minecraft.world.entity.EquipmentSlot.LEGS));
        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, traje(Items.LEATHER_BOOTS, net.minecraft.world.entity.EquipmentSlot.FEET));
        m.setCustomName(Component.literal("🎄 Duende").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        m.setCustomNameVisible(true);
        m.snapTo(d.getX(), d.getY(), d.getZ(), d.yBodyRot, 0F);
        Piezas.registrar(m).addTag(SOLO_PAQUETE);

        Display.ItemDisplay g = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        g.setItemStack(GORRO.copy());
        g.setItemTransform(net.minecraft.world.item.ItemDisplayContext.NONE);
        float t = 0.72F; // La cabeza del soporte pequeño mide unos 0,45 bloques.
        g.setTransformation(new com.mojang.math.Transformation(new org.joml.Vector3f(0F, t * 0.45F, 0F),
                new org.joml.Quaternionf().rotationZ((float) Math.toRadians(-8)), new org.joml.Vector3f(t), new org.joml.Quaternionf()));
        g.setPosRotInterpolationDuration(2);
        Piezas.registrar(g).addTag(SOLO_PAQUETE);
        Piezas.anadir(level, m);
        Piezas.anadir(level, g);
        ASPECTOS.put(d, new Aspecto(m, g));
        DE_MANIQUI.put(m, d);
    }

    private static void quitarAspecto(Villager d) {
        Aspecto a = ASPECTOS.remove(d);
        if (a == null) return;
        DE_MANIQUI.remove(a.cuerpo());
        Piezas.quitar(a.cuerpo());
        Piezas.quitar(a.gorro());
    }

    /** Cada tick: el maniquí y el gorro siguen al aldeano (posición, cuerpo y cabeza). */
    private static void moverAspectos() {
        for (var it = ASPECTOS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Villager d = e.getKey();
            Aspecto a = e.getValue();
            if (d.isRemoved() || !d.isAlive() || a.cuerpo().isRemoved() || a.cuerpo().level() != d.level()) {
                DE_MANIQUI.remove(a.cuerpo());
                Piezas.quitar(a.cuerpo());
                Piezas.quitar(a.gorro());
                it.remove();
                continue;
            }
            var m = a.cuerpo();
            // Mira al jugador más cercano (si hay alguno a menos de 8 bloques).
            Player cerca = d.level().getNearestPlayer(d, 8);
            float yaw = d.yBodyRot;
            if (cerca != null) {
                yaw = (float) (Math.toDegrees(Math.atan2(cerca.getZ() - d.getZ(), cerca.getX() - d.getX())) - 90.0);
                d.setYRot(yaw);
                d.setYHeadRot(yaw);
                d.setYBodyRot(yaw);
            }
            m.snapTo(d.getX(), d.getY(), d.getZ(), yaw, 0F);
            m.setYBodyRot(yaw);
            m.setYHeadRot(yaw);
            a.gorro().snapTo(d.getX(), d.getY() + 1.08, d.getZ(), yaw, 0F);
        }
    }

    private Duendes() {
    }

    public static boolean es(Entity e) {
        return e instanceof Villager && e.getTags().contains(ETIQUETA);
    }

    private static boolean activos() {
        return GestorEvento.activo() && PastaLandEventos.config().duendes;
    }

    private static Encargo encargo(Villager duende) {
        int h = (duende.getUUID().toString() + Misiones.hoy()).hashCode();
        return ENCARGOS.get(Math.floorMod(h, ENCARGOS.size()));
    }

    // ---- Ciclo de vida -------------------------------------------------------------------

    public static void alCargarEntidad(Entity e) {
        if (!es(e)) return;
        if (!activos()) {
            Piezas.despues(e::discard); // Al terminar el evento, los duendes vuelven al Polo Norte.
            return;
        }
        Villager v = (Villager) e;
        CARGADOS.add(v);
        // El cuerpo y el gorro se crean al final del tick, no en mitad de la carga del chunk.
        Piezas.despues(() -> {
            if (!v.isRemoved() && CARGADOS.contains(v) && !ASPECTOS.containsKey(v)) crearAspecto(v);
        });
    }

    public static void alDescargarEntidad(Entity e) {
        if (e instanceof Villager v) {
            CARGADOS.remove(v);
            // Nunca borrar entidades en mitad de la descarga de un chunk: crashea el servidor.
            Piezas.despues(() -> quitarAspecto(v));
        }
    }

    public static void alTick(MinecraftServer server, int tick) {
        moverAspectos();
        if (tick % 600 != 0) return;
        if (!activos()) {
            for (Villager d : List.copyOf(CARGADOS)) despedir(d);
            return;
        }
        CARGADOS.removeIf(Entity::isRemoved);
        for (Villager d : CARGADOS) d.setAge(-24000); // Siempre pequeños.
        ServerLevel level = server.overworld();
        for (ServerPlayer j : level.players()) {
            if (CARGADOS.size() >= MAX_DUENDES || j.isSpectator() || !level.isVillage(j.blockPosition())) continue;
            boolean hayCerca = CARGADOS.stream().anyMatch(d -> d.level() == level && d.distanceToSqr(j) < 64 * 64);
            if (!hayCerca) aparecer(level, j);
        }
    }

    private static void aparecer(ServerLevel level, ServerPlayer j) {
        Vec3 sitio = Regalos.buscarSitio(level, j, 5, 12);
        if (sitio == null || !level.isVillage(BlockPos.containing(sitio))) return;
        Villager d = EntityType.VILLAGER.create(level, EntitySpawnReason.EVENT);
        if (d == null) return;
        d.snapTo(sitio.x, sitio.y, sitio.z, level.getRandom().nextFloat() * 360F, 0F);
        d.setAge(-24000);
        d.addTag(ETIQUETA);
        d.setCustomName(Component.literal("🎄 Duende").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        d.setCustomNameVisible(true);
        d.setInvulnerable(true);
        d.setPersistenceRequired();
        level.addFreshEntity(d);
        CARGADOS.add(d);
        crearAspecto(d);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, sitio.x, sitio.y + 0.6, sitio.z, 20, 0.4, 0.4, 0.4, 0.0);
        level.playSound(null, BlockPos.containing(sitio), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1F, 1.8F);
    }

    private static void despedir(Villager d) {
        if (d.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD, d.getX(), d.getY() + 0.5, d.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
        }
        CARGADOS.remove(d);
        quitarAspecto(d);
        d.discard();
    }

    // ---- Encargos -------------------------------------------------------------------------

    private static final java.util.Map<java.util.UUID, Long> ULTIMO_CLIC = new java.util.HashMap<>();

    /** Un clic al soporte puede llegar como dos paquetes (con punto y sin punto): solo cuenta el primero. */
    public static boolean primerClic(ServerPlayer j) {
        long ahora = j.level().getGameTime();
        Long antes = ULTIMO_CLIC.put(j.getUUID(), ahora);
        return antes == null || ahora - antes > 4;
    }

    /** Encargos que puede hacer cada jugador al día (si no, recorriendo aldeas no había límite). */
    private static final int MAX_ENCARGOS_DIA = 3;

    /** Clic derecho a un duende: si lleva lo que pide, entrega; si no, el duende dice qué necesita. */
    public static boolean alInteractuar(ServerPlayer j, Entity e) {
        Villager d = duendeDe(e);
        if (d == null) return false;
        if (!activos()) return true;
        Encargo enc = encargo(d);
        Component que = Calendario.describir(List.of(new ItemStack(enc.item(), enc.cantidad())));
        String clave = Misiones.hoy() + "|" + d.getUUID();
        Set<String> hechos = DatosEvento.get().encargos.computeIfAbsent(j.getUUID().toString(), k -> new HashSet<>());
        if (hechos.contains(clave)) {
            decir(j, Component.literal("¡Gracias otra vez! Vuelve mañana, seguro que necesito otra cosa.").withStyle(ChatFormatting.WHITE));
            return true;
        }
        String hoy = Misiones.hoy() + "|";
        if (hechos.stream().filter(h -> h.startsWith(hoy)).count() >= MAX_ENCARGOS_DIA) {
            decir(j, Component.literal("¡Ya ayudaste a " + MAX_ENCARGOS_DIA + " duendes hoy! Descansa, mañana habrá más encargos.").withStyle(ChatFormatting.WHITE));
            return true;
        }
        ItemStack mano = j.getMainHandItem();
        if (!mano.is(enc.item()) || mano.getCount() < enc.cantidad()) {
            String frase = FRASES[Math.floorMod(clave.hashCode(), FRASES.length)];
            decir(j, Component.literal(frase + " ").withStyle(ChatFormatting.WHITE).append(que.copy().withStyle(ChatFormatting.GOLD))
                    .append(Component.literal("? Tráemelo en la mano y te daré algo bonito.").withStyle(ChatFormatting.WHITE)));
            d.playSound(SoundEvents.VILLAGER_AMBIENT, 1F, 1.8F);
            return true;
        }
        mano.shrink(enc.cantidad());
        hechos.add(clave);
        DatosEvento.marcar();
        BuenosMalos.ajustar(j.getUUID(), j.getGameProfile().name(), true, 3);
        Premios.dar(j, Premios.saco("Regalo de un duende", Premios.contenidoRegalo(j.getRandom())));
        Estadisticas.sumar(j, Estadisticas.ENCARGOS, 1);
        decir(j, Component.literal("¡Justo lo que me faltaba! Papá Noel se va a poner contentísimo. ¡Toma, para ti!").withStyle(ChatFormatting.GREEN));
        if (d.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, d.getX(), d.getY() + 0.8, d.getZ(), 15, 0.3, 0.3, 0.3, 0.0);
        }
        d.playSound(SoundEvents.VILLAGER_YES, 1F, 1.8F);
        return true;
    }

    private static void decir(ServerPlayer j, Component texto) {
        j.sendSystemMessage(Component.literal("🎄 Duende: ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD).append(texto));
    }

    /** Posiciones de los duendes cargados (para la música por zonas). */
    public static List<net.minecraft.world.phys.Vec3> posiciones() {
        return CARGADOS.stream().filter(v -> !v.isRemoved()).map(Entity::position).toList();
    }

    public static int cantidad() {
        return CARGADOS.size();
    }
}

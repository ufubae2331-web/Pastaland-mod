package net.pastaland.eventos.evento;

import com.mojang.math.Transformation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Gorros de Navidad en todos los mobs y cuernos de Krampus en los Creepers.
 * <p>
 * Cada gorro es una entidad "item display" (vanilla) con un modelo 3D del paquete de recursos, que se
 * mueve con la cabeza del mob. No se monta sobre el mob: así no impide montar caballos, cerdos o
 * camellos, ni meter mobs en barcas o vagonetas.
 * <p>
 * Los gorros solo se envían a jugadores que han cargado el paquete de recursos (el resto vería un cubo
 * de "modelo que falta"), nunca se guardan en el mundo y solo existen cerca de esos jugadores.
 */
public final class GorrosNavidad {

    public static final String ETIQUETA = "pastaland_gorro";
    private static final Identifier MODELO_GORRO = Identifier.fromNamespaceAndPath("pastaland", "gorro_navidad");
    private static final Identifier MODELO_CUERNOS = Identifier.fromNamespaceAndPath("pastaland", "cuernos_krampus");
    /** Ticks de interpolación del movimiento en el cliente (suaviza el seguimiento). */
    private static final int INTERPOLACION = 3;

    /**
     * Dónde va el gorro en cada mob, para un adulto de tamaño normal (se escala solo con crías y tamaños).
     *
     * @param alto      altura de la coronilla sobre los pies, en bloques
     * @param cuello    distancia hacia delante según el cuerpo (dónde está el cuello)
     * @param cabeza    distancia hacia delante según hacia dónde mira la cabeza
     * @param escala    tamaño del gorro (1 = 1 bloque de ancho de borde a borde ~0,6)
     * @param cuernos   true = cuernos de Krampus en lugar de gorro
     */
    public record Ajuste(float alto, float cuello, float cabeza, float escala, boolean cuernos) {
        static Ajuste gorro(float alto, float cuello, float cabeza, float escala) {
            return new Ajuste(alto, cuello, cabeza, escala, false);
        }
    }

    private static final Map<EntityType<?>, Ajuste> AJUSTES = new IdentityHashMap<>();
    private static final Set<EntityType<?>> EXCLUIDOS = new HashSet<>();

    static {
        // Humanoides: la coronilla está a la altura de su caja.
        for (EntityType<?> t : List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER,
                EntityType.SKELETON, EntityType.STRAY, EntityType.BOGGED, EntityType.PILLAGER, EntityType.VINDICATOR,
                EntityType.EVOKER, EntityType.ILLUSIONER, EntityType.PIGLIN, EntityType.PIGLIN_BRUTE,
                EntityType.ZOMBIFIED_PIGLIN, EntityType.VILLAGER)) {
            AJUSTES.put(t, Ajuste.gorro(1.98F, 0F, 0F, 0.62F));
        }
        AJUSTES.put(EntityType.WITHER_SKELETON, Ajuste.gorro(2.42F, 0F, 0F, 0.72F));
        AJUSTES.put(EntityType.ENDERMAN, Ajuste.gorro(2.92F, 0F, 0F, 0.62F));
        AJUSTES.put(EntityType.IRON_GOLEM, Ajuste.gorro(2.72F, 0F, 0.05F, 0.66F));
        AJUSTES.put(EntityType.SNOW_GOLEM, Ajuste.gorro(1.88F, 0F, 0F, 0.7F));
        AJUSTES.put(EntityType.BLAZE, Ajuste.gorro(1.8F, 0F, 0F, 0.62F));
        AJUSTES.put(EntityType.CREEPER, new Ajuste(1.62F, 0F, 0F, 0.78F, true));
        // Animales de cuatro patas: la cabeza va por delante del cuerpo.
        AJUSTES.put(EntityType.COW, Ajuste.gorro(1.5F, 0.3F, 0.38F, 0.62F));
        AJUSTES.put(EntityType.MOOSHROOM, Ajuste.gorro(1.5F, 0.3F, 0.38F, 0.62F));
        AJUSTES.put(EntityType.SHEEP, Ajuste.gorro(1.42F, 0.3F, 0.34F, 0.5F));
        AJUSTES.put(EntityType.PIG, Ajuste.gorro(1.03F, 0.3F, 0.3F, 0.62F));
        AJUSTES.put(EntityType.CHICKEN, Ajuste.gorro(0.95F, 0F, 0.18F, 0.3F));
        AJUSTES.put(EntityType.WOLF, Ajuste.gorro(0.95F, 0.3F, 0.22F, 0.45F));
        AJUSTES.put(EntityType.CAT, Ajuste.gorro(0.62F, 0.3F, 0.18F, 0.36F));
        AJUSTES.put(EntityType.OCELOT, Ajuste.gorro(0.62F, 0.3F, 0.18F, 0.36F));
        AJUSTES.put(EntityType.FOX, Ajuste.gorro(0.72F, 0.25F, 0.18F, 0.4F));
        AJUSTES.put(EntityType.RABBIT, Ajuste.gorro(0.55F, 0F, 0.12F, 0.28F));
        AJUSTES.put(EntityType.GOAT, Ajuste.gorro(1.42F, 0.3F, 0.22F, 0.42F));
        AJUSTES.put(EntityType.POLAR_BEAR, Ajuste.gorro(1.45F, 0.55F, 0.3F, 0.62F));
        AJUSTES.put(EntityType.PANDA, Ajuste.gorro(1.42F, 0.5F, 0.3F, 0.7F));
        AJUSTES.put(EntityType.LLAMA, Ajuste.gorro(2.02F, 0.3F, 0.22F, 0.5F));
        AJUSTES.put(EntityType.TRADER_LLAMA, Ajuste.gorro(2.02F, 0.3F, 0.22F, 0.5F));
        for (EntityType<?> t : List.of(EntityType.HORSE, EntityType.DONKEY, EntityType.MULE,
                EntityType.SKELETON_HORSE, EntityType.ZOMBIE_HORSE)) {
            AJUSTES.put(t, Ajuste.gorro(2.05F, 0.6F, 0.25F, 0.5F));
        }
        AJUSTES.put(EntityType.CAMEL, Ajuste.gorro(2.62F, 0.9F, 0.3F, 0.55F));
        AJUSTES.put(EntityType.SPIDER, Ajuste.gorro(0.92F, 0.35F, 0.25F, 0.55F));
        AJUSTES.put(EntityType.CAVE_SPIDER, Ajuste.gorro(0.62F, 0.25F, 0.18F, 0.4F));
        AJUSTES.put(EntityType.HOGLIN, Ajuste.gorro(1.55F, 0.5F, 0.5F, 0.7F));
        AJUSTES.put(EntityType.ZOGLIN, Ajuste.gorro(1.55F, 0.5F, 0.5F, 0.7F));
        AJUSTES.put(EntityType.RAVAGER, Ajuste.gorro(2.4F, 0.9F, 0.5F, 0.8F));
        AJUSTES.put(EntityType.SNIFFER, Ajuste.gorro(1.85F, 1.05F, 0.4F, 0.8F));
        AJUSTES.put(EntityType.TURTLE, Ajuste.gorro(0.45F, 0.6F, 0.15F, 0.35F));
        AJUSTES.put(EntityType.FROG, Ajuste.gorro(0.55F, 0F, 0.08F, 0.38F));
        AJUSTES.put(EntityType.ARMADILLO, Ajuste.gorro(0.62F, 0.2F, 0.12F, 0.3F));
        AJUSTES.put(EntityType.PARROT, Ajuste.gorro(0.92F, 0F, 0.05F, 0.25F));
        AJUSTES.put(EntityType.BEE, Ajuste.gorro(0.62F, 0F, 0.18F, 0.36F));
        AJUSTES.put(EntityType.ALLAY, Ajuste.gorro(0.62F, 0F, 0F, 0.36F));
        AJUSTES.put(EntityType.VEX, Ajuste.gorro(0.62F, 0F, 0F, 0.36F));
        AJUSTES.put(EntityType.AXOLOTL, Ajuste.gorro(0.42F, 0.25F, 0.15F, 0.36F));
        AJUSTES.put(EntityType.STRIDER, Ajuste.gorro(1.72F, 0F, 0F, 0.75F));
        AJUSTES.put(EntityType.WARDEN, Ajuste.gorro(2.95F, 0F, 0.1F, 1.0F));

        // Sin gorro: jefes, gigantes, Papá Noel (que ya lleva el suyo) y la bruja (su propio sombrero
        // se vuelve navideño con el paquete de recursos; un gorro encima del otro quedaba raro).
        EXCLUIDOS.addAll(List.of(EntityType.ENDER_DRAGON, EntityType.WITHER, EntityType.GHAST, EntityType.HAPPY_GHAST,
                EntityType.GIANT, EntityType.WANDERING_TRADER, EntityType.WITCH));
    }

    private static final ItemStack ITEM_GORRO = crearItem(MODELO_GORRO);
    private static final ItemStack ITEM_CUERNOS = crearItem(MODELO_CUERNOS);

    /** Jugadores que han cargado el paquete de recursos de Navidad. */
    private static final Set<UUID> CON_PAQUETE = new HashSet<>();
    /** Gorro de cada mob. */
    private static final Map<Mob, Display.ItemDisplay> GORROS = new IdentityHashMap<>();
    /** Las entidades gorro que existen ahora (para distinguirlas de gorros viejos guardados en disco). */
    private static final Set<Entity> VIVOS = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    /** Escala con la que se calculó cada gorro, para rehacerlo si la cría crece. */
    private static final Map<Mob, Float> ESCALAS = new IdentityHashMap<>();

    private GorrosNavidad() {
    }

    private static ItemStack crearItem(Identifier modelo) {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.ITEM_MODEL, modelo);
        return stack;
    }

    // ---- Estado del paquete por jugador ------------------------------------------------

    public static void paqueteCargado(ServerPlayer jugador) {
        if (CON_PAQUETE.add(jugador.getUUID())) {
            // Los gorros ya existentes no se le habían enviado: se recrean para que los vea.
            quitarTodos();
        }
    }

    public static void paqueteQuitado(UUID jugador) {
        CON_PAQUETE.remove(jugador);
    }

    public static void olvidarPaquetes() {
        CON_PAQUETE.clear();
        quitarTodos();
    }

    /** Llamado desde el mixin: ¿se le puede enviar este gorro a este jugador? */
    public static boolean puedeVer(ServerPlayer jugador) {
        return CON_PAQUETE.contains(jugador.getUUID());
    }

    // ---- Tick --------------------------------------------------------------------------

    public static void alTick(MinecraftServer server, int tick) {
        ConfigEvento config = PastaLandEventos.config();
        if (!GestorEvento.activo() || !config.gorrosActivos || CON_PAQUETE.isEmpty()) {
            if (!GORROS.isEmpty()) quitarTodos();
            return;
        }
        if (tick % 20 == 0) {
            buscarMobs(server, config);
        }
        actualizar();
    }

    /** Pone gorro a los mobs cercanos a jugadores con el paquete y lo quita a los que se alejaron. */
    private static void buscarMobs(MinecraftServer server, ConfigEvento config) {
        double radio = config.radioGorros;
        Set<Mob> cerca = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer jugador : level.players()) {
                if (!CON_PAQUETE.contains(jugador.getUUID())) continue;
                cerca.addAll(level.getEntitiesOfClass(Mob.class, jugador.getBoundingBox().inflate(radio), GorrosNavidad::admite));
            }
        }
        for (Iterator<Map.Entry<Mob, Display.ItemDisplay>> it = GORROS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, Display.ItemDisplay> e = it.next();
            if (!cerca.contains(e.getKey())) {
                VIVOS.remove(e.getValue());
                e.getValue().discard();
                ESCALAS.remove(e.getKey());
                it.remove();
            }
        }
        for (Mob mob : cerca) {
            if (GORROS.size() >= config.maxGorros) break;
            Float escala = ESCALAS.get(mob);
            if (escala != null && escala != tamano(mob)) {
                quitar(mob); // La cría ha crecido: se rehace con el tamaño nuevo.
            }
            if (!GORROS.containsKey(mob)) {
                ponerGorro(mob);
            }
        }
    }

    private static boolean admite(Mob mob) {
        return mob.isAlive() && !EXCLUIDOS.contains(mob.getType()) && !PapaNoel.es(mob);
    }

    private static Ajuste ajuste(Mob mob) {
        Ajuste a = AJUSTES.get(mob.getType());
        if (a != null) return a;
        // Mob sin ajuste propio (acuáticos, slimes, mobs nuevos…): gorro encima de su caja, centrado.
        float ancho = mob.getType().getDimensions().width();
        float alto = mob.getType().getDimensions().height();
        return Ajuste.gorro(alto, 0F, ancho > alto ? ancho * 0.3F : 0F, Mth.clamp(ancho * 0.75F, 0.25F, 1.2F));
    }

    private static void ponerGorro(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        Ajuste a = ajuste(mob);
        float tam = tamano(mob);
        // Las crías tienen la cabeza proporcionalmente más grande.
        float escala = a.escala() * tam * (mob.isBaby() ? 1.7F : 1F);

        Display.ItemDisplay gorro = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        gorro.addTag(ETIQUETA);
        gorro.setItemStack(a.cuernos() ? ITEM_CUERNOS : ITEM_GORRO);
        gorro.setItemTransform(ItemDisplayContext.NONE);
        // El modelo está centrado en el origen; se sube medio modelo para que el borde apoye en la cabeza.
        Quaternionf inclinacion = new Quaternionf().rotationZ(a.cuernos() ? 0F : (float) Math.toRadians(-8));
        gorro.setTransformation(new Transformation(
                new Vector3f(0F, escala * 0.5F - (a.cuernos() ? escala * 0.1F : escala * 0.06F), 0F),
                inclinacion,
                new Vector3f(escala, escala, escala),
                new Quaternionf()));
        gorro.setPosRotInterpolationDuration(INTERPOLACION);
        gorro.setViewRange(0.75F);
        colocar(gorro, mob, a);
        VIVOS.add(gorro);
        if (level.addFreshEntity(gorro)) {
            GORROS.put(mob, gorro);
            ESCALAS.put(mob, tam);
        } else {
            VIVOS.remove(gorro);
        }
    }

    private static void actualizar() {
        for (Iterator<Map.Entry<Mob, Display.ItemDisplay>> it = GORROS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, Display.ItemDisplay> e = it.next();
            Mob mob = e.getKey();
            Display.ItemDisplay gorro = e.getValue();
            if (!mob.isAlive() || mob.isRemoved() || gorro.isRemoved() || mob.level() != gorro.level()) {
                VIVOS.remove(gorro);
                gorro.discard();
                ESCALAS.remove(mob);
                it.remove();
                continue;
            }
            // Oculto si el mob es invisible o está durmiendo (el gorro quedaría flotando sobre la cama).
            boolean oculto = mob.isInvisible() || mob.isSleeping();
            gorro.setInvisible(oculto);
            colocar(gorro, mob, ajuste(mob));
        }
    }

    /** Tamaño del mob: atributo de escala por la escala de edad (las crías miden la mitad). */
    private static float tamano(Mob mob) {
        return mob.getScale() * mob.getAgeScale();
    }

    private static void colocar(Display.ItemDisplay gorro, Mob mob, Ajuste a) {
        float tam = tamano(mob);
        float cuerpo = mob.yBodyRot * Mth.DEG_TO_RAD;
        float cabeza = mob.getYHeadRot() * Mth.DEG_TO_RAD;
        double x = mob.getX() - Mth.sin(cuerpo) * a.cuello() * tam - Mth.sin(cabeza) * a.cabeza() * tam;
        double z = mob.getZ() + Mth.cos(cuerpo) * a.cuello() * tam + Mth.cos(cabeza) * a.cabeza() * tam;
        // Las crías tienen la cabeza proporcionalmente más grande: el gorro va un poco más alto.
        double y = mob.getY() + a.alto() * tam + (mob.isBaby() ? 0.07 : 0.0);
        gorro.snapTo(x, y, z, mob.getYHeadRot(), 0F);
    }

    private static void quitar(Mob mob) {
        Display.ItemDisplay gorro = GORROS.remove(mob);
        ESCALAS.remove(mob);
        if (gorro != null) {
            VIVOS.remove(gorro);
            gorro.discard();
        }
    }

    public static void quitarTodos() {
        GORROS.values().forEach(Entity::discard);
        GORROS.clear();
        VIVOS.clear();
        ESCALAS.clear();
    }

    public static int cantidad() {
        return GORROS.size();
    }

    /** Gorros que quedaron guardados en el mundo por un cierre inesperado: se eliminan al cargarse. */
    public static void alCargarEntidad(Entity entidad) {
        if (entidad instanceof Display.ItemDisplay && !VIVOS.contains(entidad) && entidad.getTags().contains(ETIQUETA)) {
            entidad.discard();
        }
    }
}

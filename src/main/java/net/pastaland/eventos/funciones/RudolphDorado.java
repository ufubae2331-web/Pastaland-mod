package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.pastaland.eventos.evento.GorrosNavidad;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Rudolph Dorado: muy de vez en cuando un potro que nace (o un caballo salvaje) es un reno especial,
 * más rápido y fuerte que los demás, con la nariz que brilla durante el evento.
 */
public final class RudolphDorado {

    public static final String ETIQUETA = "pastaland_rudolph";
    private static final String REVISADO = "pastaland_rudolph_revisado";
    private static final DustParticleOptions NARIZ = new DustParticleOptions(0xFF2020, 0.9F);
    /** ~17 bloques/s (vanilla máx. 14,5). */
    public static final double VELOCIDAD = 0.3375; // el máximo de un caballo vanilla (antes 0.4: decidía las carreras)
    /** ~7 bloques de salto (vanilla máx. 5,3). */
    public static final double SALTO = 1.0; // máximo vanilla
    /** 20 corazones (vanilla máx. 15). */
    public static final double VIDA = 30.0; // máximo vanilla
    private static final DustParticleOptions ESTELA = new DustParticleOptions(0xFFC832, 1.6F);
    private static final java.util.Map<Horse, Vec3> ULTIMA_POS = new java.util.WeakHashMap<>();
    private static final java.util.Map<Horse, Double> VEL = new java.util.WeakHashMap<>();
    private static final java.util.Map<Horse, Vec3> DIR = new java.util.WeakHashMap<>();
    private static final Set<Horse> CARGADOS = Collections.newSetFromMap(new IdentityHashMap<>());

    private RudolphDorado() {
    }

    public static void alCargarEntidad(Entity e) {
        if (!(e instanceof Horse caballo)) return;
        if (caballo.getTags().contains(ETIQUETA)) {
            CARGADOS.add(caballo);
            // Los de versiones anteriores superaban vanilla: se bajan al máximo.
            fijar(caballo.getAttribute(Attributes.MOVEMENT_SPEED), VELOCIDAD);
            fijar(caballo.getAttribute(Attributes.JUMP_STRENGTH), SALTO);
            fijar(caballo.getAttribute(Attributes.MAX_HEALTH), VIDA);
            if (caballo.getHealth() > VIDA) caballo.setHealth((float) VIDA);
            return;
        }
        if (caballo.getTags().contains(REVISADO) || !GestorEvento.activo() || !PastaLandEventos.config().rudolphDorado) return;
        // Solo potros recién nacidos o caballos salvajes, nunca el caballo domado de alguien.
        if (caballo.isTamed() && !caballo.isBaby()) return;
        caballo.addTag(REVISADO);
        if (caballo.getRandom().nextDouble() < PastaLandEventos.config().rudolphDoradoProbabilidad) {
            Piezas.despues(() -> { if (!caballo.isRemoved()) convertir(caballo); }); // Fuera de la carga del chunk.
        }
    }

    public static void convertir(Horse caballo) {
        caballo.addTag(ETIQUETA);
        caballo.addTag(REVISADO);
        caballo.setCustomName(Component.literal("Rudolph Dorado").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        // El máximo de vanilla (0,3375 · 1,0 · 30).
        fijar(caballo.getAttribute(Attributes.MOVEMENT_SPEED), VELOCIDAD);
        fijar(caballo.getAttribute(Attributes.JUMP_STRENGTH), SALTO);
        fijar(caballo.getAttribute(Attributes.MAX_HEALTH), VIDA);
        ponerPelaje(caballo);
        GorrosNavidad.refrescar(caballo);
        caballo.setHealth(caballo.getMaxHealth());
        caballo.setPersistenceRequired();
        CARGADOS.add(caballo);
        if (caballo.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, caballo.getX(), caballo.getY() + 1.2, caballo.getZ(), 50, 0.6, 0.8, 0.6, 0.3);
            for (var j : level.players()) {
                if (j.distanceToSqr(caballo) < 48 * 48) {
                    j.sendSystemMessage(net.pastaland.eventos.evento.GestorEvento.prefijo().append(Component.literal(
                            "✨ ¡Ha aparecido un Rudolph Dorado cerca de ti! Es más rápido y fuerte que cualquier reno.").withStyle(ChatFormatting.GOLD)));
                }
            }
        }
    }

    /**
     * Pelaje dorado: armadura de caballo con un aspecto propio del paquete de recursos (equipo
     * "pastaland:rudolph_dorado"), así solo este caballo se ve dorado. Lleva maldición de ligamiento para
     * que no se pueda quitar en supervivencia. Si el caballo llevaba otra armadura, la suelta.
     */
    public static ItemStack pelaje() {
        ItemStack s = new ItemStack(Items.GOLDEN_HORSE_ARMOR);
        s.set(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.BODY)
                .setEquipSound(SoundEvents.HORSE_ARMOR)
                .setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("pastaland", "rudolph_dorado")))
                .setAllowedEntities(EntityType.HORSE)
                .setCanBeSheared(false)
                .build());
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Pelaje de Rudolph Dorado").withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
        s.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(etiquetaPelaje()));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        return s;
    }

    private static net.minecraft.nbt.CompoundTag etiquetaPelaje() {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putBoolean("pastaland_pelaje_rudolph", true);
        return t;
    }

    private static boolean esPelaje(ItemStack s) {
        var d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getBooleanOr("pastaland_pelaje_rudolph", false);
    }

    private static void ponerPelaje(Horse caballo) {
        ItemStack actual = caballo.getItemBySlot(EquipmentSlot.BODY);
        if (esPelaje(actual)) return;
        if (!actual.isEmpty() && caballo.level() instanceof ServerLevel level) caballo.spawnAtLocation(level, actual);
        ItemStack p = pelaje();
        caballo.level().registryAccess().lookup(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .flatMap(r -> r.get(Enchantments.BINDING_CURSE))
                .ifPresent(e -> p.enchant(e, 1));
        caballo.setItemSlot(EquipmentSlot.BODY, p);
        caballo.setDropChance(EquipmentSlot.BODY, 0F);
    }

    private static void fijar(AttributeInstance a, double valor) {
        if (a != null) a.setBaseValue(valor);
    }

    public static void alDescargarEntidad(Entity e) {
        if (e instanceof Horse h) CARGADOS.remove(h);
    }

    /** Nariz brillante y destellos dorados mientras dura el evento. */
    /** Partículas de la estela en un punto, forzadas para que se vean aunque el jugador vaya a toda velocidad. */
    private static void estela(ServerLevel level, Vec3 p) {
        for (var j : level.players()) {
            if (j.distanceToSqr(p) > 64 * 64) continue;
            level.sendParticles(j, ESTELA, true, true, p.x, p.y + 0.5, p.z, 3, 0.2, 0.25, 0.2, 0.0);
            level.sendParticles(j, ParticleTypes.WAX_ON, true, true, p.x, p.y + 0.9, p.z, 1, 0.15, 0.2, 0.15, 0.0);
        }
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (CARGADOS.isEmpty() || !GestorEvento.activo()) return;
        for (Horse h : java.util.List.copyOf(CARGADOS)) {
            if (h.isRemoved() || !(h.level() instanceof ServerLevel level)) {
                CARGADOS.remove(h);
                continue;
            }
            if (tick % 40 == 0 && h.getItemBySlot(EquipmentSlot.BODY).isEmpty()) ponerPelaje(h);
            // Estela dorada continua. Si alguien lo monta, el servidor ve al caballo algo por detrás de donde lo
            // ve el jinete (unos 2-3 ticks de movimiento), así que todo se adelanta según su velocidad.
            Vec3 antes = ULTIMA_POS.put(h, h.position());
            Vec3 adelanto = Vec3.ZERO;
            if (antes != null) {
                double d = antes.distanceTo(h.position());
                double v = VEL.merge(h, d, (viejo, nuevo) -> viejo * 0.7 + nuevo * 0.3);
                if (d > 0.08 && d < 8) DIR.put(h, h.position().subtract(antes).normalize());
                Vec3 dir = DIR.getOrDefault(h, Vec3.ZERO);
                if (h.getControllingPassenger() != null) adelanto = dir.scale(v * 4.0);
                if (v > 0.06 && d < 8) {
                    // Desde la grupa hacia atrás, cubriendo lo recorrido en este tick.
                    Vec3 hasta = h.position().add(adelanto).subtract(dir.scale(1.3));
                    Vec3 desde = hasta.subtract(dir.scale(Math.max(d, v)));
                    int pasos = Math.max(1, (int) Math.ceil(Math.max(d, v) / 0.4));
                    for (int i = 0; i < pasos; i++) estela(level, desde.lerp(hasta, (double) i / pasos));
                    if (tick % 2 == 0) {
                        level.sendParticles(ParticleTypes.END_ROD, hasta.x, hasta.y + 0.6, hasta.z, 1, 0.1, 0.1, 0.1, 0.01);
                    }
                }
            }
            if (tick % 4 != 0) continue;
            float yaw = h.getYHeadRot() * Mth.DEG_TO_RAD;
            float esc = h.getAgeScale();
            Vec3 nariz = h.position().add(adelanto).add(-Mth.sin(yaw) * 1.3 * esc, 1.75 * esc, Mth.cos(yaw) * 1.3 * esc);
            level.sendParticles(NARIZ, nariz.x, nariz.y, nariz.z, 2, 0.04, 0.04, 0.04, 0.0);
            if (tick % 8 == 0) {
                // Aura de destellos dorados.
                Vec3 c = h.position().add(adelanto);
                level.sendParticles(ParticleTypes.WAX_OFF, c.x, c.y + 1.2 * esc, c.z, 3, 0.6, 0.6, 0.6, 0.0);
                level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1.0 * esc, c.z, 1, 0.7, 0.5, 0.7, 0.005);
            }
        }
    }
}

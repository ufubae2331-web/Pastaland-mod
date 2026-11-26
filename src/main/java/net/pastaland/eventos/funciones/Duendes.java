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
            e.discard(); // Al terminar el evento, los duendes vuelven al Polo Norte.
            return;
        }
        CARGADOS.add((Villager) e);
    }

    public static void alDescargarEntidad(Entity e) {
        if (e instanceof Villager v) CARGADOS.remove(v);
    }

    public static void alTick(MinecraftServer server, int tick) {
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
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, sitio.x, sitio.y + 0.6, sitio.z, 20, 0.4, 0.4, 0.4, 0.0);
        level.playSound(null, BlockPos.containing(sitio), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1F, 1.8F);
    }

    private static void despedir(Villager d) {
        if (d.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD, d.getX(), d.getY() + 0.5, d.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
        }
        CARGADOS.remove(d);
        d.discard();
    }

    // ---- Encargos -------------------------------------------------------------------------

    /** Clic derecho a un duende: si lleva lo que pide, entrega; si no, el duende dice qué necesita. */
    public static boolean alInteractuar(ServerPlayer j, Entity e) {
        if (!es(e)) return false;
        Villager d = (Villager) e;
        if (!activos()) return true;
        Encargo enc = encargo(d);
        Component que = Calendario.describir(List.of(new ItemStack(enc.item(), enc.cantidad())));
        String clave = Misiones.hoy() + "|" + d.getUUID();
        Set<String> hechos = DatosEvento.get().encargos.computeIfAbsent(j.getUUID().toString(), k -> new HashSet<>());
        if (hechos.contains(clave)) {
            decir(j, Component.literal("¡Gracias otra vez! Vuelve mañana, seguro que necesito otra cosa.").withStyle(ChatFormatting.WHITE));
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

    public static int cantidad() {
        return CARGADOS.size();
    }
}

package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Krampus Gigante: el jefe de Nochevieja. Un Krampus enorme que hay que derrotar entre todos.
 * <ul>
 *   <li>Lluvia de carbón: marca el suelo bajo los jugadores y explota un momento después (se puede esquivar).</li>
 *   <li>Pisotón: empuja y daña a quien esté pegado a él.</li>
 *   <li>Diablillos: llama a Krampus pequeños.</li>
 *   <li>Con media vida se enfada: más rápido y más ataques.</li>
 * </ul>
 * No rompe bloques ni explota. Al morir, cada uno recibe premios según el daño que hizo.
 */
public final class KrampusGigante {

    public static final String ETIQUETA = "pastaland_krampus_gigante";
    private static final DustParticleOptions BRASA = new DustParticleOptions(0xFF4A10, 1.6F);
    private static final DustParticleOptions NIEBLA = new DustParticleOptions(0x9A1010, 2.5F);
    /** Ticks que vive antes de escaparse si nadie lo derrota. */
    private static final int VIDA_MAXIMA = 20 * 60 * 25;

    private record Golpe(ServerLevel level, Vec3 pos, int[] quedan) {
    }

    private static Creeper jefe;
    private static ServerBossEvent barra;
    private static int edad = 0;
    /** -1 = sin aviso; >0 = ticks que faltan para que aparezca. */
    private static int aviso = -1;
    private static final Map<UUID, Float> DANO = new HashMap<>();
    private static final List<Golpe> GOLPES = new ArrayList<>();

    private KrampusGigante() {
    }

    public static boolean es(Entity e) {
        return e instanceof Creeper && e.getTags().contains(ETIQUETA);
    }

    public static boolean enCurso() {
        return jefe != null || aviso > 0;
    }

    // ---- Tick ------------------------------------------------------------------------------

    public static void alTick(MinecraftServer server, int tick) {
        if (jefe == null && aviso < 0) {
            if (tick % 200 == 0) quizaEmpezar(server);
            return;
        }
        if (aviso > 0) {
            if (--aviso == 0) {
                aviso = -1;
                aparecer(server);
            } else if (aviso % 20 == 0 && aviso <= 100) {
                for (ServerPlayer j : server.getPlayerList().getPlayers()) Premios.sonar(j, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1F, 0.5F);
            }
            return;
        }
        if (jefe.isRemoved() || jefe.getHealth() <= 0) {
            // La muerte la gestiona alMorir; si desaparece vivo (por ejemplo, todos se alejaron), se escapa.
            terminar(server, jefe.getHealth() > 0 ? "El Krampus Gigante se ha esfumado." : null);
            return;
        }
        edad++;
        jefe.setSwellDir(-1); // Nunca explota.
        ServerLevel level = (ServerLevel) jefe.level();
        float vida = jefe.getHealth() / jefe.getMaxHealth();
        barra.setProgress(vida);
        boolean furioso = vida < 0.5F;
        if (furioso && barra.getColor() != BossEvent.BossBarColor.RED) {
            barra.setColor(BossEvent.BossBarColor.RED);
            barra.setName(Component.literal("😈 Krampus Gigante · ¡FURIOSO!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            AttributeInstance vel = jefe.getAttribute(Attributes.MOVEMENT_SPEED);
            if (vel != null) vel.setBaseValue(0.38);
            level.playSound(null, jefe.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3F, 0.6F);
        }
        if (tick % 20 == 0) actualizarBarra(level);
        level.sendParticles(NIEBLA, jefe.getX(), jefe.getY() + 2, jefe.getZ(), 3, 1.2, 1.5, 1.2, 0.0);

        if (edad % (furioso ? 25 : 40) == 0) lluviaDeCarbon(level);
        if (edad % 160 == 0) pisoton(level);
        if (edad % 300 == 0) diablillos(level);
        tickGolpes();
        if (edad > VIDA_MAXIMA) terminar(server, "El Krampus Gigante se cansó y volvió a las montañas… ¡el año que viene será!");
    }

    private static void quizaEmpezar(MinecraftServer server) {
        if (!GestorEvento.activo() || !PastaLandEventos.config().krampusGigante) return;
        var ahora = PastaLandEventos.config().ahora();
        if (ahora.getMonthValue() != 12 || ahora.getDayOfMonth() != 31) return;
        if (ahora.getHour() < PastaLandEventos.config().krampusGiganteHora) return;
        if (DatosEvento.get().krampusGiganteAno == ahora.getYear() || server.getPlayerList().getPlayers().isEmpty()) return;
        empezar(server);
    }

    /** Anuncia al jefe y lo hace aparecer en 30 segundos. Devuelve un error o null. */
    public static String empezar(MinecraftServer server) {
        if (enCurso()) return "El Krampus Gigante ya está en marcha.";
        if (server.overworld().players().isEmpty()) return "No hay nadie en el Overworld.";
        DatosEvento.get().krampusGiganteAno = PastaLandEventos.config().ahora().getYear();
        DatosEvento.marcar();
        aviso = 20 * 30;
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(j, Component.literal("😈 Se acerca el Krampus Gigante").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal("Llega en 30 segundos. ¡Preparaos!").withStyle(ChatFormatting.WHITE));
            Premios.sonar(j, SoundEvents.WITHER_SPAWN, 0.6F, 0.6F);
        }
        return null;
    }

    private static void aparecer(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<ServerPlayer> jugadores = level.players().stream().filter(p -> !p.isSpectator()).toList();
        if (jugadores.isEmpty()) return;
        ServerPlayer centro = jugadores.get(level.getRandom().nextInt(jugadores.size()));
        Vec3 sitio = Regalos.buscarSitio(level, centro, 12, 20);
        if (sitio == null) sitio = centro.position();
        Creeper c = EntityType.CREEPER.create(level, EntitySpawnReason.EVENT);
        if (c == null) return;
        c.snapTo(sitio.x, sitio.y, sitio.z, level.getRandom().nextFloat() * 360F, 0F);
        c.addTag(ETIQUETA);
        c.setCustomName(Component.literal("Krampus Gigante").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        c.setPersistenceRequired();
        int cerca = (int) level.players().stream().filter(p -> p.distanceToSqr(centro) < 64 * 64).count();
        fijar(c, Attributes.SCALE, 3.5);
        fijar(c, Attributes.MAX_HEALTH, Math.min(1024, 250 + 120 * cerca));
        fijar(c, Attributes.ARMOR, 8);
        fijar(c, Attributes.KNOCKBACK_RESISTANCE, 1.0);
        fijar(c, Attributes.MOVEMENT_SPEED, 0.3);
        fijar(c, Attributes.FOLLOW_RANGE, 48);
        c.setHealth(c.getMaxHealth());
        c.setTarget(centro);
        Piezas.registrar(c); // Temporal: nunca se guarda en el mundo (un reinicio no deja un creeper gigante suelto).
        Piezas.anadir(level, c);
        jefe = c;
        edad = 0;
        DANO.clear();
        barra = new ServerBossEvent(Component.literal("😈 Krampus Gigante").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
        barra.setDarkenScreen(true);
        actualizarBarra(level);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, sitio.x, sitio.y + 2, sitio.z, 2, 1, 1, 1, 0);
        level.sendParticles(NIEBLA, sitio.x, sitio.y + 2, sitio.z, 120, 2, 2, 2, 0);
        level.playSound(null, BlockPos.containing(sitio), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 4F, 0.5F);
        level.playSound(null, BlockPos.containing(sitio), SoundEvents.CHAIN_FALL, SoundSource.HOSTILE, 3F, 0.5F);
        level.getServer().getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(Component.literal(
                "😈 ¡El Krampus Gigante apareció cerca de " + centro.getGameProfile().name() + "! Todos a defender PastaLand.")
                .withStyle(ChatFormatting.RED)), false);
    }

    private static void fijar(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    private static void actualizarBarra(ServerLevel level) {
        for (ServerPlayer j : List.copyOf(barra.getPlayers())) {
            if (j.isRemoved() || j.level() != level || j.distanceToSqr(jefe) > 80 * 80) barra.removePlayer(j);
        }
        for (ServerPlayer j : level.players()) {
            if (j.distanceToSqr(jefe) <= 64 * 64) barra.addPlayer(j);
        }
    }

    // ---- Ataques -----------------------------------------------------------------------------

    private static List<ServerPlayer> objetivos(ServerLevel level, double radio) {
        return level.players().stream().filter(p -> !p.isSpectator() && !p.isCreative() && p.distanceToSqr(jefe) <= radio * radio).toList();
    }

    private static void lluviaDeCarbon(ServerLevel level) {
        List<ServerPlayer> lista = new ArrayList<>(objetivos(level, 32));
        java.util.Collections.shuffle(lista);
        for (ServerPlayer j : lista.subList(0, Math.min(3, lista.size()))) {
            GOLPES.add(new Golpe(level, j.position(), new int[]{30}));
            level.playSound(null, j.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1F, 0.7F);
        }
    }

    private static void tickGolpes() {
        for (Iterator<Golpe> it = GOLPES.iterator(); it.hasNext(); ) {
            Golpe g = it.next();
            Vec3 p = g.pos();
            if (--g.quedan()[0] > 0) {
                // Círculo de brasas: aviso de dónde va a caer.
                if (g.quedan()[0] % 3 == 0) {
                    for (int i = 0; i < 12; i++) {
                        double a = i * Math.PI / 6;
                        g.level().sendParticles(BRASA, p.x + Math.cos(a) * 2.2, p.y + 0.15, p.z + Math.sin(a) * 2.2, 1, 0, 0, 0, 0);
                    }
                }
                continue;
            }
            it.remove();
            g.level().sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 0.5, p.z, 25, 0.8, 0.5, 0.8, 0.02);
            g.level().explode(jefe, p.x, p.y + 0.2, p.z, 2.2F, Level.ExplosionInteraction.NONE);
        }
    }

    private static void pisoton(ServerLevel level) {
        List<ServerPlayer> cerca = objetivos(level, 7);
        if (cerca.isEmpty()) return;
        level.playSound(null, jefe.blockPosition(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 2F, 0.5F);
        level.sendParticles(ParticleTypes.EXPLOSION, jefe.getX(), jefe.getY() + 0.3, jefe.getZ(), 8, 3, 0.2, 3, 0);
        DamageSource fuente = level.damageSources().mobAttack(jefe);
        for (ServerPlayer j : cerca) {
            Vec3 dir = j.position().subtract(jefe.position()).normalize();
            j.hurtServer(level, fuente, 5F);
            j.push(dir.x * 1.6, 0.7, dir.z * 1.6);
            j.hurtMarked = true;
        }
    }

    private static void diablillos(ServerLevel level) {
        List<ServerPlayer> lista = objetivos(level, 40);
        if (lista.isEmpty()) return;
        for (int i = 0; i < 2; i++) {
            Creeper c = Krampus.aparecer(lista.get(level.getRandom().nextInt(lista.size())), 5, 9);
            if (c != null) fijar(c, Attributes.SCALE, 0.65);
        }
        level.playSound(null, jefe.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2F, 0.7F);
    }

    // ---- Daño y final --------------------------------------------------------------------------

    public static void alDanar(LivingEntity e, DamageSource fuente, float dano) {
        if (e != jefe || !(fuente.getEntity() instanceof ServerPlayer j)) return;
        DANO.merge(j.getUUID(), dano, Float::sum);
        DatosEvento.get().nombres.put(j.getUUID().toString(), j.getGameProfile().name());
    }

    public static void alMorir(LivingEntity e) {
        if (e != jefe || !(e.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        Vec3 p = e.position();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 2, p.z, 4, 2, 2, 2, 0);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.x, p.y + 3, p.z, 200, 2, 3, 2, 0.6);
        level.playSound(null, BlockPos.containing(p), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 2F, 1F);
        recompensar(server);
        terminar(server, null);
    }

    private static void recompensar(MinecraftServer server) {
        float total = (float) DANO.values().stream().mapToDouble(Float::doubleValue).sum();
        if (total <= 0) return;
        List<Map.Entry<UUID, Float>> orden = DANO.entrySet().stream()
                .sorted(Map.Entry.<UUID, Float>comparingByValue(Comparator.reverseOrder())).toList();
        DatosEvento d = DatosEvento.get();
        d.krampusGiganteDano.clear();
        for (int i = 0; i < orden.size(); i++) {
            String id = orden.get(i).getKey().toString();
            float parte = orden.get(i).getValue() / total;
            int dano = Math.round(orden.get(i).getValue());
            d.krampusGiganteDano.put(id, dano);
            List<ItemStack> premio = new ArrayList<>(List.of(new ItemStack(Items.FIREWORK_ROCKET, 8), new ItemStack(Items.GOLDEN_APPLE, 2),
                    new ItemStack(Items.EMERALD, 6), new ItemStack(Items.DIAMOND, Math.min(5, 1 + Math.round(parte * 8)))));
            if (i == 0) {
                premio.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
                premio.add(cuerno(PastaLandEventos.config().ahora().getYear()));
            }
            Lugares.entregar(server, id, Premios.saco("Botín del Krampus Gigante", premio));
            ServerPlayer j = server.getPlayerList().getPlayer(orden.get(i).getKey());
            if (j != null) {
                Estadisticas.sumar(j, Estadisticas.KRAMPUS_GIGANTE, dano);
                BuenosMalos.ajustar(j.getUUID(), j.getGameProfile().name(), true, 5);
            }
        }
        DatosEvento.marcar();
        StringBuilder podio = new StringBuilder();
        for (int i = 0; i < Math.min(3, orden.size()); i++) {
            podio.append(i == 0 ? "🥇 " : i == 1 ? "  🥈 " : "  🥉 ").append(Lugares.nombre(orden.get(i).getKey().toString()))
                    .append(" (").append(Math.round(orden.get(i).getValue() * 100 / total)).append("%)");
        }
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("😈 ¡El Krampus Gigante fue derrotado! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(podio.toString()).withStyle(ChatFormatting.WHITE)), false);
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(j, Component.literal("¡Victoria!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("PastaLand derrotó al Krampus Gigante").withStyle(ChatFormatting.WHITE));
        }
    }

    private static ItemStack cuerno(int ano) {
        ItemStack s = new ItemStack(Items.GOAT_HORN);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Cuerno del Krampus Gigante")
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.DARK_RED).withBold(true)));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Para quien más daño le hizo · Nochevieja " + ano).withStyle(ChatFormatting.GOLD),
                Component.literal("PastaLand").withStyle(ChatFormatting.GRAY))));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    private static void terminar(MinecraftServer server, String mensaje) {
        if (barra != null) barra.removeAllPlayers();
        barra = null;
        if (jefe != null && jefe.isAlive()) Piezas.quitar(jefe);
        jefe = null;
        GOLPES.clear();
        aviso = -1;
        if (mensaje != null) {
            server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(Component.literal("😈 " + mensaje)
                    .withStyle(ChatFormatting.GRAY)), false);
        }
    }

    /** Para el OP o al apagar: quita al jefe sin premios. */
    public static void cancelar(MinecraftServer server) {
        if (enCurso()) terminar(server, "El Krampus Gigante se ha retirado.");
    }
}

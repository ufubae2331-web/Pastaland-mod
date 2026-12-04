package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Noche del Krampus: algunas noches del evento los Creepers-Krampus salen en grupo, con niebla roja y
 * ruido de cadenas. Quien sobrevive hasta el amanecer recibe un regalo de Papá Noel.
 */
public final class Krampus {

    public static final String ETIQUETA = "pastaland_krampus";
    private static final DustParticleOptions NIEBLA = new DustParticleOptions(0x9A1010, 2.2F);

    private static boolean activa = false;
    private static long diaDecidido = -1;
    private static final Set<UUID> PARTICIPANTES = new HashSet<>();
    private static final Set<UUID> CAIDOS = new HashSet<>();
    /** Krampus que mató cada uno esta noche: el regalo es para quien plantó cara, no para quien se encerró. */
    private static final java.util.Map<UUID, Integer> MATADOS = new java.util.HashMap<>();
    private static final int MINIMO = 2;
    private static long horaAntes = -1;
    private static boolean durmieron;

    private Krampus() {
    }

    public static boolean activa() {
        return activa;
    }

    /** Hace aparecer un Krampus (Creeper) cerca del jugador. */
    public static Creeper aparecer(ServerPlayer jugador, int min, int max) {
        if (!(jugador.level() instanceof ServerLevel level)) return null;
        Vec3 sitio = Regalos.buscarSitio(level, jugador, min, max);
        if (sitio == null) return null;
        Creeper c = EntityType.CREEPER.create(level, EntitySpawnReason.EVENT);
        if (c == null) return null;
        c.snapTo(sitio.x, sitio.y, sitio.z, level.getRandom().nextFloat() * 360F, 0F);
        c.addTag(ETIQUETA);
        c.setTarget(jugador);
        level.addFreshEntity(c);
        level.sendParticles(NIEBLA, sitio.x, sitio.y + 1, sitio.z, 30, 0.4, 0.8, 0.4, 0.0);
        level.playSound(null, BlockPos.containing(sitio), SoundEvents.CHAIN_FALL, SoundSource.HOSTILE, 1.5F, 0.6F);
        return c;
    }

    public static void empezar(MinecraftServer server) {
        if (activa) return;
        activa = true;
        PARTICIPANTES.clear();
        CAIDOS.clear();
        MATADOS.clear();
        durmieron = false;
        ServerLevel level = server.overworld();
        diaDecidido = level.getDayTime() / 24000;
        for (ServerPlayer j : level.players()) PARTICIPANTES.add(j.getUUID());
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(j, Component.literal("😈 La Noche del Krampus 😈").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal("Sobrevive hasta el amanecer").withStyle(ChatFormatting.RED));
            Premios.sonar(j, SoundEvents.WITHER_SPAWN, 0.5F, 0.6F);
        }
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("😈 ¡Esta noche sale el Krampus! Quien derrote al menos " + MINIMO
                        + " y sobreviva hasta el amanecer recibirá un regalo de Papá Noel (si alguien duerme, no hay regalos).")
                        .withStyle(ChatFormatting.RED)), false);
    }

    /** Un jugador mató a un Krampus (creeper con la etiqueta). */
    public static void alMatar(net.minecraft.world.entity.Entity asesino, net.minecraft.world.entity.Entity victima) {
        if (!activa || !(asesino instanceof ServerPlayer j) || !victima.getTags().contains(ETIQUETA)) return;
        int n = MATADOS.merge(j.getUUID(), 1, Integer::sum);
        if (n == MINIMO) j.displayClientMessage(Component.literal("😈 " + n + " Krampus derrotados: si sobrevives, tendrás regalo").withStyle(ChatFormatting.GOLD), true);
    }

    public static void alMorir(ServerPlayer jugador) {
        if (activa) CAIDOS.add(jugador.getUUID());
    }

    public static void alTick(MinecraftServer server, int tick) {
        ServerLevel level = server.overworld();
        long hora = level.getDayTime() % 24000;
        long dia = level.getDayTime() / 24000;
        boolean noche = hora >= 13000 && hora < 23000;
        // Un salto de hora (alguien durmió o /time set) acaba la noche sin regalos.
        long abs = level.getDayTime();
        if (activa && horaAntes >= 0 && abs - horaAntes > 100) durmieron = true;
        horaAntes = abs;

        if (!activa) {
            // Al anochecer se decide si esta noche es del Krampus.
            if (noche && dia != diaDecidido && GestorEvento.activo() && PastaLandEventos.config().nocheKrampus) {
                diaDecidido = dia;
                if (level.getRandom().nextDouble() < PastaLandEventos.config().nocheKrampusProbabilidad) empezar(server);
            }
            return;
        }
        if (!noche || !GestorEvento.activo()) {
            terminar(server);
            return;
        }
        for (ServerPlayer j : level.players()) {
            if (j.gameMode() != GameType.SURVIVAL && j.gameMode() != GameType.ADVENTURE) continue;
            PARTICIPANTES.add(j.getUUID());
            if (tick % 10 == 0) {
                level.sendParticles(j, NIEBLA, false, false, j.getX(), j.getY() + 1, j.getZ(), 6, 8, 2, 8, 0.0);
            }
            if (tick % 160 == j.getId() % 160) {
                level.playSound(null, j.blockPosition().offset(j.getRandom().nextInt(17) - 8, 0, j.getRandom().nextInt(17) - 8),
                        SoundEvents.CHAIN_HIT, SoundSource.HOSTILE, 1.2F, 0.5F);
            }
            if (tick % 400 == j.getId() % 400) {
                int cerca = level.getEntitiesOfClass(Creeper.class, j.getBoundingBox().inflate(32), c -> c.getTags().contains(ETIQUETA)).size();
                if (cerca < 5) {
                    aparecer(j, 14, 24);
                    if (j.getRandom().nextBoolean()) aparecer(j, 14, 24);
                }
            }
        }
    }

    private static void terminar(MinecraftServer server) {
        activa = false;
        ServerLevel level = server.overworld();
        for (Creeper c : level.getEntities(EntityType.CREEPER, c -> c.getTags().contains(ETIQUETA))) {
            level.sendParticles(NIEBLA, c.getX(), c.getY() + 1, c.getZ(), 20, 0.3, 0.6, 0.3, 0.0);
            c.discard();
        }
        int premiados = 0;
        for (UUID id : durmieron ? Set.<UUID>of() : PARTICIPANTES) {
            ServerPlayer j = server.getPlayerList().getPlayer(id);
            if (j == null || CAIDOS.contains(id) || MATADOS.getOrDefault(id, 0) < MINIMO) continue;
            premiados++;
            Premios.dar(j, Premios.saco("Regalo de Papá Noel por sobrevivir", Premios.contenidoRegalo(j.getRandom())));
            GestorEvento.titulo(j, Component.literal("☀ ¡Has sobrevivido!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Papá Noel te ha dejado un regalo").withStyle(ChatFormatting.WHITE));
        }
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal(durmieron ? "💤 Alguien durmió: el Krampus se fue sin dejar regalos."
                        : "☀ Amanece y el Krampus se esconde. " + premiados + " jugador(es) le plantaron cara y reciben un regalo.")
                        .withStyle(ChatFormatting.GOLD)), false);
        PARTICIPANTES.clear();
        CAIDOS.clear();
        MATADOS.clear();
        durmieron = false;
    }

    public static List<String> estado() {
        return List.of(activa ? "en curso" : "no");
    }
}

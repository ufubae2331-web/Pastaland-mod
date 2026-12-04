package net.pastaland.eventos.krampus;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.Krampus;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * El Krampus, jefe final de la Pesadilla. Su "cuerpo" es un husk invisible (para la vida, los golpes y el
 * caminar) y lo que se ve es el {@link Modelo} 3D montado encima.
 * <p>
 * Ataques (todos avisan antes con la animación, se pueden esquivar):
 * <ul>
 *   <li><b>Zarpazo</b> (cuerpo a cuerpo): levanta la vara sobre la cabeza y golpea delante de él.</li>
 *   <li><b>Latigazo de cadena</b> (media distancia): barre con la cadena y arrastra hacia él.</li>
 *   <li><b>Salto aplastante</b>: marca dónde va a caer y cae encima (contra quien se aleja).</li>
 *   <li><b>Lluvia de carbón</b> (fase 2+): bloques de carbón caen del cielo sobre círculos de brasas.</li>
 *   <li><b>Rugido</b>: al cambiar de fase; llama a sus diablillos y apaga la luz (oscuridad).</li>
 *   <li><b>Embestida</b> (fase 3): carga en línea recta.</li>
 * </ul>
 * Fases: 100-66 % normal, 66-33 % enfadado (más rápido, lluvia de carbón), &lt;33 % desesperado (embestidas,
 * oscuridad cada poco, ataques más seguidos).
 */
public final class Jefe {

    public static final String ETIQUETA = "pastaland_krampus_jefe";
    private static final DustParticleOptions BRASA = new DustParticleOptions(0xFF4A10, 1.5F);
    private static final DustParticleOptions SANGRE = new DustParticleOptions(0x8A0000, 2.2F);
    private static final int ALTURA_CAIDA = 42;
    /** Vida fija: lo que cambia con el número de jugadores es cuánto le entra cada golpe (ver {@link #escalarDano}). */
    private static final float VIDA = 1000F;
    /** Vida "real" que tiene para un jugador solo; cada jugador más le suma un 75 %.
     * (Probado con bots: con 480 un jugador con espada de diamante lo mataba en menos de un minuto.) */
    private static final float VIDA_SOLO = 750F;

    enum Estado { CAYENDO, ATERRIZADO, RUGIENDO, LUCHANDO, ATACANDO, MURIENDO, FIN }

    private enum Ataque { ZARPAZO, LATIGAZO, SALTO, EMBESTIDA, RUGIDO }

    private final ServerLevel level;
    final Husk cuerpo;
    private final Modelo modelo;
    private final ServerBossEvent barra;
    final Map<UUID, Float> dano = new HashMap<>();
    private final List<Caida> caidas = new ArrayList<>();

    private Estado estado = Estado.CAYENDO;
    private int t = 0;          // ticks en el estado actual
    private int vida = 0;       // ticks desde que apareció
    private int fase = 1;
    private Ataque ataque;
    private int duracion;
    private boolean golpeHecho;
    private ServerPlayer objetivo;
    private Vec3 destino;        // del salto o la embestida
    private Vec3 origen;
    private int enfriamiento = 40;
    private int proximaLluvia = 200;
    private int proximoTic = 60;
    private int ticFin = -1;
    private float ticLado = 1;
    private int proximaMusica = 0;      // vida en la que se vuelve a lanzar la música
    private int proximoResoplido = 80;
    private final java.util.Set<UUID> conMusica = new java.util.HashSet<>();
    private int luchadores = 1;
    private float multiplicador = VIDA / VIDA_SOLO;
    private static final DustParticleOptions AVISO = new DustParticleOptions(0xFF1E00, 1.2F);

    private record Caida(Vec3 pos, Display.BlockDisplay bloque, int[] quedan) {
    }

    private Jefe(ServerLevel level, Husk cuerpo, Modelo modelo, ServerBossEvent barra) {
        this.level = level;
        this.cuerpo = cuerpo;
        this.modelo = modelo;
        this.barra = barra;
    }

    /** Aparece cayendo del cielo en {@code pos}. */
    public static Jefe aparecer(ServerLevel level, Vec3 pos, int jugadores) {
        Husk h = EntityType.HUSK.create(level, EntitySpawnReason.EVENT);
        if (h == null) return null;
        h.snapTo(pos.x, pos.y, pos.z, 180F, 0F);
        h.setYBodyRot(180F);
        h.setYHeadRot(180F);
        h.addTag(ETIQUETA);
        h.setCustomName(Component.literal("Krampus"));
        h.setSilent(true);
        h.setNoAi(true);
        h.setPersistenceRequired();
        h.setInvulnerable(true);
        h.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, -1, 0, false, false));
        fijar(h, Attributes.SCALE, 2.2);
        fijar(h, Attributes.MAX_HEALTH, VIDA);
        fijar(h, Attributes.ARMOR, 10);
        fijar(h, Attributes.KNOCKBACK_RESISTANCE, 1.0);
        fijar(h, Attributes.MOVEMENT_SPEED, 0.27);
        fijar(h, Attributes.FOLLOW_RANGE, 64);
        fijar(h, Attributes.ATTACK_DAMAGE, 0);
        fijar(h, Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0);
        fijar(h, Attributes.STEP_HEIGHT, 1.5);
        h.setHealth(h.getMaxHealth());
        Piezas.registrar(h);
        Piezas.anadir(level, h);
        Modelo m = Modelo.crear(level, pos, 180F, 1F, h);
        m.aplicar(Animaciones.cayendo(0, ALTURA_CAIDA), 0);
        ServerBossEvent barra = new ServerBossEvent(Component.literal("😈 KRAMPUS").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        barra.setDarkenScreen(false); // oscurecía tanto la arena que no se veía nada
        barra.setCreateWorldFog(false); // la niebla extra del jefe dejaba la arena casi negra
        barra.setPlayBossMusic(false); // tiene su propia música
        Jefe j = new Jefe(level, h, m, barra);
        for (ServerPlayer p : level.players()) barra.addPlayer(p);
        return j;
    }

    private static void fijar(LivingEntity e, Holder<Attribute> a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    public boolean es(net.minecraft.world.entity.Entity e) {
        return e == cuerpo;
    }

    public boolean terminado() {
        return estado == Estado.FIN;
    }

    public boolean muerto() {
        return estado == Estado.MURIENDO || estado == Estado.FIN;
    }

    private void cambiar(Estado e) {
        estado = e;
        t = 0;
    }

    // ---- Tick ---------------------------------------------------------------------------------------

    public void tick() {
        t++;
        vida++;
        if (estado != Estado.FIN && (cuerpo.isRemoved() || !modelo.vivo())) {
            cambiar(Estado.FIN);
            return;
        }
        for (ServerPlayer p : level.players()) if (!barra.getPlayers().contains(p)) barra.addPlayer(p);
        musica();
        vapor();
        if (vida % 20 == 1) contarLuchadores();
        barra.setProgress(Mth.clamp(cuerpo.getHealth() / cuerpo.getMaxHealth(), 0F, 1F));
        tickCaidas();
        switch (estado) {
            case CAYENDO -> cayendo();
            case ATERRIZADO -> {
                pose(Animaciones.aterrizaje(vida, t / 50F), 2);
                if (t >= 50) {
                    cambiar(Estado.RUGIENDO);
                    rugidoEfectos(true);
                }
            }
            case RUGIENDO -> {
                pose(Animaciones.rugir(vida, t / 50F), 2);
                if (t % 4 == 0) humo(cuerpo.position().add(0, 4.5, 0), 6);
                if (t >= 50) {
                    cuerpo.setInvulnerable(false);
                    cuerpo.setNoAi(false);
                    cambiar(Estado.LUCHANDO);
                }
            }
            case LUCHANDO -> luchar();
            case ATACANDO -> atacar();
            case MURIENDO -> muriendo();
            default -> {
            }
        }
        // Aura: niebla roja y brasas.
        if (vida % 3 == 0 && estado != Estado.FIN) {
            Vec3 p = cuerpo.position();
            level.sendParticles(SANGRE, p.x, p.y + 1, p.z, 2, 1.0, 0.8, 1.0, 0);
            if (fase >= 2) level.sendParticles(ParticleTypes.SMALL_FLAME, p.x, p.y + 0.2, p.z, 2, 0.8, 0.1, 0.8, 0.01);
        }
    }

    private void pose(Modelo.Pose p, int interp) {
        if (vida % 2 == 0 || interp <= 1) modelo.aplicar(p, interp);
    }

    private void cayendo() {
        int dur = 14;
        float k = Math.min(1F, t / (float) dur);
        float altura = ALTURA_CAIDA * (1 - k * k);
        if (t == 1) {
            for (ServerPlayer p : level.players()) {
                GestorEvento.titulo(p, Component.literal("Mira arriba").withStyle(ChatFormatting.DARK_RED), Component.empty());
            }
            sonido(SoundEvents.ELDER_GUARDIAN_CURSE, 2F, 0.5F);
            Sonidos.en(level, cuerpo.position().add(0, 25, 0), Sonidos.RISA, 6F, 0.85F);
        }
        modelo.aplicar(Animaciones.cayendo(vida, altura), 1);
        if (t >= dur) impacto();
    }

    private void impacto() {
        Vec3 p = cuerpo.position();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 0.5, p.z, 1, 0, 0, 0, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()), p.x, p.y + 0.3, p.z, 300, 4, 0.3, 4, 0.4);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 0.5, p.z, 80, 3, 0.5, 3, 0.05);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2 / 24;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x + Math.cos(a) * 5, p.y + 0.2, p.z + Math.sin(a) * 5, 3, 0.2, 0.1, 0.2, 0.05);
        }
        sonido(Sonidos.PISOTON, 5F, 0.8F);
        sonido(SoundEvents.GENERIC_EXPLODE.value(), 3F, 0.5F);
        sonido(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 0.6F);
        DamageSource f = level.damageSources().mobAttack(cuerpo);
        for (ServerPlayer j : objetivos(9)) {
            Vec3 d = j.position().subtract(p).normalize();
            j.hurtServer(level, f, 4F);
            j.push(d.x * 1.4, 0.8, d.z * 1.4);
            j.hurtMarked = true;
            j.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2));
        }
        for (ServerPlayer j : level.players()) j.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0, false, false));
        cambiar(Estado.ATERRIZADO);
    }

    private void rugidoEfectos(boolean presentacion) {
        sonido(Sonidos.RUGIDO, 5F, presentacion ? 0.9F : 1F);
        sonido(Sonidos.CADENAS, 2F, 0.8F);
        sonido(SoundEvents.WARDEN_ROAR, 1.5F, 0.6F);
        if (presentacion) proximaMusica = vida + 30;
        for (ServerPlayer p : level.players()) {
            if (presentacion) {
                GestorEvento.titulo(p, Component.literal("K R A M P U S").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        Component.literal("Ha venido a por los que se portaron mal").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, presentacion ? 60 : 50, 0, false, false));
        }
        for (ServerPlayer j : objetivos(7)) {
            Vec3 d = j.position().subtract(cuerpo.position()).normalize();
            j.push(d.x * 1.6, 0.4, d.z * 1.6);
            j.hurtMarked = true;
        }
    }

    // ---- Pelea ---------------------------------------------------------------------------------------

    private void luchar() {
        float salud = cuerpo.getHealth() / cuerpo.getMaxHealth();
        int nuevaFase = salud < 0.33F ? 3 : salud < 0.66F ? 2 : 1;
        if (nuevaFase > fase) {
            fase = nuevaFase;
            AttributeInstance vel = cuerpo.getAttribute(Attributes.MOVEMENT_SPEED);
            if (vel != null) vel.setBaseValue(fase == 2 ? 0.31 : 0.35);
            barra.setName(Component.literal(fase == 2 ? "😈 KRAMPUS · ENFURECIDO" : "😈 KRAMPUS · DESESPERADO")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            empezar(Ataque.RUGIDO, null);
            return;
        }
        objetivo = elegirObjetivo();
        if (objetivo == null) {
            pose(Animaciones.quieto(vida), 2);
            return;
        }
        cuerpo.setTarget(objetivo);
        // Animación según se mueva o no (y un tic brusco de la cabeza de vez en cuando).
        double v = cuerpo.getDeltaMovement().horizontalDistance();
        Modelo.Pose p = v > 0.03 ? Animaciones.caminar(vida, fase >= 2 ? 1.6F : 1.2F) : Animaciones.quieto(vida);
        if (--proximoTic <= 0) {
            ticFin = vida + 4;
            ticLado = level.getRandom().nextBoolean() ? 1 : -1;
            proximoTic = 50 + level.getRandom().nextInt(90);
        }
        boolean tic = vida < ticFin;
        if (tic) Animaciones.tic(p, ticLado);
        if (tic && vida == ticFin - 4) sonido(Sonidos.GRUNIDO, 1.5F, 1.1F);
        if (v > 0.03 && vida % (fase >= 2 ? 7 : 9) == 0) sonido(Sonidos.PASO, 2F, 0.75F + level.getRandom().nextFloat() * 0.1F);
        modelo.aplicar(p, tic ? 1 : 2);

        if (fase >= 2 && --proximaLluvia <= 0) {
            lluviaDeCarbon();
            proximaLluvia = fase == 3 ? 140 : 220;
        }
        if (fase == 3 && vida % 240 == 0) {
            for (ServerPlayer j : level.players()) j.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false));
            for (ServerPlayer j : level.players()) Sonidos.para(j, Sonidos.LATIDO, SoundSource.HOSTILE, 1.5F, 0.9F);
        }
        if (--enfriamiento > 0) return;
        double dist = cuerpo.distanceTo(objetivo);
        float r = level.getRandom().nextFloat();
        if (dist < 5.5) empezar(r < 0.75F ? Ataque.ZARPAZO : Ataque.LATIGAZO, objetivo);
        else if (dist < 11) empezar(r < 0.6F ? Ataque.LATIGAZO : Ataque.SALTO, objetivo);
        else empezar(fase == 3 && r < 0.5F ? Ataque.EMBESTIDA : Ataque.SALTO, objetivo);
    }

    private ServerPlayer elegirObjetivo() {
        List<ServerPlayer> l = objetivos(60);
        if (l.isEmpty()) return null;
        // Si su víctima se aleja y otro le está pegando de cerca, se da la vuelta hacia ese.
        if (objetivo != null && l.contains(objetivo) && cuerpo.distanceTo(objetivo) > 10) {
            ServerPlayer cerca = null;
            for (ServerPlayer j : l) if (cuerpo.distanceTo(j) < 5 && (cerca == null || cuerpo.distanceTo(j) < cuerpo.distanceTo(cerca))) cerca = j;
            if (cerca != null && level.getRandom().nextFloat() < 0.05F) return cerca;
        }
        if (objetivo != null && l.contains(objetivo) && level.getRandom().nextFloat() < 0.985F) return objetivo;
        // A veces cambia de víctima: prefiere a quien más le pegó.
        ServerPlayer mejor = l.get(level.getRandom().nextInt(l.size()));
        float max = -1;
        for (ServerPlayer j : l) {
            float d = dano.getOrDefault(j.getUUID(), 0F) + level.getRandom().nextFloat() * 20;
            if (d > max) {
                max = d;
                mejor = j;
            }
        }
        return mejor;
    }

    private void empezar(Ataque a, ServerPlayer obj) {
        ataque = a;
        objetivo = obj;
        golpeHecho = false;
        origen = cuerpo.position();
        destino = obj != null ? obj.position() : null;
        float rapido = fase == 3 ? 0.8F : fase == 2 ? 0.9F : 1F;
        duracion = switch (a) {
            case ZARPAZO -> (int) (32 * rapido);
            case LATIGAZO -> (int) (36 * rapido);
            case SALTO -> 46;
            case EMBESTIDA -> 40;
            case RUGIDO -> 50;
        };
        cuerpo.setNoAi(true);
        cuerpo.getNavigation().stop();
        cambiar(Estado.ATACANDO);
        // Aviso: cascabeles desafinados antes de cualquier golpe (para poder esquivarlo).
        if (a != Ataque.RUGIDO) sonido(Sonidos.CASCABEL, 2.5F, a == Ataque.ZARPAZO ? 1.1F : 0.9F);
        switch (a) {
            case ZARPAZO -> sonido(Sonidos.GRUNIDO, 2F, 0.9F);
            case LATIGAZO -> sonido(Sonidos.CADENAS, 2.5F, 0.9F);
            case SALTO -> {
                sonido(Sonidos.GRUNIDO, 2F, 0.8F);
                destino = obj.position();
            }
            case EMBESTIDA -> sonido(Sonidos.RUGIDO, 3F, 1.15F);
            case RUGIDO -> {
                cuerpo.setInvulnerable(true);
                rugidoEfectos(false);
                diablillos((fase == 3 ? 4 : 2) + Math.min(3, luchadores - 1));
            }
        }
    }

    private void atacar() {
        float p = t / (float) duracion;
        if (objetivo != null && ataque != Ataque.SALTO && ataque != Ataque.EMBESTIDA && p < 0.55F) mirarA(objetivo.position());
        switch (ataque) {
            case ZARPAZO -> {
                pose(Animaciones.zarpazo(vida, p), 1);
                if (p < 0.62F) avisar(6F, 0.25, modelo.punto("antebrazo_d", 0, -3.2F, 0.3F));
                if (!golpeHecho && p >= 0.62F) {
                    golpeHecho = true;
                    sonido(SoundEvents.PLAYER_ATTACK_SWEEP, 2F, 0.5F);
                    sonido(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.2F, 0.6F);
                    golpearCono(6F, 0.25, 13F + 3 * fase, 1.5, 0.45, false);
                    Vec3 d = adelante().scale(3.5).add(cuerpo.position());
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, d.x, d.y + 1, d.z, 3, 1, 0.3, 1, 0);
                }
            }
            case LATIGAZO -> {
                pose(Animaciones.latigazo(vida, p), 1);
                if (p < 0.55F) avisar(10F, 0.45, modelo.punto("antebrazo_i", 0.18F, -2.7F, 0));
                if (!golpeHecho && p >= 0.55F) {
                    golpeHecho = true;
                    sonido(Sonidos.CADENAS, 3F, 1.1F);
                    sonido(SoundEvents.CHAIN_BREAK, 1.5F, 0.5F);
                    golpearCono(10F, 0.45, 9F + 2 * fase, -0.85, 0.25, true);
                    for (int i = 2; i <= 9; i++) {
                        Vec3 d = adelante().scale(i).add(cuerpo.position());
                        level.sendParticles(ParticleTypes.CRIT, d.x, d.y + 1.2, d.z, 3, 0.4, 0.2, 0.4, 0.05);
                    }
                }
            }
            case SALTO -> salto(p);
            case EMBESTIDA -> embestida(p);
            case RUGIDO -> {
                pose(Animaciones.rugir(vida, p), 2);
                if (t % 4 == 0) humo(cuerpo.position().add(0, 4.5, 0), 5);
            }
        }
        if (t >= duracion) {
            cuerpo.setInvulnerable(false);
            cuerpo.setNoAi(false);
            enfriamiento = (fase == 3 ? 14 : fase == 2 ? 22 : 30) + level.getRandom().nextInt(20);
            cambiar(Estado.LUCHANDO);
        }
    }

    private void salto(float p) {
        pose(Animaciones.salto(vida, p, 7F), 1);
        // Marca en el suelo dónde va a caer.
        if (t % 3 == 0 && p < 0.85F) circulo(destino, 4.5, BRASA);
        if (p > 0.3F && p < 0.8F) {
            float k = (p - 0.3F) / 0.5F;
            Vec3 pos = origen.lerp(destino, k);
            cuerpo.teleportTo(pos.x, pos.y, pos.z);
            mirarA(destino.add(destino.subtract(origen)));
        }
        if (!golpeHecho && p >= 0.8F) {
            golpeHecho = true;
            cuerpo.teleportTo(destino.x, destino.y, destino.z);
            Vec3 c = destino;
            level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 10, 2.5, 0.2, 2.5, 0);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()), c.x, c.y + 0.2, c.z, 160, 3, 0.2, 3, 0.3);
            sonido(Sonidos.PISOTON, 4F, 0.95F);
            sonido(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.6F);
            DamageSource f = level.damageSources().mobAttack(cuerpo);
            for (ServerPlayer j : objetivos(9)) {
                double d = j.position().distanceTo(c);
                if (d > 9) continue;
                Vec3 dir = j.position().subtract(c).normalize();
                j.hurtServer(level, f, d < 4.5 ? 15F + 3 * fase : 6F);
                j.push(dir.x * 1.2, d < 4.5 ? 0.9 : 0.5, dir.z * 1.2);
                j.hurtMarked = true;
            }
        }
    }

    private void embestida(float p) {
        Modelo.Pose pose = Animaciones.caminar(vida, 2.4F);
        pose.g("torso", 25, 0, 0).g("cabeza", -10, 0, 0).g("mandibula", 30, 0, 0);
        if (p < 0.3F) {
            mirarA(objetivo.position());
            destino = objetivo.position();
            pose = Animaciones.rugir(vida, p / 0.3F * 0.5F);
            pose(pose, 1);
            if (t % 3 == 0) {
                Vec3 dir = destino.subtract(cuerpo.position()).multiply(1, 0, 1).normalize();
                for (int i = 2; i < 22; i += 2) {
                    Vec3 q = cuerpo.position().add(dir.scale(i));
                    level.sendParticles(AVISO, q.x, q.y + 0.15, q.z, 2, 0.6, 0, 0.6, 0);
                }
            }
            return;
        }
        pose(pose, 1);
        Vec3 dir = destino.subtract(origen).multiply(1, 0, 1).normalize();
        Vec3 sig = cuerpo.position().add(dir.scale(0.75));
        if (sig.distanceTo(origen) < 30 && sig.x * sig.x + sig.z * sig.z < 22 * 22) {
            cuerpo.teleportTo(sig.x, cuerpo.getY(), sig.z);
            mirarA(sig.add(dir));
        }
        if (t % 2 == 0) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()),
                    cuerpo.getX(), cuerpo.getY() + 0.2, cuerpo.getZ(), 20, 1, 0.1, 1, 0.2);
            sonido(Sonidos.PASO, 2.5F, 0.7F);
        }
        DamageSource f = level.damageSources().mobAttack(cuerpo);
        for (ServerPlayer j : objetivos(2.8)) {
            if (j.hurtTime > 0) continue;
            j.hurtServer(level, f, 16F);
            Vec3 d = j.position().subtract(cuerpo.position()).normalize();
            j.push(d.x * 2, 0.7, d.z * 2);
            j.hurtMarked = true;
        }
    }

    private void golpearCono(float alcance, double minDot, float dano, double empuje, double arriba, boolean frenar) {
        Vec3 c = cuerpo.position();
        Vec3 fwd = adelante();
        DamageSource f = level.damageSources().mobAttack(cuerpo);
        for (ServerPlayer j : objetivos(alcance)) {
            Vec3 d = j.position().subtract(c);
            Vec3 h = new Vec3(d.x, 0, d.z);
            if (h.length() > 1.5 && h.normalize().dot(fwd) < minDot) continue;
            j.hurtServer(level, f, dano);
            Vec3 n = h.normalize();
            // La cadena tira hacia él, pero al que ya está pegado no lo arrastra (si no, se lo come el próximo zarpazo).
            double fuerza = empuje < 0 && h.length() < 3.5 ? 0 : empuje;
            j.push(n.x * fuerza, arriba, n.z * fuerza);
            j.hurtMarked = true;
            if (frenar) j.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, 1));
        }
    }

    private void lluviaDeCarbon() {
        List<ServerPlayer> l = new ArrayList<>(objetivos(40));
        java.util.Collections.shuffle(l);
        int n = Math.min(fase == 3 ? 5 : 3, l.size());
        sonido(SoundEvents.FIRECHARGE_USE, 2F, 0.5F);
        for (int i = 0; i < n; i++) {
            ServerPlayer j = l.get(i);
            Vec3 pos = j.position().add(j.getDeltaMovement().scale(6));
            for (int k = 0; k < (fase == 3 ? 2 : 1); k++) {
                Vec3 p = k == 0 ? pos : pos.add(level.getRandom().nextGaussian() * 3, 0, level.getRandom().nextGaussian() * 3);
                Display.BlockDisplay b = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
                b.setBlockState(Blocks.COAL_BLOCK.defaultBlockState());
                b.setTransformation(new Transformation(new Matrix4f().translate(-0.75F, 16, -0.75F).scale(1.5F)));
                b.snapTo(p.x, j.getY(), p.z, 0, 0);
                b.setViewRange(2F);
                Piezas.registrar(b);
                Piezas.anadir(level, b);
                caidas.add(new Caida(new Vec3(p.x, j.getY(), p.z), b, new int[]{30}));
            }
        }
    }

    private void tickCaidas() {
        for (Iterator<Caida> it = caidas.iterator(); it.hasNext(); ) {
            Caida c = it.next();
            int q = --c.quedan()[0];
            if (q == 18) {
                // Empieza a caer: el cliente lo interpola hasta el suelo.
                c.bloque().setTransformation(new Transformation(new Matrix4f().translate(-0.75F, 0, -0.75F).scale(1.5F)));
                c.bloque().setTransformationInterpolationDuration(18);
                c.bloque().setTransformationInterpolationDelay(0);
            }
            if (q > 0) {
                if (q % 3 == 0) circulo(c.pos(), 2.2, BRASA);
                continue;
            }
            it.remove();
            Piezas.quitar(c.bloque());
            Vec3 p = c.pos();
            level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 0.5, p.z, 25, 0.8, 0.5, 0.8, 0.02);
            level.sendParticles(ParticleTypes.LAVA, p.x, p.y + 0.5, p.z, 8, 0.5, 0.2, 0.5, 0);
            level.explode(cuerpo, p.x, p.y + 0.2, p.z, 2.2F, Level.ExplosionInteraction.NONE);
        }
    }

    private void diablillos(int n) {
        List<ServerPlayer> l = objetivos(40);
        if (l.isEmpty()) return;
        for (int i = 0; i < n; i++) {
            Creeper c = Krampus.aparecer(l.get(level.getRandom().nextInt(l.size())), 4, 8);
            if (c != null) {
                AttributeInstance sc = c.getAttribute(Attributes.SCALE);
                if (sc != null) sc.setBaseValue(0.7);
                c.addTag(ETIQUETA + "_diablillo");
            }
        }
        sonido(SoundEvents.EVOKER_PREPARE_SUMMON, 2F, 0.6F);
    }

    // ---- Daño y muerte ------------------------------------------------------------------------------

    /**
     * Cuántos pelean de verdad (en la arena, en supervivencia). Con más gente cada golpe le hace menos daño, así
     * la pelea dura parecido: 1 jugador = 750 de vida, 2 = 1310, 3 = 1875, 4 = 2440... (cada uno un 75 % más).
     * Se recalcula cada segundo, así que si alguien se va o se une a mitad de pelea también se ajusta.
     */
    private void contarLuchadores() {
        luchadores = Math.max(1, objetivos(45).size());
        multiplicador = VIDA / (VIDA_SOLO * (1 + 0.75F * (luchadores - 1)));
    }

    private final java.util.Map<UUID, Integer> ultimoGolpe = new java.util.HashMap<>();

    /**
     * En vanilla, tras un golpe el mob es invulnerable medio segundo para TODOS: con 4 jugadores pegando a la vez,
     * casi todos los golpes se perdían (probado con bots: 800 golpes para quitarle un 40 %). Aquí ese medio segundo
     * es por jugador: cada uno puede pegarle a su ritmo, pero nadie puede spamear.
     */
    public boolean permitirGolpe(net.minecraft.world.damagesource.DamageSource fuente) {
        if (!(fuente.getEntity() instanceof ServerPlayer j) || cuerpo.isInvulnerable()) return true;
        Integer antes = ultimoGolpe.get(j.getUUID());
        if (antes != null && vida - antes < 10) return false;
        ultimoGolpe.put(j.getUUID(), vida);
        cuerpo.invulnerableTime = 0;
        return true;
    }

    /** Daño que le entra de verdad (lo llama el mixin de LivingEntity.hurtServer). */
    public float escalarDano(float dano) {
        if (muerto() || dano <= 0 || dano >= Float.MAX_VALUE / 4) return dano;
        return dano * multiplicador;
    }

    public int luchadores() {
        return luchadores;
    }

    public void alDanar(ServerPlayer j, float cantidad) {
        dano.merge(j.getUUID(), cantidad, Float::sum);
        if (level.getRandom().nextFloat() < 0.35F) sonido(Sonidos.GRUNIDO, 1.8F, 1.2F);
        level.sendParticles(SANGRE, cuerpo.getX(), cuerpo.getY() + 3, cuerpo.getZ(), 8, 0.6, 1, 0.6, 0);
    }

    /** Lo llama el mod en vez de dejarlo morir: así el modelo sigue montado y hace su animación. */
    public void morir() {
        if (muerto()) return;
        cuerpo.setHealth(1F);
        cuerpo.setInvulnerable(true);
        cuerpo.setNoAi(true);
        cuerpo.getNavigation().stop();
        for (Caida c : caidas) Piezas.quitar(c.bloque());
        caidas.clear();
        barra.setProgress(0F);
        sonido(Sonidos.RUGIDO, 5F, 0.7F);
        sonido(SoundEvents.WITHER_DEATH, 1.2F, 0.6F);
        pararMusica();
        for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
            if (e.getTags().contains(ETIQUETA + "_diablillo")) e.discard();
        }
        cambiar(Estado.MURIENDO);
    }

    private void muriendo() {
        if (t <= 70) {
            modelo.aplicar(Animaciones.morir(vida, t / 70F), 2);
            if (t % 5 == 0) humo(cuerpo.position().add(0, 2, 0), 8);
            if (t == 40) sonido(SoundEvents.GENERIC_EXPLODE.value(), 1F, 0.4F);
            return;
        }
        // Se deshace en ceniza y almas.
        Modelo.Pose p = Animaciones.morir(vida, 1F);
        float k = Math.min(1F, (t - 70) / 30F);
        p.tamano = 1F - k;
        p.raiz.y -= k * 0.5F;
        modelo.aplicar(p, 2);
        Vec3 c = cuerpo.position();
        level.sendParticles(ParticleTypes.SOUL, c.x, c.y + 1, c.z, 6, 1.5, 1, 1.5, 0.05);
        level.sendParticles(ParticleTypes.ASH, c.x, c.y + 1, c.z, 30, 2, 1.5, 2, 0);
        if (t >= 100) {
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y + 2, c.z, 200, 2, 2, 2, 0.6);
            sonido(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 2F, 1F);
            quitar();
            cambiar(Estado.FIN);
        }
    }

    public void quitar() {
        pararMusica();
        barra.removeAllPlayers();
        modelo.quitar();
        for (Caida c : caidas) Piezas.quitar(c.bloque());
        caidas.clear();
        if (!cuerpo.isRemoved()) Piezas.quitar(cuerpo);
        for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
            if (e.getTags().contains(ETIQUETA + "_diablillo")) e.discard();
        }
    }

    /** Se va sin morir (se acabó el tiempo): se hunde en el suelo entre humo. */
    public void escapar() {
        sonido(Sonidos.RISA, 5F, 0.9F);
        humo(cuerpo.position().add(0, 2, 0), 60);
        quitar();
        cambiar(Estado.FIN);
    }

    // ---- Música, vapor y avisos ---------------------------------------------------------------------

    private void musica() {
        if (proximaMusica <= 0 || muerto()) return;
        boolean otraVez = vida >= proximaMusica;
        for (ServerPlayer p : level.players()) {
            if (otraVez || conMusica.add(p.getUUID())) {
                Sonidos.para(p, Sonidos.MUSICA, SoundSource.RECORDS, 0.8F);
                conMusica.add(p.getUUID());
            }
        }
        if (otraVez) proximaMusica = vida + Sonidos.MUSICA_TICKS;
    }

    private void pararMusica() {
        proximaMusica = 0;
        for (ServerPlayer p : level.players()) Sonidos.parar(p, Sonidos.MUSICA);
        conMusica.clear();
    }

    /** Vaho que sale de la boca, y de vez en cuando un resoplido. */
    private void vapor() {
        if (estado == Estado.CAYENDO || estado == Estado.FIN || vida % 4 != 0) return;
        Vec3 boca = modelo.punto("cabeza", 0, 0.1F, 0.95F);
        Vec3 frente = boca.subtract(modelo.punto("cabeza", 0, 0.1F, 0.4F)).normalize();
        boolean fuerte = --proximoResoplido <= 0;
        level.sendParticles(ParticleTypes.WHITE_SMOKE, boca.x, boca.y, boca.z, fuerte ? 12 : 1,
                frente.x * 0.2, 0.05, frente.z * 0.2, fuerte ? 0.06 : 0.01);
        if (fuerte) {
            sonido(Sonidos.RESPIRACION, 1.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            proximoResoplido = 12 + level.getRandom().nextInt(10);
        }
        // Los ojos dejan un rastro de chispas rojas: se ven desde lejos en la oscuridad.
        if (vida % 8 == 0) {
            Vec3 ojos = modelo.punto("cabeza", 0, 0.42F, 0.36F);
            level.sendParticles(AVISO, ojos.x, ojos.y, ojos.z, 2, 0.15, 0.05, 0.15, 0);
        }
    }

    /** Marca en el suelo la zona que va a golpear (un abanico delante) y un destello en el arma. */
    private void avisar(float alcance, double minDot, Vec3 arma) {
        if (t % 2 != 0) return;
        Vec3 c = cuerpo.position();
        Vec3 fwd = adelante();
        double abre = Math.acos(minDot);
        for (double a = -abre; a <= abre + 1e-3; a += abre / 4) {
            Vec3 dir = new Vec3(fwd.x * Math.cos(a) - fwd.z * Math.sin(a), 0, fwd.x * Math.sin(a) + fwd.z * Math.cos(a));
            for (float r = 2; r <= alcance; r += 2) {
                Vec3 q = c.add(dir.scale(r));
                level.sendParticles(AVISO, q.x, q.y + 0.15, q.z, 1, 0.1, 0, 0.1, 0);
            }
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, arma.x, arma.y, arma.z, 4, 0.2, 0.2, 0.2, 0.05);
        level.sendParticles(AVISO, arma.x, arma.y, arma.z, 3, 0.15, 0.15, 0.15, 0);
    }

    // ---- Utilidades ---------------------------------------------------------------------------------

    private List<ServerPlayer> objetivos(double radio) {
        return level.players().stream().filter(p -> !p.isSpectator() && !p.isCreative() && p.isAlive()
                && p.distanceToSqr(cuerpo) <= radio * radio).toList();
    }

    private Vec3 adelante() {
        float y = cuerpo.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(y), 0, Mth.cos(y));
    }

    private void mirarA(Vec3 p) {
        Vec3 d = p.subtract(cuerpo.position());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        cuerpo.setYRot(yaw);
        cuerpo.setYBodyRot(yaw);
        cuerpo.setYHeadRot(yaw);
    }

    private void circulo(Vec3 c, double r, DustParticleOptions p) {
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            level.sendParticles(p, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    private void humo(Vec3 p, int n) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, n, 0.8, 0.6, 0.8, 0.02);
    }

    private void sonido(SoundEvent s, float vol, float tono) {
        level.playSound(null, BlockPos.containing(cuerpo.position()), s, SoundSource.HOSTILE, vol, tono);
    }

    private void sonido(Holder<SoundEvent> s, float vol, float tono) {
        sonido(s.value(), vol, tono);
    }

    public Vec3 posicion() {
        return cuerpo.position();
    }

    public int fase() {
        return fase;
    }
}

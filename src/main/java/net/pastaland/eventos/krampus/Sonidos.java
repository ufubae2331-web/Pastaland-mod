package net.pastaland.eventos.krampus;

import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Sonidos propios de la Pesadilla (vienen en el paquete de recursos; los genera
 * {@code tools/generar_sonidos_krampus.py}). Sin el paquete simplemente no suenan.
 */
public final class Sonidos {

    private Sonidos() {
    }

    public static final SoundEvent RUGIDO = ev("krampus.rugido");
    public static final SoundEvent GRUNIDO = ev("krampus.grunido");
    public static final SoundEvent CADENAS = ev("krampus.cadenas");
    public static final SoundEvent CASCABEL = ev("krampus.cascabel");
    public static final SoundEvent PISOTON = ev("krampus.pisoton");
    public static final SoundEvent RISA = ev("krampus.risa");
    public static final SoundEvent SUSURRO = ev("krampus.susurro");
    public static final SoundEvent CAJITA = ev("krampus.cajita");
    public static final SoundEvent LATIDO = ev("krampus.latido");
    public static final SoundEvent PASO = ev("krampus.paso");
    public static final SoundEvent PORTAZO = ev("krampus.portazo");
    public static final SoundEvent RESPIRACION = ev("krampus.respiracion");
    public static final Identifier MUSICA = id("krampus.musica");
    public static final Identifier AMBIENTE = id("krampus.ambiente");

    /** Duración (ticks) tras la que se vuelve a lanzar cada pista en bucle. */
    public static final int MUSICA_TICKS = 20 * 63;
    public static final int AMBIENTE_TICKS = 20 * 44;

    private static Identifier id(String n) {
        return Identifier.fromNamespaceAndPath("pastaland", n);
    }

    private static SoundEvent ev(String n) {
        return SoundEvent.createVariableRangeEvent(id(n));
    }

    /** Suena en un punto del mundo (se oye más fuerte cuanto más cerca). */
    public static void en(ServerLevel l, Vec3 p, SoundEvent s, float vol, float tono) {
        l.playSound(null, p.x, p.y, p.z, s, SoundSource.HOSTILE, vol, tono);
    }

    /** Suena solo para un jugador, pegado a él (para música, latidos y sustos "dentro de la cabeza"). */
    public static void para(ServerPlayer j, SoundEvent s, SoundSource fuente, float vol, float tono) {
        j.connection.send(new ClientboundSoundEntityPacket(Holder.direct(s), fuente, j, vol, tono, j.getRandom().nextLong()));
    }

    public static void para(ServerPlayer j, Identifier pista, SoundSource fuente, float vol) {
        para(j, SoundEvent.createFixedRangeEvent(pista, 64F), fuente, vol, 1F);
    }

    public static void para(ServerPlayer j, Identifier pista, SoundSource fuente, float vol, float tono) {
        para(j, SoundEvent.createFixedRangeEvent(pista, 64F), fuente, vol, tono);
    }

    public static void parar(ServerPlayer j, Identifier pista) {
        j.connection.send(new ClientboundStopSoundPacket(pista, null));
    }
}

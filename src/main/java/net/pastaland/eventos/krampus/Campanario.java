package net.pastaland.eventos.krampus;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Las 4 campanas del trineo (las mismas de la casa: roja, verde, azul y dorada) cuelgan en el borde de la arena.
 * Cada cierto tiempo suenan una melodía de 3 notas; si alguien la repite tocándolas en orden antes de que acabe
 * el plazo, las cadenas atrapan al Krampus unos segundos. Da un papel a quien no es bueno pegando y obliga a
 * decidir: correr a las campanas (lejos del grupo) o seguir peleando.
 */
final class Campanario {

    private static final double RADIO = 19;
    private static final int PRIMERA = 20 * 30;     // tras aparecer el jefe
    private static final int CADA = 20 * 40;        // entre melodías
    private static final int PLAZO = 20 * 15;       // para repetirla
    private static final int NOTAS = 3;

    private final ServerLevel level;
    private final Jefe jefe;
    private final Vec3[] pos = new Vec3[4];
    private final Display.ItemDisplay[] vista = new Display.ItemDisplay[4];
    private final Display.BlockDisplay[] cadena = new Display.BlockDisplay[4];
    private final Interaction[] toque = new Interaction[4];
    private final List<Integer> secuencia = new ArrayList<>();
    private final int[] apagar = new int[4];
    final Map<UUID, Integer> aciertos = new HashMap<>();
    private int proxima = PRIMERA;
    private int empezo = -1;   // vida en que empezó a sonar la melodía actual
    private int entrada = 0;
    private int vida;
    private boolean puestas;

    Campanario(ServerLevel level, Jefe jefe) {
        this.level = level;
        this.jefe = jefe;
        Vec3 c = Escenarios.CENTRO_GUARIDA;
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            pos[i] = new Vec3(c.x + Math.cos(a) * RADIO, Escenarios.SUELO + 2.6, c.z + Math.sin(a) * RADIO);
        }
    }

    Vec3[] posiciones() {
        return pos;
    }

    private void poner() {
        puestas = true;
        for (int i = 0; i < 4; i++) {
            Vec3 p = pos[i];
            vista[i] = Piezas.objeto(level, p, new ItemStack(Items.BELL), new Vector3f(), 1.4F, i * 90F);
            vista[i].setBrightnessOverride(new Brightness(12, 12));
            vista[i].setGlowingTag(true);
            vista[i].setGlowColorOverride(Pesadilla.COLORES[i]);
            vista[i].setViewRange(2F);
            Piezas.anadir(level, vista[i]);
            // Cadena que la cuelga (hasta 4 bloques por encima).
            cadena[i] = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
            cadena[i].setBlockState(Blocks.IRON_CHAIN.defaultBlockState());
            cadena[i].setTransformation(new Transformation(new Matrix4f().translate(-0.5F, 0.5F, -0.5F).scale(1F, 4F, 1F)));
            cadena[i].snapTo(p.x, p.y, p.z, 0, 0);
            Piezas.registrar(cadena[i]);
            Piezas.anadir(level, cadena[i]);
            toque[i] = Piezas.interaccion(level, p.add(0, -0.9, 0), 1.4F, 1.6F);
            Piezas.anadir(level, toque[i]);
        }
    }

    void quitar() {
        for (int i = 0; i < 4; i++) {
            if (vista[i] != null) Piezas.quitar(vista[i]);
            if (cadena[i] != null) Piezas.quitar(cadena[i]);
            if (toque[i] != null) Piezas.quitar(toque[i]);
            vista[i] = null;
            cadena[i] = null;
            toque[i] = null;
        }
        secuencia.clear();
    }

    /** {@code activo}: el jefe está peleando (no aturdido ni muriendo); si no, no empieza ninguna melodía nueva. */
    void tick(int vida, boolean activo) {
        this.vida = vida;
        if (!puestas) poner();
        for (int i = 0; i < 4; i++) {
            if (apagar[i] > 0 && vida >= apagar[i]) {
                apagar[i] = 0;
                if (vista[i] != null) vista[i].setBrightnessOverride(new Brightness(12, 12));
            }
        }
        // Polvo de su color de vez en cuando, para encontrarlas.
        if (vida % 20 == 0) {
            for (int i = 0; i < 4; i++) level.sendParticles(Pesadilla.POLVO[i], pos[i].x, pos[i].y, pos[i].z, 2, 0.3, 0.3, 0.3, 0);
        }
        if (secuencia.isEmpty()) {
            if (activo && vida >= proxima) empezar();
            return;
        }
        int k = (vida - empezo) / 20;
        if ((vida - empezo) % 20 == 0 && k < NOTAS) sonar(secuencia.get(k), true);
        if ((vida - empezo) == NOTAS * 20) {
            aviso(Component.literal("🔔 ¡Ahora! Tocad las campanas en el mismo orden (" + nombres() + ")").withStyle(ChatFormatting.GOLD));
        }
        if (vida - empezo > NOTAS * 20 + PLAZO) {
            aviso(Component.literal("🔕 Las campanas se callan… el Krampus se ríe").withStyle(ChatFormatting.GRAY));
            Sonidos.en(level, jefe.posicion(), Sonidos.RISA, 2F, 1.1F);
            secuencia.clear();
            proxima = vida + CADA;
        }
    }

    private void empezar() {
        secuencia.clear();
        java.util.Random r = new java.util.Random();
        int prev = -1;
        for (int n = 0; n < NOTAS; n++) {
            int i;
            do i = r.nextInt(4); while (i == prev);
            secuencia.add(i);
            prev = i;
        }
        empezo = vida;
        entrada = 0;
        aviso(Component.literal("🔔 Las campanas del trineo suenan solas… ¡escuchad!").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private String nombres() {
        StringBuilder b = new StringBuilder();
        for (int n = 0; n < secuencia.size(); n++) {
            if (n > 0) b.append(" → ");
            b.append(Pesadilla.NOMBRE_COLOR[secuencia.get(n)]);
        }
        return b.toString();
    }

    private void sonar(int i, boolean fuerte) {
        Vec3 p = pos[i];
        float tono = Pesadilla.TONOS[i];
        level.playSound(null, BlockPos.containing(p), SoundEvents.BELL_BLOCK, SoundSource.MASTER, fuerte ? 4F : 2F, tono * 1.4F);
        level.playSound(null, BlockPos.containing(p), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.MASTER, fuerte ? 3F : 1.5F, tono);
        level.sendParticles(ParticleTypes.NOTE, p.x, p.y + 0.8, p.z, 4, 0.3, 0.3, 0.3, 0);
        level.sendParticles(Pesadilla.POLVO[i], p.x, p.y, p.z, 20, 0.4, 0.5, 0.4, 0);
        if (fuerte) {
            // Columna de su color para verla desde el otro lado de la arena.
            for (int y = 0; y < 6; y++) level.sendParticles(Pesadilla.POLVO[i], p.x, p.y + 1 + y, p.z, 2, 0.1, 0.2, 0.1, 0);
        }
        if (vista[i] != null) {
            vista[i].setBrightnessOverride(new Brightness(15, 15));
            apagar[i] = vida + 15;
        }
    }

    boolean alInteractuar(ServerPlayer j, Entity e) {
        int i = -1;
        for (int k = 0; k < 4; k++) if (e == toque[k]) i = k;
        if (i < 0) return false;
        sonar(i, false);
        // Solo cuenta después de que termine de sonar la melodía.
        if (secuencia.isEmpty() || vida - empezo < NOTAS * 20 || jefe.aturdidoAhora()) return true;
        if (secuencia.get(entrada) == i) {
            entrada++;
            aciertos.merge(j.getUUID(), 1, Integer::sum);
            if (entrada >= secuencia.size()) {
                aviso(Component.literal("⛓ " + j.getGameProfile().name() + " completó la melodía").withStyle(ChatFormatting.GOLD));
                level.playSound(null, BlockPos.containing(pos[i]), SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 1.5F, 0.7F);
                secuencia.clear();
                proxima = vida + CADA;
                jefe.encadenar();
            } else {
                aviso(Component.literal("🔔 " + entrada + "/" + secuencia.size() + " · siguiente: " + Pesadilla.NOMBRE_COLOR[secuencia.get(entrada)])
                        .withStyle(ChatFormatting.YELLOW));
            }
        } else {
            aviso(Component.literal("✘ " + j.getGameProfile().name() + " desafinó: las campanas se callan").withStyle(ChatFormatting.DARK_RED));
            Sonidos.en(level, jefe.posicion(), Sonidos.RISA, 3F, 1F);
            secuencia.clear();
            proxima = vida + CADA * 2 / 3;
        }
        return true;
    }

    private void aviso(Component c) {
        for (ServerPlayer p : level.players()) p.displayClientMessage(c, true);
    }
}

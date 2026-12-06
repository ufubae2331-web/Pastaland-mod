package net.pastaland.eventos.krampus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.Estadisticas;
import net.pastaland.eventos.funciones.Lugares;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Los diablillos del Krampus roban: al acercarse a alguien le quitan un objeto del inventario (nunca lo que tiene en
 * la mano ni la armadura) y salen corriendo hacia el saco del Krampus con él encima de la cabeza. Si alguien lo mata
 * antes, el objeto vuelve a su dueño; si llega al saco, el objeto se queda ahí hasta que venzan al Krampus.
 * <p>
 * Todo lo robado se apunta en los datos del evento en cuanto se roba, así que nunca se pierde: al vencer al Krampus
 * (o si la pesadilla termina de cualquier otra forma, o el servidor se apaga) se devuelve a cada uno.
 */
final class Ladrones {

    private Ladrones() {
    }

    /** El saco del Krampus: al pie del altar, en el borde norte de la arena. */
    private static final Vec3 SACO = new Vec3(0.5, 65, -23.5);

    private record Robo(UUID dueno, String nombreDueno, ItemStack cosa, String json, Creeper ladron, Display.ItemDisplay vista) {
    }

    private static final Map<UUID, Robo> LLEVAN = new HashMap<>();
    /** Logro «ladrón de ladrones»: quién mató a un diablillo que llevaba algo. */
    static final Map<UUID, Integer> RECUPERADOS = new HashMap<>();
    /** Como mucho se le roba esto a cada uno por partida: que moleste, no que desespere. */
    static final int TOPE = 3;
    private static final Map<UUID, Integer> ROBADOS_A = new HashMap<>();

    static void tick(ServerLevel l, int t) {
        if (t % 4 == 0) buscarVictimas(l);
        LLEVAN.values().removeIf(r -> mover(l, r, t));
    }

    private static void buscarVictimas(ServerLevel l) {
        AABB zona = new AABB(-40, 55, -40, 40, 90, 40);
        for (Creeper c : l.getEntitiesOfClass(Creeper.class, zona, e -> e.getTags().contains(Jefe.ETIQUETA + "_diablillo") && e.isAlive())) {
            if (LLEVAN.containsKey(c.getUUID())) continue;
            for (ServerPlayer j : l.players()) {
                if (j.isSpectator() || j.isCreative() || Pesadilla.congelado(j) || j.distanceToSqr(c) > 2.6 * 2.6) continue;
                if (ROBADOS_A.getOrDefault(j.getUUID(), 0) >= TOPE) continue;
                if (robar(l, c, j)) break;
            }
        }
    }

    private static boolean robar(ServerLevel l, Creeper c, ServerPlayer j) {
        Inventory inv = j.getInventory();
        List<Integer> huecos = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            if (i == inv.getSelectedSlot()) continue;
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && !Linterna.es(s) && !Plano.es(s) && !Logros.esInsignia(s)) huecos.add(i);
        }
        if (huecos.isEmpty()) return false;
        int slot = huecos.get(l.getRandom().nextInt(huecos.size()));
        ItemStack cosa = inv.removeItemNoUpdate(slot);
        inv.setChanged();
        String json = Estadisticas.aJson(l.getServer(), cosa);
        DatosEvento.get().pesadillaRobados.computeIfAbsent(j.getUUID().toString(), k -> new ArrayList<>()).add(json);
        DatosEvento.marcar();
        // Deja de perseguir (y de hincharse): ahora huye hacia el saco con el botín a la vista.
        c.setNoAi(true);
        c.setTarget(null);
        c.setGlowingTag(true);
        Display.ItemDisplay vista = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, l);
        ItemStack muestra = cosa.copyWithCount(1);
        vista.setItemStack(muestra);
        vista.setItemTransform(ItemDisplayContext.GROUND);
        vista.setTransformation(new com.mojang.math.Transformation(new org.joml.Matrix4f().translate(new Vector3f(0, 0.45F, 0)).scale(1.4F)));
        vista.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
        vista.snapTo(c.getX(), c.getY(), c.getZ(), 0, 0);
        Piezas.registrar(vista);
        Piezas.anadir(l, vista);
        vista.startRiding(c, true, false);
        int n = ROBADOS_A.merge(j.getUUID(), 1, Integer::sum);
        net.pastaland.eventos.PastaLandEventos.LOGGER.info("[Pesadilla] Un diablillo le robó {}× {} a {} ({}/{})", cosa.getCount(),
                cosa.getHoverName().getString(), j.getGameProfile().name(), n, TOPE);
        LLEVAN.put(c.getUUID(), new Robo(j.getUUID(), j.getGameProfile().name(), cosa, json, c, vista));
        Sonidos.en(l, c.position(), Sonidos.RISA, 1.6F, 1.6F);
        l.playSound(null, c.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.HOSTILE, 1F, 0.6F);
        j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("😈 ¡Un diablillo te robó " + cosa.getCount() + "× ")
                .append(cosa.getHoverName()).append("! Pegale antes de que llegue al saco del Krampus.").withStyle(ChatFormatting.RED))
                .append(Component.literal(n >= TOPE ? " (ya no te pueden robar más esta noche)" : " (" + n + "/" + TOPE + ")").withStyle(ChatFormatting.DARK_GRAY)));
        j.displayClientMessage(Component.literal("¡Te robaron " + cosa.getHoverName().getString() + "!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
        return true;
    }

    /** Mueve al ladrón hacia el saco. Devuelve true cuando ya no hay que seguirlo (muerto o llegó). */
    private static boolean mover(ServerLevel l, Robo r, int t) {
        Creeper c = r.ladron();
        if (c.isRemoved() || !c.isAlive()) {
            Piezas.quitar(r.vista());
            ServerPlayer quien = c.getLastHurtByMob() instanceof ServerPlayer p ? p : null;
            if (devolver(l.getServer(), r.dueno().toString(), r.json(), r.cosa())) {
                if (quien != null) {
                    RECUPERADOS.merge(quien.getUUID(), 1, Integer::sum);
                    Logros.dar(l.getServer(), quien, Logros.LADRON);
                    Pesadilla.enGuaridaPublico(Component.literal("✨ " + quien.getGameProfile().name() + " atrapó al diablillo y "
                            + r.nombreDueno() + " recuperó " + r.cosa().getHoverName().getString()).withStyle(ChatFormatting.GREEN));
                } else {
                    ServerPlayer dueno = l.getServer().getPlayerList().getPlayer(r.dueno());
                    if (dueno != null) dueno.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("🎁 El diablillo soltó tu "
                            + r.cosa().getCount() + "× " + r.cosa().getHoverName().getString() + ": ya está en tu inventario.").withStyle(ChatFormatting.GREEN)));
                }
            }
            return true;
        }
        Vec3 d = SACO.subtract(c.position());
        double dist = Math.sqrt(d.x * d.x + d.z * d.z);
        if (dist < 1.2) {
            // Llegó al saco: el objeto se queda dentro hasta que venzan al Krampus.
            l.sendParticles(ParticleTypes.LARGE_SMOKE, c.getX(), c.getY() + 0.6, c.getZ(), 20, 0.3, 0.3, 0.3, 0.02);
            Sonidos.en(l, c.position(), Sonidos.RISA, 1.6F, 1.4F);
            ServerPlayer dueno = l.getServer().getPlayerList().getPlayer(r.dueno());
            if (dueno != null) {
                dueno.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("👜 Tu ").append(r.cosa().getHoverName())
                        .append(" quedó en el saco del Krampus: vencedlo para recuperarlo.").withStyle(ChatFormatting.GOLD)));
            }
            Piezas.quitar(r.vista());
            c.discard();
            return true;
        }
        double vel = 0.21;
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        c.setPos(c.getX() + d.x / dist * vel, c.getY(), c.getZ() + d.z / dist * vel);
        c.setYRot(yaw);
        c.setYHeadRot(yaw);
        c.setYBodyRot(yaw);
        if (t % 3 == 0) l.sendParticles(ParticleTypes.SMOKE, c.getX(), c.getY() + 0.2, c.getZ(), 2, 0.15, 0.05, 0.15, 0.01);
        if (t % 10 == 0) l.playSound(null, c.blockPosition(), SoundEvents.CREEPER_HURT, SoundSource.HOSTILE, 0.5F, 1.8F);
        return false;
    }

    /** Quita el objeto de la lista de robados y se lo da a su dueño. False si ya se había devuelto. */
    private static boolean devolver(MinecraftServer srv, String dueno, String json, ItemStack cosa) {
        List<String> l = DatosEvento.get().pesadillaRobados.get(dueno);
        if (l == null || !l.remove(json)) return false;
        if (l.isEmpty()) DatosEvento.get().pesadillaRobados.remove(dueno);
        DatosEvento.marcar();
        Lugares.entregar(srv, dueno, cosa);
        net.pastaland.eventos.PastaLandEventos.LOGGER.info("[Pesadilla] Devuelto {}× {} (diablillo caído)", cosa.getCount(), cosa.getHoverName().getString());
        return true;
    }

    /** Devuelve todo lo que quede robado (al vencer al Krampus o al terminar la pesadilla de cualquier forma). */
    static void devolverTodo(MinecraftServer srv, boolean vencido) {
        for (Robo r : LLEVAN.values()) Piezas.quitar(r.vista());
        LLEVAN.clear();
        Map<String, List<String>> robados = DatosEvento.get().pesadillaRobados;
        if (robados.isEmpty()) return;
        for (Map.Entry<String, List<String>> e : new HashMap<>(robados).entrySet()) {
            int n = 0;
            List<String> nombres = new ArrayList<>();
            for (String json : e.getValue()) {
                ItemStack s = Estadisticas.deJson(srv, json).orElse(ItemStack.EMPTY);
                if (s.isEmpty()) continue;
                nombres.add(s.getCount() + "× " + s.getHoverName().getString());
                Lugares.entregar(srv, e.getKey(), s);
                n++;
            }
            if (n > 0) net.pastaland.eventos.PastaLandEventos.LOGGER.info("[Pesadilla] Del saco vuelven: {}", String.join(", ", nombres));
            ServerPlayer j = srv.getPlayerList().getPlayer(UUID.fromString(e.getKey()));
            if (j != null && n > 0) {
                j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal((vencido ? "🎁 Del saco del Krampus salen tus cosas: " : "🎁 Los diablillos sueltan lo que te robaron: ")
                        + String.join(", ", nombres) + ". Ya están en tu inventario.").withStyle(ChatFormatting.GREEN)));
                j.level().playSound(null, BlockPos.containing(j.position()), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1F, 1.2F);
            }
        }
        robados.clear();
        DatosEvento.marcar();
    }

    static int llevando() {
        return LLEVAN.size();
    }

    static void reiniciar() {
        for (Robo r : LLEVAN.values()) Piezas.quitar(r.vista());
        LLEVAN.clear();
        RECUPERADOS.clear();
        ROBADOS_A.clear();
    }

    static boolean esLadron(Entity e) {
        return LLEVAN.containsKey(e.getUUID());
    }
}

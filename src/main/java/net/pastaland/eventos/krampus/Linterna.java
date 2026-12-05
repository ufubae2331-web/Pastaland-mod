package net.pastaland.eventos.krampus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La linterna de Tomi: al entrar en la casa cada uno recibe una. En la mano da luz de verdad (un bloque de luz
 * invisible que sigue la cabeza), pero se gasta: dura minuto y medio encendida. Se recarga junto a la chimenea o a
 * cualquier fogata encendida. No se la llevan de la pesadilla.
 */
final class Linterna {

    private Linterna() {
    }

    static final String MARCA = "pastaland_linterna";
    private static final int CARGA = 90;

    private record Luz(ServerLevel level, BlockPos pos) {
    }

    private static final Map<UUID, Luz> LUCES = new HashMap<>();

    static boolean es(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().contains(MARCA);
    }

    static ItemStack crear() {
        ItemStack s = new ItemStack(Items.LANTERN);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(MARCA, true);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        s.set(DataComponents.MAX_STACK_SIZE, 1);
        s.set(DataComponents.MAX_DAMAGE, CARGA);
        s.set(DataComponents.DAMAGE, 0);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Linterna de Tomi").withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Llevala en la mano para ver en la oscuridad.").withStyle(ChatFormatting.GRAY),
                Component.literal("Se recarga junto a la chimenea o una fogata.").withStyle(ChatFormatting.GRAY))));
        return s;
    }

    /** Le da una al entrar en la casa (si no tiene ya). */
    static void dar(ServerPlayer j) {
        Inventory inv = j.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (es(inv.getItem(i))) return;
        if (!inv.add(crear())) return;
        j.sendSystemMessage(net.pastaland.eventos.evento.GestorEvento.prefijo().append(Component.literal(
                "🏮 Tenés la linterna de Tomi: llevala en la mano para alumbrar. Se gasta; recargala en la chimenea o en una fogata.")
                .withStyle(ChatFormatting.GOLD)));
    }

    private static ItemStack enMano(ServerPlayer j) {
        ItemStack m = j.getItemInHand(InteractionHand.MAIN_HAND);
        if (es(m)) return m;
        ItemStack o = j.getItemInHand(InteractionHand.OFF_HAND);
        return es(o) ? o : ItemStack.EMPTY;
    }

    static void tick(ServerLevel l, int t) {
        for (ServerPlayer j : l.players()) {
            if (j.isSpectator()) continue;
            if (t % 10 == 0) recargar(l, j);
            ItemStack s = enMano(j);
            boolean encendida = !s.isEmpty() && s.getDamageValue() < s.getMaxDamage();
            if (encendida && t % 20 == 0) {
                s.setDamageValue(s.getDamageValue() + 1);
                if (s.getDamageValue() >= s.getMaxDamage()) {
                    encendida = false;
                    j.displayClientMessage(Component.literal("🏮 La linterna se apagó… recargala en la chimenea o en una fogata").withStyle(ChatFormatting.GRAY), true);
                    l.playSound(null, j.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.4F);
                } else if (s.getMaxDamage() - s.getDamageValue() == 15) {
                    j.displayClientMessage(Component.literal("🏮 La linterna parpadea…").withStyle(ChatFormatting.GRAY), true);
                }
            }
            // Parpadeo cuando le queda poco.
            if (encendida && s.getMaxDamage() - s.getDamageValue() < 15 && l.getRandom().nextInt(6) == 0) encendida = false;
            if (encendida) alumbrar(l, j);
            else apagar(j.getUUID());
        }
        // Luces de quien ya no está en la casa.
        for (Iterator<Map.Entry<UUID, Luz>> it = LUCES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Luz> e = it.next();
            ServerPlayer j = l.getServer().getPlayerList().getPlayer(e.getKey());
            if (j == null || j.level() != e.getValue().level()) {
                borrar(e.getValue());
                it.remove();
            }
        }
    }

    private static void recargar(ServerLevel l, ServerPlayer j) {
        boolean fuego = j.position().distanceToSqr(Escenarios.CHIMENEA) < 3.5 * 3.5;
        if (!fuego) {
            BlockPos c = j.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-2, -1, -2), c.offset(2, 1, 2))) {
                BlockState b = l.getBlockState(p);
                if (b.getBlock() instanceof CampfireBlock && b.getValue(CampfireBlock.LIT)) {
                    fuego = true;
                    break;
                }
            }
        }
        if (!fuego) return;
        Inventory inv = j.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!es(s) || s.getDamageValue() == 0) continue;
            s.setDamageValue(Math.max(0, s.getDamageValue() - 8));
            l.sendParticles(ParticleTypes.FLAME, j.getX(), j.getY() + 1, j.getZ(), 3, 0.3, 0.3, 0.3, 0.01);
            j.displayClientMessage(Component.literal("🏮 Cargando la linterna… " + (100 * (s.getMaxDamage() - s.getDamageValue()) / s.getMaxDamage()) + " %")
                    .withStyle(ChatFormatting.GOLD), true);
            if (s.getDamageValue() == 0) l.playSound(null, j.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 1.5F);
        }
    }

    private static void alumbrar(ServerLevel l, ServerPlayer j) {
        BlockPos p = BlockPos.containing(j.getEyePosition());
        Luz vieja = LUCES.get(j.getUUID());
        if (vieja != null && vieja.pos().equals(p) && vieja.level() == l) return;
        if (!l.getBlockState(p).isAir()) {
            // Dentro de algo (escalón, losa): se prueba a los pies.
            p = j.blockPosition();
            if (!l.getBlockState(p).isAir()) return;
        }
        apagar(j.getUUID());
        l.setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        LUCES.put(j.getUUID(), new Luz(l, p.immutable()));
    }

    private static void apagar(UUID u) {
        Luz v = LUCES.remove(u);
        if (v != null) borrar(v);
    }

    private static void borrar(Luz v) {
        if (v.level().getBlockState(v.pos()).is(Blocks.LIGHT)) {
            v.level().setBlock(v.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** Se la quita (y apaga su luz) al salir de la casa. */
    static void quitar(ServerPlayer j) {
        apagar(j.getUUID());
        Inventory inv = j.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (es(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
    }

    static void quitarTodo(MinecraftServer srv) {
        for (Luz v : LUCES.values()) borrar(v);
        LUCES.clear();
        if (srv == null) return;
        for (ServerPlayer j : srv.getPlayerList().getPlayers()) {
            Inventory inv = j.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (es(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
        }
    }
}

package net.pastaland.mate;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * El aldeano matero: un comerciante que aparece a veces en las aldeas donde hay jugadores y vende yerba, mates,
 * termos y yuyos. Si le convidas un mate como a él le gusta, te hace precio. También se le puede convidar
 * mate a los aldeanos normales: a cada uno le gusta dulce o amargo.
 */
public final class Matero {

    public static final String ETIQUETA = "pastaland_matero";
    /** Rebaja máxima (en esmeraldas) que se consigue convidándole mates. */
    private static final int REBAJA_MAXIMA = 3;
    /** Se va solo al cabo de dos días de juego, para que no se acumulen. */
    private static final int DURACION = 24000 * 2;

    /** "aldeano|jugador" -> día de juego del último mate aceptado (uno por día y por pareja). */
    private static final Map<String, Long> CONVIDADOS = new HashMap<>();
    private static long proximo = -1;

    private Matero() {
    }

    // ---- Aparecer -------------------------------------------------------------------------

    public static void alTick(MinecraftServer server) {
        Config c = PastaLandMate.config();
        if (!c.matero || server.getTickCount() % 200 != 0) return;
        long ahora = server.getTickCount();
        if (proximo < 0) proximo = ahora + 20L * 60 * c.materoCadaMinutos;
        if (ahora < proximo) return;
        proximo = ahora + 20L * 60 * c.materoCadaMinutos;
        aparecer(server, false);
    }

    /** Intenta que aparezca un matero junto a un aldeano cercano a algún jugador. Devuelve el error, o null. */
    public static String aparecer(MinecraftServer server, boolean forzar) {
        ServerLevel level = server.overworld();
        int cargados = level.getEntities(EntityType.WANDERING_TRADER, e -> e.getTags().contains(ETIQUETA)).size();
        if (!forzar && cargados >= PastaLandMate.config().materoMaximo) return "Ya hay demasiados materos.";
        List<ServerPlayer> jugadores = level.players().stream().filter(p -> !p.isSpectator()).toList();
        if (jugadores.isEmpty()) return "No hay jugadores en el Overworld.";
        RandomSource r = level.getRandom();
        for (int intento = 0; intento < jugadores.size(); intento++) {
            ServerPlayer j = jugadores.get(r.nextInt(jugadores.size()));
            List<Villager> aldeanos = level.getEntitiesOfClass(Villager.class, new AABB(j.blockPosition()).inflate(64), v -> !v.isBaby());
            if (aldeanos.isEmpty()) continue;
            // Que no haya ya un matero en esa aldea.
            if (!forzar && !level.getEntities(EntityType.WANDERING_TRADER, new AABB(j.blockPosition()).inflate(96),
                    e -> e.getTags().contains(ETIQUETA)).isEmpty()) continue;
            Villager v = aldeanos.get(r.nextInt(aldeanos.size()));
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    v.blockPosition().offset(r.nextInt(7) - 3, 0, r.nextInt(7) - 3));
            WanderingTrader m = EntityType.WANDERING_TRADER.spawn(level, pos, EntitySpawnReason.EVENT);
            if (m == null) continue;
            preparar(m, v.blockPosition());
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(m) < 128 * 128) {
                    p.sendSystemMessage(PastaLandMate.prefijo().append(Component.literal(
                            "🧉 Llegó un matero a la aldea. Vende yerba, mates, termos y yuyos… ¡y si le convidas un mate te hace precio!")
                            .withStyle(ChatFormatting.GREEN)));
                }
            }
            level.playSound(null, m.blockPosition(), SoundEvents.WANDERING_TRADER_REAPPEARED, SoundSource.NEUTRAL, 1F, 1F);
            return null;
        }
        return "No hay aldeanos cerca de ningún jugador (tiene que haber una aldea a menos de 64 bloques).";
    }

    private static void preparar(WanderingTrader m, BlockPos casa) {
        m.addTag(ETIQUETA);
        m.setCustomName(Component.literal("Matero").withStyle(ChatFormatting.GREEN));
        m.setCustomNameVisible(true);
        m.setDespawnDelay(DURACION);
        m.setHomeTo(casa, 20);
        m.setPersistenceRequired();
        MerchantOffers ofertas = m.getOffers();
        ofertas.clear();
        ofertas.add(oferta(1, Objetos.yerba(), 4));
        ofertas.add(oferta(3, Objetos.mateVacio(), 1));
        ofertas.add(oferta(5, Objetos.termoVacio(), 1));
        for (Objetos.Yuyo y : Objetos.Yuyo.values()) ofertas.add(oferta(2, Objetos.yuyo(y), 3));
        // También compra hojas (para hacer yerba) a cambio de esmeraldas.
        ofertas.add(new MerchantOffer(new ItemCost(Items.OAK_LEAVES, 24), new ItemStack(Items.EMERALD), 16, 2, 0.05F));
    }

    private static MerchantOffer oferta(int esmeraldas, ItemStack que, int cantidad) {
        return new MerchantOffer(new ItemCost(Items.EMERALD, esmeraldas), que.copyWithCount(cantidad), 12, 2, 0.05F);
    }

    public static boolean es(net.minecraft.world.entity.Entity e) {
        return e instanceof WanderingTrader && e.getTags().contains(ETIQUETA);
    }

    // ---- Convidar mate --------------------------------------------------------------------

    /** A cada aldeano le gusta el mate dulce o amargo (siempre el mismo); al matero, amargo. */
    private static boolean leGustaDulce(AbstractVillager a) {
        if (es(a)) return false;
        return (a.getUUID().getLeastSignificantBits() & 1) == 0;
    }

    public static void convidar(ServerPlayer j, InteractionHand mano, AbstractVillager a) {
        ItemStack mate = j.getItemInHand(mano);
        ServerLevel level = (ServerLevel) a.level();
        boolean dulce = Objetos.dulce(mate);
        boolean quiereDulce = leGustaDulce(a);
        String nombre = es(a) ? "El matero" : "El aldeano";
        if (Objetos.quemado(mate) || dulce != quiereDulce) {
            a.setUnhappyCounter(40);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, a.getX(), a.getEyeY() + 0.3, a.getZ(), 3, 0.3, 0.2, 0.3, 0);
            a.playSound(es(a) ? SoundEvents.WANDERING_TRADER_NO : SoundEvents.VILLAGER_NO, 1F, 1F);
            String motivo = Objetos.quemado(mate) ? "¡está quemado!" : quiereDulce ? "lo toma dulce." : "lo toma amargo.";
            Acciones.avisar(j, "🧉 " + nombre + " no quiso el mate: " + motivo, ChatFormatting.YELLOW);
            return;
        }
        // Se lo toma: te devuelve el mate con la yerba que queda.
        j.setItemInHand(mano, Objetos.mateConYerba(Objetos.cebadas(mate), Objetos.yuyo(mate), dulce));
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, a.getX(), a.getEyeY() + 0.3, a.getZ(), 8, 0.4, 0.3, 0.4, 0);
        a.playSound(es(a) ? SoundEvents.WANDERING_TRADER_YES : SoundEvents.VILLAGER_YES, 1F, 1F);
        a.playSound(SoundEvents.GENERIC_DRINK.value(), 0.6F, 1F);

        long dia = level.getDayTime() / 24000L;
        String clave = a.getUUID() + "|" + j.getUUID();
        if (Long.valueOf(dia).equals(CONVIDADOS.get(clave))) {
            Acciones.avisar(j, "🧉 " + nombre + " se tomó el mate. ¡Gracias! (ya te agradeció hoy)", ChatFormatting.GREEN);
            return;
        }
        CONVIDADOS.put(clave, dia);
        if (es(a)) {
            boolean rebajo = false;
            for (MerchantOffer o : a.getOffers()) {
                if (!o.getBaseCostA().is(Items.EMERALD)) continue;
                if (o.getSpecialPriceDiff() > -REBAJA_MAXIMA) {
                    o.addToSpecialPriceDiff(-1);
                    rebajo = true;
                }
            }
            Acciones.avisar(j, rebajo ? "🧉 Al matero le encantó el mate: ¡te hace precio!" : "🧉 Al matero le encantó. Ya te hace el mejor precio.",
                    ChatFormatting.GREEN);
        } else {
            if (a instanceof Villager v) v.getGossips().add(j.getUUID(), GossipType.MINOR_POSITIVE, 5);
            Acciones.avisar(j, "🧉 " + nombre + " se tomó el mate " + (dulce ? "dulce" : "amargo") + " y quedó contento.",
                    ChatFormatting.GREEN);
        }
    }
}

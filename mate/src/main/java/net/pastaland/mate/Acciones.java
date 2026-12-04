package net.pastaland.mate;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.pastaland.mate.Objetos.Agua;
import net.pastaland.mate.Objetos.Tipo;
import net.pastaland.mate.Objetos.Yerba;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Todo lo que se hace con clic derecho: llenar y calentar el termo, cargar yerba, cebar y pasar el mate.
 * Tomar el mate lo hace Minecraft solo (el mate cebado es una bebida).
 */
public final class Acciones {

    /** El juego puede mandar el mismo clic varias veces (una por mano y por bloque): se ignora lo repetido. */
    private static final Map<UUID, Long> ULTIMA = new HashMap<>();
    private static final int ESPERA_TICKS = 5;

    private Acciones() {
    }

    // ---- Puntos de entrada --------------------------------------------------------------------

    /** Clic derecho apuntando a un bloque. */
    public static InteractionResult alUsarBloque(ServerPlayer j, InteractionHand mano, BlockHitResult golpe) {
        ItemStack s = j.getItemInHand(mano);
        Tipo tipo = Objetos.tipo(s);
        if (tipo == null) return InteractionResult.PASS;
        ServerLevel level = (ServerLevel) j.level();
        BlockState b = level.getBlockState(golpe.getBlockPos());
        // Nuestros objetos son patatas venenosas por dentro: que no se puedan echar al compostador.
        if (b.is(Blocks.COMPOSTER)) return InteractionResult.FAIL;
        if (tipo == Tipo.TERMO) {
            // Si hay agua o lava delante del bloque (por ejemplo, mirando un lago desde arriba), manda el líquido.
            BlockHitResult liquido = mirarLiquido(j);
            if (liquido != null && liquido.getLocation().distanceToSqr(j.getEyePosition())
                    <= golpe.getLocation().distanceToSqr(j.getEyePosition()) + 0.01) {
                if (repetido(j)) return InteractionResult.SUCCESS;
                if (level.getFluidState(liquido.getBlockPos()).is(FluidTags.WATER)) llenar(j, mano, liquido.getLocation());
                else calentar(j, mano, s, Objetos.agua(s), Agua.HERVIDA, liquido.getLocation());
                return InteractionResult.SUCCESS;
            }
            Agua agua = Objetos.agua(s);
            Agua calor = fuente(level, golpe.getBlockPos(), b);
            if (calor != null) {
                if (repetido(j)) return InteractionResult.SUCCESS;
                calentar(j, mano, s, agua, calor, golpe.getLocation());
                return InteractionResult.SUCCESS;
            }
            if (b.is(Blocks.WATER_CAULDRON)) {
                if (repetido(j)) return InteractionResult.SUCCESS;
                llenar(j, mano, golpe.getLocation());
                return InteractionResult.SUCCESS;
            }
            // Que un horno o una fogata apagados no abran su ventana ni hagan nada raro.
            if (b.getBlock() instanceof AbstractFurnaceBlock || b.getBlock() instanceof CampfireBlock) {
                if (!repetido(j)) avisar(j, "Tiene que estar encendido para calentar el agua.", ChatFormatting.YELLOW);
                return InteractionResult.SUCCESS;
            }
        }
        return usar(j, mano);
    }

    /** Clic derecho al aire (o a un bloque que no hizo nada). */
    public static InteractionResult alUsar(ServerPlayer j, InteractionHand mano) {
        ItemStack s = j.getItemInHand(mano);
        Tipo tipo = Objetos.tipo(s);
        if (tipo == null) return InteractionResult.PASS;
        if (tipo == Tipo.TERMO) {
            // Agua o lava a la vista (los clics normales no "ven" los líquidos).
            BlockHitResult liquido = mirarLiquido(j);
            if (liquido != null) {
                FluidState f = j.level().getFluidState(liquido.getBlockPos());
                if (repetido(j)) return InteractionResult.SUCCESS;
                if (f.is(FluidTags.WATER)) {
                    llenar(j, mano, liquido.getLocation());
                } else {
                    calentar(j, mano, s, Objetos.agua(s), Agua.HERVIDA, liquido.getLocation());
                }
                return InteractionResult.SUCCESS;
            }
        }
        return usar(j, mano);
    }

    /** Clic derecho a otro jugador con el mate: se lo pasas. */
    public static InteractionResult alUsarEntidad(ServerPlayer j, InteractionHand mano, Entity objetivo) {
        ItemStack s = j.getItemInHand(mano);
        if (Objetos.es(s, Tipo.MATE) && objetivo instanceof net.minecraft.world.entity.npc.villager.AbstractVillager aldeano) {
            if (!Objetos.cebado(s)) return InteractionResult.PASS; // Sin cebar: el clic hace lo de siempre (comerciar).
            if (repetido(j)) return InteractionResult.SUCCESS;
            Matero.convidar(j, mano, aldeano);
            return InteractionResult.SUCCESS;
        }
        if (!Objetos.es(s, Tipo.MATE) || !(objetivo instanceof ServerPlayer otro)) return InteractionResult.PASS;
        if (repetido(j)) return InteractionResult.SUCCESS;
        ItemStack mate = s.copy();
        if (otro.getMainHandItem().isEmpty()) {
            otro.setItemInHand(InteractionHand.MAIN_HAND, mate);
        } else if (!otro.getInventory().add(mate)) {
            avisar(j, otro.getGameProfile().name() + " no tiene lugar para el mate.", ChatFormatting.YELLOW);
            return InteractionResult.SUCCESS;
        }
        j.setItemInHand(mano, ItemStack.EMPTY);
        boolean cebado = Objetos.cebado(mate);
        avisar(j, "🧉 Le pasaste el mate a " + otro.getGameProfile().name(), ChatFormatting.GREEN);
        avisar(otro, "🧉 " + j.getGameProfile().name() + (cebado ? " te pasó un mate. ¡Tómalo!" : " te pasó el mate."),
                ChatFormatting.GREEN);
        sonar(otro, SoundEvents.ITEM_PICKUP, 0.6F, 1.2F);
        Rondas.alPasar(j, otro, cebado);
        return InteractionResult.SUCCESS;
    }

    // ---- Lógica ---------------------------------------------------------------------------

    private static InteractionResult usar(ServerPlayer j, InteractionHand mano) {
        InteractionHand otraMano = mano == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack s = j.getItemInHand(mano);
        ItemStack otro = j.getItemInHand(otraMano);
        Tipo tipo = Objetos.tipo(s);
        Tipo tipoOtro = Objetos.tipo(otro);

        switch (tipo) {
            case MATE -> {
                if (Objetos.cebado(s)) return InteractionResult.PASS; // Minecraft se encarga de tomarlo.
                if (repetido(j)) return InteractionResult.SUCCESS;
                if (tipoOtro == Tipo.TERMO) cebar(j, mano, otraMano);
                else if (tipoOtro == Tipo.YERBA) cargar(j, mano, otraMano);
                else if (tipoOtro == Tipo.YUYO) agregarYuyo(j, mano, otraMano);
                else if (otro.is(Items.SUGAR)) endulzar(j, mano, otraMano);
                else pistaMate(j, s);
                return InteractionResult.SUCCESS;
            }
            case TERMO -> {
                if (repetido(j)) return InteractionResult.SUCCESS;
                if (tipoOtro == Tipo.MATE && !Objetos.cebado(otro)) cebar(j, otraMano, mano);
                else pistaTermo(j, s);
                return InteractionResult.SUCCESS;
            }
            case YUYO -> {
                if (repetido(j)) return InteractionResult.SUCCESS;
                if (tipoOtro == Tipo.MATE && !Objetos.cebado(otro)) agregarYuyo(j, otraMano, mano);
                else avisar(j, "Pon el mate con yerba en la otra mano para agregarle el yuyo.", ChatFormatting.YELLOW);
                return InteractionResult.SUCCESS;
            }
            case YERBA -> {
                if (repetido(j)) return InteractionResult.SUCCESS;
                if (tipoOtro == Tipo.MATE) cargar(j, otraMano, mano);
                else avisar(j, "Pon el mate en la otra mano para cargarlo con yerba.", ChatFormatting.YELLOW);
                return InteractionResult.SUCCESS;
            }
            default -> {
                return InteractionResult.PASS;
            }
        }
    }

    private static void llenar(ServerPlayer j, InteractionHand mano, Vec3 donde) {
        j.setItemInHand(mano, Objetos.termo(Agua.FRIA, Objetos.CARGAS_TERMO));
        ServerLevel level = (ServerLevel) j.level();
        level.playSound(null, BlockPos.containing(donde), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.8F, 1.2F);
        avisar(j, "Llenaste el termo con agua fría. Ahora caliéntalo en una fogata, fuego u horno encendido.", ChatFormatting.AQUA);
    }

    private static void calentar(ServerPlayer j, InteractionHand mano, ItemStack termo, Agua agua, Agua nueva, Vec3 donde) {
        if (agua == Agua.VACIO) {
            avisar(j, "El termo está vacío: llénalo primero en el agua.", ChatFormatting.YELLOW);
            return;
        }
        if (agua == nueva || agua == Agua.HERVIDA) {
            avisar(j, agua == Agua.HERVIDA ? "El agua ya está hervida…" : "El agua ya está caliente. ¡A cebar!", ChatFormatting.YELLOW);
            return;
        }
        j.setItemInHand(mano, Objetos.termo(nueva, Objetos.cargas(termo)));
        ServerLevel level = (ServerLevel) j.level();
        BlockPos p = BlockPos.containing(donde);
        level.sendParticles(ParticleTypes.CLOUD, j.getX(), j.getEyeY() - 0.4, j.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
        if (nueva == Agua.HERVIDA) {
            level.playSound(null, p, SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.7F, 1.0F);
            avisar(j, "¡Hirvió el agua! Con esto vas a quemar la yerba… (el agua para el mate no se hierve)", ChatFormatting.RED);
        } else {
            level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.4F, 1.6F);
            avisar(j, "El agua está caliente, justo para el mate. ¡A cebar!", ChatFormatting.GOLD);
        }
    }

    private static void cargar(ServerPlayer j, InteractionHand manoMate, InteractionHand manoYerba) {
        ItemStack mate = j.getItemInHand(manoMate);
        if (Objetos.cebado(mate)) {
            avisar(j, "Ese mate está cebado: tómalo primero.", ChatFormatting.YELLOW);
            return;
        }
        if (Objetos.yerba(mate) == Yerba.CON && Objetos.cebadas(mate) >= Objetos.CEBADAS_POR_YERBA) {
            avisar(j, "El mate ya tiene yerba nueva.", ChatFormatting.YELLOW);
            return;
        }
        boolean cambio = Objetos.yerba(mate) != Yerba.SIN;
        j.getItemInHand(manoYerba).shrink(1);
        j.setItemInHand(manoMate, Objetos.mateConYerba(Objetos.CEBADAS_POR_YERBA));
        j.level().playSound(null, j.blockPosition(), SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 0.6F, 1.4F);
        avisar(j, cambio ? "Cambiaste la yerba. ¡Mate nuevo!" : "Cargaste el mate con yerba. Ahora cébalo con el termo caliente.",
                ChatFormatting.GREEN);
    }

    private static void cebar(ServerPlayer j, InteractionHand manoMate, InteractionHand manoTermo) {
        ItemStack mate = j.getItemInHand(manoMate);
        ItemStack termo = j.getItemInHand(manoTermo);
        Yerba yerba = Objetos.yerba(mate);
        Agua agua = Objetos.agua(termo);
        if (yerba == Yerba.SIN) {
            avisar(j, "El mate no tiene yerba: cárgalo primero (mate en una mano, yerba en la otra).", ChatFormatting.YELLOW);
            return;
        }
        if (yerba == Yerba.LAVADA) {
            avisar(j, "La yerba está lavada. Cámbiala por yerba nueva.", ChatFormatting.YELLOW);
            return;
        }
        if (agua == Agua.VACIO) {
            avisar(j, "El termo está vacío: llénalo en el agua y caliéntalo.", ChatFormatting.YELLOW);
            return;
        }
        if (agua == Agua.FRIA) {
            avisar(j, "El agua está fría. Caliéntala en una fogata, fuego u horno encendido.", ChatFormatting.AQUA);
            return;
        }
        boolean quemado = agua == Agua.HERVIDA;
        int quedanYerba = Objetos.cebadas(mate) - 1;
        int quedanTermo = Objetos.cargas(termo) - 1;
        j.setItemInHand(manoMate, Objetos.mateCebado(quedanYerba, quemado, Objetos.yuyo(mate), Objetos.dulce(mate)));
        j.setItemInHand(manoTermo, Objetos.termo(agua, quedanTermo));
        ServerLevel level = (ServerLevel) j.level();
        level.playSound(null, j.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.35F, 1.8F);
        level.sendParticles(ParticleTypes.CLOUD, j.getX(), j.getEyeY() - 0.3, j.getZ(), 4, 0.1, 0.1, 0.1, 0.01);
        String termoTexto = quedanTermo > 0 ? "quedan " + quedanTermo + " en el termo" : "se acabó el agua del termo";
        avisar(j, quemado ? "🧉 Mate cebado… con agua hervida. Va a estar amargo." : "🧉 Mate cebado (" + termoTexto + ")",
                quemado ? ChatFormatting.RED : ChatFormatting.GOLD);
    }

    private static void agregarYuyo(ServerPlayer j, InteractionHand manoMate, InteractionHand manoYuyo) {
        ItemStack mate = j.getItemInHand(manoMate);
        ItemStack yuyo = j.getItemInHand(manoYuyo);
        if (Objetos.yerba(mate) != Yerba.CON) {
            avisar(j, "Primero carga el mate con yerba nueva.", ChatFormatting.YELLOW);
            return;
        }
        if (Objetos.yuyo(mate) != null) {
            avisar(j, "Este mate ya tiene " + Objetos.yuyo(mate).nombre + ". Cuando cambies la yerba puedes probar otro.", ChatFormatting.YELLOW);
            return;
        }
        Objetos.Yuyo y = Objetos.yuyo(yuyo);
        if (y == null) return;
        yuyo.shrink(1);
        j.setItemInHand(manoMate, Objetos.mateConYerba(Objetos.cebadas(mate), y, Objetos.dulce(mate)));
        j.level().playSound(null, j.blockPosition(), SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.PLAYERS, 0.7F, 1.3F);
        avisar(j, "🌿 Le agregaste " + y.nombre + " al mate. " + y.efecto + ".", ChatFormatting.GREEN);
    }

    private static void endulzar(ServerPlayer j, InteractionHand manoMate, InteractionHand manoAzucar) {
        ItemStack mate = j.getItemInHand(manoMate);
        if (Objetos.yerba(mate) != Yerba.CON) {
            avisar(j, "Primero carga el mate con yerba nueva.", ChatFormatting.YELLOW);
            return;
        }
        if (Objetos.dulce(mate)) {
            avisar(j, "Ya está dulce. ¡No le pongas más que se empalaga!", ChatFormatting.YELLOW);
            return;
        }
        j.getItemInHand(manoAzucar).shrink(1);
        j.setItemInHand(manoMate, Objetos.mateConYerba(Objetos.cebadas(mate), Objetos.yuyo(mate), true));
        j.level().playSound(null, j.blockPosition(), SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 0.5F, 1.8F);
        avisar(j, "🍬 Mate dulce. Ojo: a algunos aldeanos solo les gusta amargo.", ChatFormatting.GREEN);
    }

    private static void pistaMate(ServerPlayer j, ItemStack mate) {
        switch (Objetos.yerba(mate)) {
            case SIN -> avisar(j, "Pon yerba en la otra mano para cargar el mate.", ChatFormatting.YELLOW);
            case LAVADA -> avisar(j, "La yerba está lavada: pon yerba nueva en la otra mano.", ChatFormatting.YELLOW);
            case CON -> avisar(j, "Pon el termo con agua caliente en la otra mano para cebar.", ChatFormatting.YELLOW);
        }
    }

    private static void pistaTermo(ServerPlayer j, ItemStack termo) {
        switch (Objetos.agua(termo)) {
            case VACIO -> avisar(j, "Mira al agua y haz clic derecho para llenar el termo.", ChatFormatting.YELLOW);
            case FRIA -> avisar(j, "Haz clic derecho en una fogata, fuego u horno encendido para calentar el agua.", ChatFormatting.AQUA);
            default -> avisar(j, "Pon el mate con yerba en la otra mano para cebar.", ChatFormatting.YELLOW);
        }
    }

    // ---- Utilidades -----------------------------------------------------------------------

    /** ¿Este bloque calienta el agua? Devuelve CALIENTE, HERVIDA (lava) o null. */
    private static Agua fuente(ServerLevel level, BlockPos pos, BlockState b) {
        if (b.is(Blocks.LAVA_CAULDRON) || b.is(Blocks.LAVA)) return Agua.HERVIDA;
        if (b.getBlock() instanceof CampfireBlock && b.getValue(CampfireBlock.LIT)) return Agua.CALIENTE;
        if (b.getBlock() instanceof AbstractFurnaceBlock && b.getValue(AbstractFurnaceBlock.LIT)) return Agua.CALIENTE;
        if (b.is(Blocks.MAGMA_BLOCK) || b.is(Blocks.FIRE) || b.is(Blocks.SOUL_FIRE)) return Agua.CALIENTE;
        BlockState arriba = level.getBlockState(pos.above());
        if (arriba.is(Blocks.FIRE) || arriba.is(Blocks.SOUL_FIRE)) return Agua.CALIENTE;
        return null;
    }

    private static BlockHitResult mirarLiquido(ServerPlayer j) {
        Vec3 ojo = j.getEyePosition();
        Vec3 fin = ojo.add(j.getLookAngle().scale(j.blockInteractionRange()));
        BlockHitResult r = j.level().clip(new ClipContext(ojo, fin, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, j));
        if (r.getType() != HitResult.Type.BLOCK) return null;
        FluidState f = j.level().getFluidState(r.getBlockPos());
        return f.is(FluidTags.WATER) || f.is(FluidTags.LAVA) ? r : null;
    }

    private static boolean repetido(ServerPlayer j) {
        long ahora = j.level().getGameTime();
        Long antes = ULTIMA.get(j.getUUID());
        if (antes != null && ahora - antes < ESPERA_TICKS) return true;
        ULTIMA.put(j.getUUID(), ahora);
        return false;
    }

    static void avisar(ServerPlayer j, String texto, ChatFormatting color) {
        j.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(texto).withStyle(color)));
    }

    private static void sonar(ServerPlayer j, SoundEvent s, float vol, float tono) {
        j.level().playSound(null, j.blockPosition(), s, SoundSource.PLAYERS, vol, tono);
    }

    public static void olvidar(UUID id) {
        ULTIMA.remove(id);
    }
}

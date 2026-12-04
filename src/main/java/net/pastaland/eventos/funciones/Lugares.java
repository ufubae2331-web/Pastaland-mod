package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.datos.DatosEvento;

import java.util.ArrayList;
import java.util.UUID;

/** Utilidades de lugares y entregas compartidas por la búsqueda del tesoro, los renos perdidos y otros. */
public final class Lugares {

    private Lugares() {
    }

    /** Punto de aparición del mundo. */
    public static BlockPos spawn(MinecraftServer server) {
        return server.overworld().getRespawnData().pos();
    }

    /** Un punto al azar a entre {@code min} y {@code max} bloques del centro. */
    public static int[] puntoAlAzar(RandomSource r, BlockPos centro, int min, int max) {
        double ang = r.nextDouble() * Math.PI * 2;
        int d = min + r.nextInt(Math.max(1, max - min + 1));
        return new int[]{centro.getX() + (int) Math.round(Math.cos(ang) * d), centro.getZ() + (int) Math.round(Math.sin(ang) * d)};
    }

    /** Dirección cardinal (norte = -Z) desde el spawn. */
    public static String direccion(int dx, int dz) {
        double ang = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = norte, 90 = este
        String[] nombres = {"norte", "noreste", "este", "sureste", "sur", "suroeste", "oeste", "noroeste"};
        return nombres[Math.floorMod((int) Math.round(ang / 45.0), 8)];
    }

    /** Pista del tipo "al noreste del spawn, a unos 350 bloques, en una taiga nevada". */
    public static MutableComponent pista(ServerLevel level, int x, int z) {
        BlockPos s = spawn(level.getServer());
        int dx = x - s.getX();
        int dz = z - s.getZ();
        int dist = (int) Math.round(Math.sqrt((double) dx * dx + (double) dz * dz) / 50.0) * 50;
        // El bioma se consulta sin cargar el chunk (si no está cargado, lo calcula el generador).
        String bioma = level.getBiome(new BlockPos(x, 64, z)).unwrapKey()
                .map(k -> "biome." + k.identifier().getNamespace() + "." + k.identifier().getPath()).orElse("biome.minecraft.plains");
        return Component.literal("al " + direccion(dx, dz) + " del spawn, a unos " + Math.max(50, dist) + " bloques, en ")
                .withStyle(ChatFormatting.WHITE)
                .append(Component.translatable(bioma).withStyle(ChatFormatting.AQUA));
    }

    /** Suelo firme en (x, z), solo si el chunk ya está cargado (nunca fuerza a generarlo). */
    public static Vec3 suelo(ServerLevel level, int x, int z) {
        BlockPos base = new BlockPos(x, 0, z);
        if (!level.isLoaded(base)) return null;
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base);
        BlockState aqui = level.getBlockState(pos);
        double y = pos.getY() + (aqui.is(Blocks.SNOW) ? 0.125 * aqui.getValue(SnowLayerBlock.LAYERS) : 0);
        return new Vec3(x + 0.5, y, z + 0.5);
    }

    /** ¿Hay algún jugador (no espectador) a menos de {@code radio} bloques en horizontal? */
    public static ServerPlayer jugadorCerca(ServerLevel level, double x, double z, double radio) {
        for (ServerPlayer j : level.players()) {
            if (j.isSpectator()) continue;
            double dx = j.getX() - x;
            double dz = j.getZ() - z;
            if (dx * dx + dz * dz <= radio * radio) return j;
        }
        return null;
    }

    /** Da el objeto si el jugador está conectado; si no, lo guarda para cuando entre. */
    public static void entregar(MinecraftServer server, String uuid, net.minecraft.world.item.ItemStack stack) {
        ServerPlayer j = server.getPlayerList().getPlayer(UUID.fromString(uuid));
        if (j != null) {
            // Con el inventario lleno no se suelta al suelo (en la guarida se perdería): al cofre de ender o, si
            // tampoco cabe, se guarda para la próxima vez que entre.
            net.minecraft.world.item.ItemStack copia = stack.copy();
            if (j.getInventory().add(copia) || copia.isEmpty()) return;
            copia = j.getEnderChestInventory().addItem(copia);
            if (copia.isEmpty()) {
                j.sendSystemMessage(net.minecraft.network.chat.Component.literal("🎒 Tu inventario estaba lleno: el premio está en tu cofre de ender.")
                        .withStyle(net.minecraft.ChatFormatting.GOLD));
                return;
            }
            j.sendSystemMessage(net.minecraft.network.chat.Component.literal("🎒 Tu inventario estaba lleno: recibirás el premio la próxima vez que entres.")
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
            stack = copia;
        }
        DatosEvento.get().pendientes.computeIfAbsent(uuid, k -> new ArrayList<>()).add(Estadisticas.aJson(server, stack));
        DatosEvento.marcar();
    }

    public static String nombre(String uuid) {
        return DatosEvento.get().nombres.getOrDefault(uuid, "?");
    }
}

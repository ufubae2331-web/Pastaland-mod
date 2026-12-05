package net.pastaland.eventos.krampus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.Lugares;
import net.pastaland.eventos.funciones.Piezas;

import java.util.Comparator;
import java.util.List;

/**
 * Récords de la Pesadilla: cuánto tardó cada grupo desde que entró en la casa hasta vencer al Krampus. Los cinco
 * mejores quedan en un cartel en el spawn (los de modo pesadilla, marcados con ☠).
 */
final class Records {

    private Records() {
    }

    private static final int MAXIMO = 20;
    private static Display.TextDisplay cartel;

    /** Apunta el tiempo del grupo y lo anuncia (con aviso si es récord). */
    static void registrar(MinecraftServer srv, List<String> nombres, int segundos, boolean dificil) {
        if (segundos <= 0 || nombres.isEmpty()) return;
        DatosEvento d = DatosEvento.get();
        String grupo = nombres.size() <= 4 ? String.join(", ", nombres)
                : String.join(", ", nombres.subList(0, 3)) + " y " + (nombres.size() - 3) + " más";
        boolean record = d.pesadillaRecords.stream().filter(m -> m.dificil() == dificil).allMatch(m -> segundos < m.segundos());
        d.pesadillaRecords.add(new DatosEvento.Marca(grupo, segundos, dificil, PastaLandEventos.config().ahora().getYear()));
        d.pesadillaRecords.sort(Comparator.comparingInt(DatosEvento.Marca::segundos));
        while (d.pesadillaRecords.size() > MAXIMO) d.pesadillaRecords.remove(d.pesadillaRecords.size() - 1);
        DatosEvento.marcar();
        quitarCartel();
        MutableComponent c = Component.literal("⏱ Tiempo del grupo: " + reloj(segundos) + (dificil ? " ☠ modo pesadilla" : "")).withStyle(ChatFormatting.AQUA);
        if (record) c.append(Component.literal("  ¡NUEVO RÉCORD!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        srv.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(c), false);
    }

    static String reloj(int s) {
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    /** Pone el cartel cuando alguien anda cerca del spawn y lo quita cuando no (como el de las casas iluminadas). */
    static void mantenerCartel(MinecraftServer srv) {
        ServerLevel level = srv.overworld();
        List<DatosEvento.Marca> marcas = DatosEvento.get().pesadillaRecords;
        if (marcas.isEmpty()) {
            quitarCartel();
            return;
        }
        BlockPos s = Lugares.spawn(srv);
        // Si alguien lo borró o se movió el spawn, se vuelve a poner.
        if (cartel != null && (cartel.isRemoved() || Math.abs(cartel.getX() - s.getX() - 0.5) > 1 || Math.abs(cartel.getZ() - s.getZ() + 3.5) > 1)) {
            quitarCartel();
        }
        boolean cerca = Lugares.jugadorCerca(level, s.getX(), s.getZ(), 48) != null;
        if (cerca && cartel == null && level.isLoaded(s)) {
            Vec3 pos = new Vec3(s.getX() + 0.5, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, s).getY() + 3.2, s.getZ() - 3.5);
            MutableComponent texto = Component.literal("😈 Récords de la Pesadilla del Krampus\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
            for (int i = 0; i < Math.min(5, marcas.size()); i++) {
                DatosEvento.Marca m = marcas.get(i);
                String medalla = i == 0 ? "🥇" : i == 1 ? "🥈" : i == 2 ? "🥉" : (i + 1) + ".";
                texto.append(Component.literal("\n" + medalla + " " + reloj(m.segundos()) + "  ").withStyle(ChatFormatting.GOLD))
                        .append(Component.literal(m.grupo()).withStyle(ChatFormatting.WHITE))
                        .append(Component.literal(m.dificil() ? "  ☠" : "").withStyle(ChatFormatting.RED))
                        .append(Component.literal("  (" + m.ano() + ")").withStyle(ChatFormatting.DARK_GRAY));
            }
            cartel = Piezas.texto(level, pos, texto);
            cartel.setViewRange(1.0F);
            Piezas.anadir(level, cartel);
        } else if (!cerca && cartel != null) {
            quitarCartel();
        }
    }

    static void quitarCartel() {
        if (cartel != null) Piezas.quitar(cartel);
        cartel = null;
    }
}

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

    private static final int MAXIMO = 60;
    private static Display.TextDisplay cartel;

    /** Apunta el tiempo del grupo y lo anuncia (con aviso si es récord). */
    static void registrar(MinecraftServer srv, List<String> nombres, int segundos, boolean dificil) {
        if (segundos <= 0 || nombres.isEmpty()) return;
        DatosEvento d = DatosEvento.get();
        String grupo = nombres.size() <= 4 ? String.join(", ", nombres)
                : String.join(", ", nombres.subList(0, 3)) + " y " + (nombres.size() - 3) + " más";
        int n = nombres.size();
        String hoy = PastaLandEventos.config().ahora().toLocalDate().toString();
        boolean record = d.pesadillaRecords.stream().filter(m -> m.dificil() == dificil).allMatch(m -> segundos < m.segundos());
        boolean recordGrupo = d.pesadillaRecords.stream().filter(m -> m.dificil() == dificil && categoria(m.jugadores()) == categoria(n)).allMatch(m -> segundos < m.segundos());
        boolean recordHoy = d.pesadillaRecords.stream().filter(m -> hoy.equals(m.fecha())).allMatch(m -> segundos < m.segundos());
        d.pesadillaRecords.add(new DatosEvento.Marca(grupo, segundos, dificil, PastaLandEventos.config().ahora().getYear(), n, hoy));
        d.pesadillaRecords.sort(Comparator.comparingInt(DatosEvento.Marca::segundos));
        while (d.pesadillaRecords.size() > MAXIMO) d.pesadillaRecords.remove(d.pesadillaRecords.size() - 1);
        DatosEvento.marcar();
        quitarCartel();
        MutableComponent c = Component.literal("⏱ Tiempo del grupo: " + reloj(segundos) + (dificil ? " ☠ modo pesadilla" : "")).withStyle(ChatFormatting.AQUA);
        if (record) c.append(Component.literal("  ¡NUEVO RÉCORD!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        else if (recordGrupo) c.append(Component.literal("  ¡Récord para " + nombreCategoria(n) + "!").withStyle(ChatFormatting.GOLD));
        else if (recordHoy) c.append(Component.literal("  ¡Mejor tiempo de hoy!").withStyle(ChatFormatting.YELLOW));
        srv.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(c), false);
    }

    /** 1, 2, 3 o 4 (4 = cuatro o más); 0 = marca vieja sin dato. */
    private static int categoria(int jugadores) {
        return Math.min(4, Math.max(0, jugadores));
    }

    private static String nombreCategoria(int n) {
        return switch (categoria(n)) {
            case 1 -> "en solitario";
            case 2 -> "parejas";
            case 3 -> "grupos de 3";
            default -> "grupos de 4 o más";
        };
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
        if (cartel != null && (cartel.isRemoved() || cartel.level() != level || level.getEntity(cartel.getId()) != cartel || Math.abs(cartel.getX() - s.getX() - 0.5) > 1 || Math.abs(cartel.getZ() - s.getZ() + 3.5) > 1)) {
            quitarCartel();
        }
        boolean cerca = Lugares.jugadorCerca(level, s.getX(), s.getZ(), 48) != null;
        if (cerca && cartel == null && level.isLoaded(s)) {
            // La altura se mide donde va el cartel (y en el spawn), para que no quede metido en una ladera.
            int suelo = Math.max(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, s).getY(),
                    level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, s.offset(0, 0, -4)).getY());
            Vec3 pos = new Vec3(s.getX() + 0.5, suelo + 3.2, s.getZ() - 3.5);
            MutableComponent texto = Component.literal("😈 Récords de la Pesadilla del Krampus\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
            for (int i = 0; i < Math.min(5, marcas.size()); i++) {
                DatosEvento.Marca m = marcas.get(i);
                String medalla = i == 0 ? "🥇" : i == 1 ? "🥈" : i == 2 ? "🥉" : (i + 1) + ".";
                texto.append(Component.literal("\n" + medalla + " " + reloj(m.segundos()) + "  ").withStyle(ChatFormatting.GOLD))
                        .append(Component.literal(m.grupo()).withStyle(ChatFormatting.WHITE))
                        .append(Component.literal(m.dificil() ? "  ☠" : "").withStyle(ChatFormatting.RED))
                        .append(Component.literal("  (" + m.ano() + ")").withStyle(ChatFormatting.DARK_GRAY));
            }
            // El mejor de cada tamaño de grupo y el de hoy.
            MutableComponent cat = Component.literal("");
            for (int k = 1; k <= 4; k++) {
                int kk = k;
                marcas.stream().filter(m -> categoria(m.jugadores()) == kk).findFirst().ifPresent(m ->
                        cat.append(Component.literal("\n" + (kk == 1 ? "👤 Solo" : kk == 4 ? "👥 4+" : "👥 " + kk) + ": ").withStyle(ChatFormatting.AQUA))
                                .append(Component.literal(reloj(m.segundos()) + " " + m.grupo() + (m.dificil() ? " ☠" : "")).withStyle(ChatFormatting.GRAY)));
            }
            if (!cat.getSiblings().isEmpty()) texto.append(Component.literal("\n\nMejor por grupo").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.UNDERLINE)).append(cat);
            String hoy = PastaLandEventos.config().ahora().toLocalDate().toString();
            marcas.stream().filter(m -> hoy.equals(m.fecha())).findFirst().ifPresent(m ->
                    texto.append(Component.literal("\n\n📅 Hoy: ").withStyle(ChatFormatting.YELLOW))
                            .append(Component.literal(reloj(m.segundos()) + " " + m.grupo() + (m.dificil() ? " ☠" : "")).withStyle(ChatFormatting.WHITE)));
            cartel = Piezas.texto(level, pos, texto);
            cartel.setViewRange(1.0F);
            Piezas.anadir(level, cartel);
            PastaLandEventos.LOGGER.info("[Pesadilla] Cartel de récords en {}", BlockPos.containing(pos).toShortString());
        } else if (!cerca && cartel != null) {
            quitarCartel();
        }
    }

    static void quitarCartel() {
        if (cartel != null) Piezas.quitar(cartel);
        cartel = null;
    }
}

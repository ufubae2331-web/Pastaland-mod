package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.datos.DatosEvento.Posicion;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Concurso de casas iluminadas: cada uno registra su casa, los demás la visitan y votan estando allí.
 * Por la noche, sobre las casas inscritas salen destellos para que se encuentren desde lejos. Al terminar,
 * el ganador queda en un cartel en el spawn hasta el año siguiente.
 */
public final class CasasIluminadas {

    private static final DustParticleOptions[] COLORES = {new DustParticleOptions(0xFF3030, 1.4F),
            new DustParticleOptions(0x30FF60, 1.4F), new DustParticleOptions(0xFFD34A, 1.4F), new DustParticleOptions(0x40A0FF, 1.4F)};
    /** Distancia máxima a la casa para poder votarla. */
    private static final int RADIO_VOTO = 40;

    private static Display.TextDisplay cartel;

    private CasasIluminadas() {
    }

    private static boolean activas() {
        return GestorEvento.activo() && PastaLandEventos.config().casasIluminadas;
    }

    // ---- Comandos de los jugadores -------------------------------------------------------------

    public static String registrar(ServerPlayer j) {
        if (!activas()) return "El concurso de casas iluminadas no está activo.";
        if (!j.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return "Tu casa tiene que estar en el Overworld.";
        BlockPos p = j.blockPosition();
        DatosEvento d = DatosEvento.get();
        String id = j.getUUID().toString();
        d.casas.put(id, new Posicion("minecraft:overworld", p.getX(), p.getY(), p.getZ()));
        d.nombres.put(id, j.getGameProfile().name());
        DatosEvento.marcar();
        return null;
    }

    public static String quitarMia(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        String id = j.getUUID().toString();
        if (d.casas.remove(id) == null) return "No tienes ninguna casa inscrita.";
        d.casasVotos.values().removeIf(v -> v.equals(id));
        DatosEvento.marcar();
        return null;
    }

    /** Vota la casa más cercana (hay que estar a menos de {@link #RADIO_VOTO} bloques). */
    public static String votar(ServerPlayer j) {
        if (!activas()) return "El concurso de casas iluminadas no está activo.";
        DatosEvento d = DatosEvento.get();
        String yo = j.getUUID().toString();
        String mejor = null;
        double mejorD = Double.MAX_VALUE;
        for (Map.Entry<String, Posicion> e : d.casas.entrySet()) {
            Posicion p = e.getValue();
            double dist = j.distanceToSqr(p.x() + 0.5, p.y(), p.z() + 0.5);
            if (dist < mejorD) {
                mejorD = dist;
                mejor = e.getKey();
            }
        }
        if (mejor == null || mejorD > RADIO_VOTO * RADIO_VOTO) return "Tienes que estar delante de una casa inscrita para votarla (/navidad casas).";
        if (mejor.equals(yo)) return "No puedes votar tu propia casa. ¡Ve a ver las de los demás!";
        d.casasVotos.put(yo, mejor);
        DatosEvento.marcar();
        j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("💡 Votaste la casa de " + Lugares.nombre(mejor)
                + ". Puedes cambiar tu voto cuando quieras.").withStyle(ChatFormatting.GREEN)));
        return null;
    }

    private static Map<String, Integer> recuento() {
        Map<String, Integer> votos = new HashMap<>();
        for (String v : DatosEvento.get().casasVotos.values()) votos.merge(v, 1, Integer::sum);
        return votos;
    }

    public static Component lista(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        MutableComponent m = GestorEvento.prefijo().append(Component.literal("💡 Casas iluminadas").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (d.casas.isEmpty()) m.append(Component.literal("\n Nadie inscribió su casa todavía. Ponte en tu casa y usa /navidad casas inscribir")
                .withStyle(ChatFormatting.GRAY));
        Map<String, Integer> votos = recuento();
        for (Map.Entry<String, Posicion> e : d.casas.entrySet()) {
            Posicion p = e.getValue();
            m.append(Component.literal("\n • " + Lugares.nombre(e.getKey())).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" en " + p.x() + " " + p.y() + " " + p.z()).withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(" · " + votos.getOrDefault(e.getKey(), 0) + " votos").withStyle(ChatFormatting.GOLD));
        }
        String mio = d.casasVotos.get(j.getUUID().toString());
        m.append(Component.literal("\n Tu voto: " + (mio == null ? "ninguno" : Lugares.nombre(mio))
                + ". Para votar, ve a la casa y usa /navidad casas votar").withStyle(ChatFormatting.DARK_GRAY));
        if (!d.casasGanador.isEmpty()) m.append(Component.literal("\n Último ganador: " + d.casasGanador + " (" + d.casasAno + ")").withStyle(ChatFormatting.AQUA));
        return m;
    }

    // ---- Final del concurso ---------------------------------------------------------------------

    /** Cierra el concurso, premia al ganador y pone el cartel. Devuelve un error o null. */
    public static String terminar(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        Map<String, Integer> votos = recuento();
        if (votos.isEmpty()) return "Todavía no hay votos.";
        List<Map.Entry<String, Integer>> orden = votos.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())).toList();
        String ganador = orden.get(0).getKey();
        int ano = Resumen.anoEvento();
        d.casasGanador = Lugares.nombre(ganador);
        d.casasAno = ano;
        d.casasVotos.clear();
        DatosEvento.marcar();
        ItemStack trofeo = new ItemStack(Items.GLOWSTONE);
        trofeo.set(DataComponents.CUSTOM_NAME, Component.literal("Trofeo · Casa mejor iluminada " + ano)
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true)));
        trofeo.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(orden.get(0).getValue() + " votos · PastaLand").withStyle(ChatFormatting.GRAY))));
        trofeo.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        Lugares.entregar(server, ganador, trofeo);
        Lugares.entregar(server, ganador, new ItemStack(Items.DIAMOND, 4));
        Lugares.entregar(server, ganador, new ItemStack(Items.SEA_LANTERN, 16));
        quitarCartel();
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("💡 ¡La casa mejor iluminada es la de ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(d.casasGanador).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" con " + orden.get(0).getValue() + " votos! Su nombre queda en el cartel del spawn.")
                        .withStyle(ChatFormatting.WHITE)), false);
        return null;
    }

    // ---- Tick: destellos y cartel -----------------------------------------------------------

    public static void alTick(MinecraftServer server, int tick) {
        ServerLevel level = server.overworld();
        if (tick % 20 == 0) mantenerCartel(level);
        if (!activas() || tick % 10 != 0) return;
        long hora = level.getDayTime() % 24000;
        if (hora < 12500 || hora > 23500) return; // Solo de noche.
        int i = 0;
        for (Posicion p : DatosEvento.get().casas.values()) {
            i++;
            if (Lugares.jugadorCerca(level, p.x(), p.z(), 96) == null) continue;
            DustParticleOptions c = COLORES[(i + tick / 10) % COLORES.length];
            level.sendParticles(c, true, false, p.x() + 0.5, p.y() + 8, p.z() + 0.5, 3, 0.6, 1.2, 0.6, 0);
            if (tick % 40 == 0) level.sendParticles(ParticleTypes.FIREWORK, true, false, p.x() + 0.5, p.y() + 10, p.z() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
        }
    }

    private static void mantenerCartel(ServerLevel level) {
        DatosEvento d = DatosEvento.get();
        if (d.casasGanador.isEmpty()) {
            quitarCartel();
            return;
        }
        BlockPos s = Lugares.spawn(level.getServer());
        boolean cerca = Lugares.jugadorCerca(level, s.getX(), s.getZ(), 48) != null;
        if (cerca && cartel == null && level.isLoaded(s)) {
            Vec3 pos = new Vec3(s.getX() + 0.5, level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, s).getY() + 3.2,
                    s.getZ() + 2.5);
            cartel = Piezas.texto(level, pos, Component.literal("💡 Casa mejor iluminada " + d.casasAno + "\n").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal(d.casasGanador).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)));
            cartel.setViewRange(1.0F);
            Piezas.anadir(level, cartel);
        } else if (!cerca && cartel != null) {
            quitarCartel();
        }
    }

    public static void quitarCartel() {
        if (cartel != null) Piezas.quitar(cartel);
        cartel = null;
    }

    /** Para el OP: borra el cartel del spawn. */
    public static void borrarGanador() {
        DatosEvento.get().casasGanador = "";
        DatosEvento.marcar();
        quitarCartel();
    }
}

package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lista de buenos y malos: Papá Noel apunta lo que hace cada jugador durante el evento.
 * Los buenos reciben mejores tratos; los malos, carbón y alguna visita del Krampus.
 */
public final class BuenosMalos {

    public enum Estado { BUENO, NORMAL, MALO }

    /** Tope de puntos buenos por comerciar o criar animales, para que no baste con granjas. */
    private static final int TOPE_BUENAS_RUTINA = 30;
    private static long diaVisitas = -1;
    /** Tratos hechos con cada Papá Noel por cada jugador: "santa|jugador" -> usos por oferta. */
    private static final Map<String, int[]> USOS = new HashMap<>();

    private BuenosMalos() {
    }

    private static boolean activo() {
        return GestorEvento.activo() && PastaLandEventos.config().buenosMalos;
    }

    public static Estado estado(UUID jugador) {
        DatosEvento d = DatosEvento.get();
        int buenas = d.buenas.getOrDefault(jugador.toString(), 0);
        int malas = d.malas.getOrDefault(jugador.toString(), 0);
        if (malas > 0 && malas * 3 > buenas) return Estado.MALO;
        // Un descuido no condena para siempre: cada punto malo pide 5 buenos más.
        if (buenas >= 10 + 5 * malas) return Estado.BUENO;
        return Estado.NORMAL;
    }

    /**
     * Puntos puestos a mano por un OP (también a jugadores desconectados). {@code puntos} puede ser negativo
     * para quitar. Devuelve el texto con el resultado.
     */
    public static String ajustar(UUID jugador, String nombre, boolean buena, int puntos) {
        DatosEvento d = DatosEvento.get();
        String id = jugador.toString();
        d.nombres.put(id, nombre);
        var mapa = buena ? d.buenas : d.malas;
        int nuevo = Math.max(0, mapa.getOrDefault(id, 0) + puntos);
        mapa.put(id, nuevo);
        DatosEvento.marcar();
        return nombre + ": " + d.buenas.getOrDefault(id, 0) + " buenas, " + d.malas.getOrDefault(id, 0) + " malas → "
                + switch (estado(jugador)) {
                    case BUENO -> "lista de buenos 😇";
                    case MALO -> "lista de malos 😈";
                    case NORMAL -> "ninguna lista";
                };
    }

    public static void reiniciar(UUID jugador) {
        DatosEvento.get().buenas.remove(jugador.toString());
        DatosEvento.get().malas.remove(jugador.toString());
        DatosEvento.marcar();
    }

    private static void apuntar(ServerPlayer j, boolean buena, int puntos, String motivo) {
        DatosEvento d = DatosEvento.get();
        String id = j.getUUID().toString();
        d.nombres.put(id, j.getGameProfile().name());
        Estado antes = estado(j.getUUID());
        if (buena) {
            DatosEvento.sumar(d.buenas, id, puntos);
        } else {
            DatosEvento.sumar(d.malas, id, puntos);
            j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                    "📜 Papá Noel lo ha visto: " + motivo + ".").withStyle(ChatFormatting.RED)));
        }
        Estado ahora = estado(j.getUUID());
        if (antes != ahora) {
            j.sendSystemMessage(GestorEvento.prefijo().append(switch (ahora) {
                case BUENO -> Component.literal("📜 ¡Ahora estás en la lista de los buenos! Papá Noel te tratará mejor.").withStyle(ChatFormatting.GREEN);
                case MALO -> Component.literal("📜 Estás en la lista de los malos… cuidado con el Krampus.").withStyle(ChatFormatting.DARK_RED);
                case NORMAL -> Component.literal("📜 Ya no estás en ninguna lista. ¡Sigue portándote bien!").withStyle(ChatFormatting.YELLOW);
            }));
        }
    }

    private static void rutina(ServerPlayer j) {
        String id = j.getUUID().toString();
        int actuales = DatosEvento.get().buenas.getOrDefault(id, 0);
        if (actuales < TOPE_BUENAS_RUTINA) apuntar(j, true, 1, "");
    }

    // ---- Ganchos -----------------------------------------------------------------------

    public static void alMatar(ServerLevel level, Entity asesino, LivingEntity victima) {
        if (asesino instanceof ServerPlayer p && victima instanceof net.minecraft.world.entity.monster.Creeper) {
            Estadisticas.sumar(p, Estadisticas.KRAMPUS, 1);
        }
        if (!activo() || !(asesino instanceof ServerPlayer j)) return;
        if (victima instanceof Villager) apuntar(j, false, 3, "has matado a un aldeano");
        else if (victima instanceof IronGolem) apuntar(j, false, 2, "has matado a un gólem de hierro");
        else if (victima instanceof SnowGolem) apuntar(j, false, 1, "has matado a un muñeco de nieve");
        else if (victima instanceof WanderingTrader) apuntar(j, false, 2, "has matado a un comerciante");
        else if (victima instanceof TamableAnimal t && t.isTame()) apuntar(j, false, 2, "has matado a una mascota");
    }

    public static void alComerciar(ServerPlayer j, Entity comerciante) {
        if (comerciante instanceof Villager) Estadisticas.sumar(j, Estadisticas.COMERCIO, 1);
        if (activo() && comerciante instanceof Villager) rutina(j);
    }

    public static void alCriar(ServerPlayer j) {
        Estadisticas.sumar(j, Estadisticas.CRIAS, 1);
        if (activo()) rutina(j);
    }

    private static final Map<UUID, java.time.LocalDate> DONO_HOY = new java.util.HashMap<>();

    /** Donar al árbol suma 2 puntos, una vez al día (si no, se farmeaban). */
    public static void alDonar(ServerPlayer j) {
        java.time.LocalDate hoy = PastaLandEventos.config().ahora().toLocalDate();
        if (activo() && !hoy.equals(DONO_HOY.put(j.getUUID(), hoy))) apuntar(j, true, 2, "");
    }

    // ---- Tratos de Papá Noel ------------------------------------------------------------

    /** Prepara las ofertas de Papá Noel para este jugador justo antes de abrir la ventana de comercio. */
    public static void prepararOfertas(WanderingTrader santa, ServerPlayer j) {
        MerchantOffers ofertas = santa.getOffers();
        ofertas.clear();
        int usos = PastaLandEventos.config().papaNoelUsos;
        Estado e = activo() ? estado(j.getUUID()) : Estado.NORMAL;
        switch (e) {
            case MALO -> ofertas.add(new MerchantOffer(new ItemCost(Items.MILK_BUCKET, 1), new ItemStack(Items.COAL, 10), usos, 0, 0F));
            case BUENO -> {
                ofertas.add(new MerchantOffer(new ItemCost(Items.MILK_BUCKET, 1), Premios.galletas(8), usos, 1, 0F));
                ofertas.add(new MerchantOffer(Premios.costeGalletas(20),
                        Premios.saco("Regalo de Papá Noel", Premios.contenidoRegalo(j.getRandom())), 3, 1, 0F));
                if (PastaLandEventos.config().villancicos) {
                    ofertas.add(new MerchantOffer(Premios.costeGalletas(16), Premios.disco(j.getRandom().nextInt(4)), 2, 1, 0F));
                }
            }
            case NORMAL -> ofertas.add(new MerchantOffer(new ItemCost(Items.MILK_BUCKET, 1), Premios.galletas(6), usos, 1, 0F));
        }
        int[] hechos = USOS.get(clave(santa, j));
        if (hechos != null) {
            for (int i = 0; i < Math.min(hechos.length, ofertas.size()); i++) {
                for (int k = 0; k < hechos[i]; k++) ofertas.get(i).increaseUses();
            }
        }
    }

    public static void alTratoConPapaNoel(WanderingTrader santa, ServerPlayer j, MerchantOffer oferta) {
        Estadisticas.sumar(j, Estadisticas.TRATOS, 1);
        int i = santa.getOffers().indexOf(oferta);
        if (i < 0) return;
        USOS.computeIfAbsent(clave(santa, j), k -> new int[4])[Math.min(i, 3)]++;
    }

    private static String clave(WanderingTrader santa, ServerPlayer j) {
        return santa.getUUID() + "|" + estado(j.getUUID()) + "|" + j.getUUID();
    }

    /** A medianoche el Krampus visita a cada jugador de la lista de malos. */
    public static void alTick(MinecraftServer server) {
        if (!activo()) return;
        ServerLevel level = server.overworld();
        long hora = level.getDayTime() % 24000;
        long dia = level.getDayTime() / 24000;
        if (hora < 18000 || hora > 18200 || dia == diaVisitas) return;
        diaVisitas = dia;
        for (ServerPlayer j : level.players()) {
            if (estado(j.getUUID()) != Estado.MALO || j.isSpectator() || j.isCreative()) continue;
            if (Krampus.aparecer(j, 8, 14) != null) {
                j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                        "😈 El Krampus viene a por los niños malos… ¡corre!").withStyle(ChatFormatting.DARK_RED)));
            }
        }
    }

    // ---- Listas -------------------------------------------------------------------------

    public static Component lista() {
        DatosEvento d = DatosEvento.get();
        List<String> buenos = new ArrayList<>();
        List<String> malos = new ArrayList<>();
        for (String id : d.nombres.keySet()) {
            Estado e = estado(UUID.fromString(id));
            if (e == Estado.BUENO) buenos.add(d.nombres.get(id));
            if (e == Estado.MALO) malos.add(d.nombres.get(id));
        }
        StringBuilder puntos = new StringBuilder();
        for (String id : d.nombres.keySet()) {
            int b = d.buenas.getOrDefault(id, 0), m = d.malas.getOrDefault(id, 0);
            if (b == 0 && m == 0) continue;
            puntos.append("\n   ").append(d.nombres.get(id)).append(": ").append(b).append(" buenas, ").append(m).append(" malas");
        }
        return Component.literal("📜 Lista de Papá Noel").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("\n 😇 Buenos: ").withStyle(ChatFormatting.GREEN))
                .append(Component.literal(buenos.isEmpty() ? "nadie todavía" : String.join(", ", buenos)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal("\n 😈 Malos: ").withStyle(ChatFormatting.RED))
                .append(Component.literal(malos.isEmpty() ? "nadie" : String.join(", ", malos)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(puntos.isEmpty() ? "" : "\n 📊 Puntos:" + puntos).withStyle(ChatFormatting.GRAY))
                .append(Component.literal("\n (Buenos: 10+ buenas y 0 malas. Malos: malas × 3 > buenas)").withStyle(ChatFormatting.DARK_GRAY));
    }
}

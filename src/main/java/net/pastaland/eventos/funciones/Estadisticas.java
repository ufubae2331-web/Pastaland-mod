package net.pastaland.eventos.funciones;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Estadísticas de cada jugador durante el evento. Las usan las misiones diarias, el resumen final y los
 * títulos del salón de la fama. Solo cuentan mientras el evento está activo.
 */
public final class Estadisticas {

    public static final String REGALOS = "regalos";
    public static final String KRAMPUS = "krampus";
    public static final String IMPACTOS = "impactos";
    public static final String DONACIONES = "donaciones";
    public static final String CARRERAS = "carreras";
    public static final String MISIONES = "misiones";
    public static final String ENCARGOS = "encargos";
    public static final String CONCURSOS = "concursos";
    public static final String TRATOS = "tratos";
    public static final String MUNECOS = "munecos";
    public static final String CRIAS = "crias";
    public static final String COMERCIO = "comercio";
    public static final String BOLAS_GANADAS = "bolas_ganadas";
    public static final String TESOROS = "tesoros";
    public static final String RENOS = "renos";
    public static final String KRAMPUS_GIGANTE = "krampus_gigante";
    public static final String MERCADILLO = "mercadillo";

    private Estadisticas() {
    }

    public static int get(String uuid, String clave) {
        Map<String, Integer> m = DatosEvento.get().estadisticas.get(uuid);
        return m == null ? 0 : m.getOrDefault(clave, 0);
    }

    /** Suma a la estadística y avanza las misiones diarias que la usen. */
    public static void sumar(ServerPlayer j, String clave, int n) {
        if (!GestorEvento.activo()) return;
        String id = j.getUUID().toString();
        DatosEvento d = DatosEvento.get();
        d.nombres.put(id, j.getGameProfile().name());
        d.estadisticas.computeIfAbsent(id, k -> new HashMap<>()).merge(clave, n, Integer::sum);
        DatosEvento.marcar();
        Misiones.alProgresar(j, clave, n);
    }

    // ---- JSON de objetos (para guardar objetos en los datos del evento) ----------------------

    public static String aJson(MinecraftServer server, ItemStack s) {
        RegistryOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return ItemStack.CODEC.encodeStart(ops, s).result().map(JsonElement::toString).orElse("{}");
    }

    public static Optional<ItemStack> deJson(MinecraftServer server, String json) {
        try {
            RegistryOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            return ItemStack.CODEC.parse(ops, JsonParser.parseString(json)).result();
        } catch (RuntimeException e) {
            PastaLandEventos.LOGGER.warn("Objeto guardado ilegible: {}", json);
            return Optional.empty();
        }
    }
}

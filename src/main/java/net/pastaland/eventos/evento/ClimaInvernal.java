package net.pastaland.eventos.evento;

import it.unimi.dsi.fastutil.longs.Long2FloatLinkedOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.pastaland.eventos.PastaLandEventos;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Convierte temporalmente todos los biomas del Overworld en biomas fríos y los restaura al terminar.
 * <p>
 * Cambiar el clima del propio bioma (en lugar de simular nieve aparte) hace que toda la lógica vanilla
 * funcione sola: la lluvia pasa a ser nieve, la nieve se acumula en el suelo, los calderos se llenan de
 * nieve en polvo, etc. Los clientes reciben estos datos al conectarse (ver {@code SynchronizeRegistriesTaskMixin}),
 * así que también ven nevar en desiertos, junglas y sabanas sin instalar nada.
 * <p>
 * Nunca se toca el archivo del mundo: el cambio vive solo en memoria y se deshace al desactivar el evento
 * o al apagar el servidor.
 */
public final class ClimaInvernal {

    /** Temperatura usada durante el evento. Por debajo de 0.15 vanilla considera que nieva. */
    private static final float TEMPERATURA_INVERNAL = 0.0F;

    /** Clima original de cada bioma modificado. Solo contiene biomas que originalmente NO eran fríos. */
    private static final Map<Biome, Biome.ClimateSettings> ORIGINALES = Collections.synchronizedMap(new IdentityHashMap<>());

    private ClimaInvernal() {
    }

    public static synchronized void aplicar(MinecraftServer server) {
        if (!ORIGINALES.isEmpty()) {
            return;
        }
        Registry<Biome> biomas = server.registryAccess().lookupOrThrow(Registries.BIOME);
        int modificados = 0;
        for (Holder.Reference<Biome> holder : biomas.listElements().toList()) {
            if (!holder.is(BiomeTags.IS_OVERWORLD)) {
                continue; // El Nether y el End no tienen clima.
            }
            Biome bioma = holder.value();
            Biome.ClimateSettings original = bioma.climateSettings;
            if (original.hasPrecipitation() && original.temperature() < 0.15F) {
                continue; // Ya es un bioma nevado: se deja como está.
            }
            ORIGINALES.put(bioma, original);
            bioma.climateSettings = new Biome.ClimateSettings(
                    true,
                    TEMPERATURA_INVERNAL,
                    Biome.TemperatureModifier.NONE,
                    original.downfall()
            );
            reiniciarCacheTemperatura(bioma);
            modificados++;
        }
        PastaLandEventos.LOGGER.info("Clima invernal aplicado a {} biomas del Overworld", modificados);
    }

    public static synchronized void restaurar() {
        if (ORIGINALES.isEmpty()) {
            return;
        }
        int restaurados = ORIGINALES.size();
        ORIGINALES.forEach((bioma, original) -> {
            bioma.climateSettings = original;
            reiniciarCacheTemperatura(bioma);
        });
        ORIGINALES.clear();
        PastaLandEventos.LOGGER.info("Clima original restaurado en {} biomas", restaurados);
    }

    public static boolean aplicado() {
        return !ORIGINALES.isEmpty();
    }

    /** ¿Es un bioma que normalmente es cálido y que el evento ha enfriado? */
    public static boolean esBiomaEnfriado(Biome bioma) {
        return ORIGINALES.containsKey(bioma);
    }

    /**
     * Vanilla guarda la temperatura de cada posición en una caché por hilo. Se sustituye por una nueva
     * para que ningún hilo (servidor, generación de chunks…) siga usando temperaturas antiguas.
     */
    private static void reiniciarCacheTemperatura(Biome bioma) {
        bioma.temperatureCache = ThreadLocal.withInitial(() -> {
            Long2FloatLinkedOpenHashMap mapa = new Long2FloatLinkedOpenHashMap(1024, 0.25F) {
                @Override
                protected void rehash(int i) {
                }
            };
            mapa.defaultReturnValue(Float.NaN);
            return mapa;
        });
    }
}

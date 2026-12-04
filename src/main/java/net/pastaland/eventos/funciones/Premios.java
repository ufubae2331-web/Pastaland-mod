package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.EitherHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.pastaland.eventos.PastaLandEventos;

import java.util.ArrayList;
import java.util.List;

/** Premios del evento: contenido de los regalos, discos de villancicos y objetos especiales. */
public final class Premios {

    /** Villancicos (todos de dominio público), en el orden en que aparecen en el calendario. */
    public static final String[][] VILLANCICOS = {
            {"jingle_bells", "Jingle Bells"},
            {"we_wish_you", "We Wish You a Merry Christmas"},
            {"deck_the_halls", "Deck the Halls"},
            {"noche_de_paz", "Noche de Paz"},
    };

    private record Opcion(Item item, int min, int max, int peso) {
    }

    private static final List<Opcion> REGALO = List.of(
            new Opcion(Items.COOKIE, 6, 12, 30),
            new Opcion(Items.FIREWORK_ROCKET, 3, 6, 18),
            new Opcion(Items.SNOWBALL, 8, 16, 10),
            new Opcion(Items.EMERALD, 2, 5, 12),
            new Opcion(Items.PUMPKIN_PIE, 2, 4, 10),
            new Opcion(Items.GOLDEN_CARROT, 3, 6, 8),
            new Opcion(Items.CAKE, 1, 1, 5),
            new Opcion(Items.NAME_TAG, 1, 1, 3),
            new Opcion(Items.GOLDEN_APPLE, 1, 1, 3),
            new Opcion(Items.DIAMOND, 1, 1, 2)
    );

    private Premios() {
    }

    /** Contenido aleatorio de un regalo (1 o 2 cosas; a veces un villancico). */
    public static List<ItemStack> contenidoRegalo(RandomSource random) {
        List<ItemStack> lista = new ArrayList<>();
        int cosas = random.nextInt(4) == 0 ? 2 : 1;
        for (int i = 0; i < cosas; i++) lista.add(sortear(random));
        if (PastaLandEventos.config().villancicos && random.nextInt(25) == 0) {
            lista.add(disco(random.nextInt(VILLANCICOS.length)));
        }
        return lista;
    }

    private static ItemStack sortear(RandomSource random) {
        int total = REGALO.stream().mapToInt(Opcion::peso).sum();
        int r = random.nextInt(total);
        for (Opcion o : REGALO) {
            r -= o.peso();
            if (r < 0) {
                int n = o.min() + random.nextInt(o.max() - o.min() + 1);
                return o.item() == Items.COOKIE ? galletas(n) : new ItemStack(o.item(), n);
            }
        }
        return galletas(8);
    }

    private static final net.minecraft.world.item.component.CustomData MARCA_GALLETA;
    static {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putBoolean("pastaland_galleta", true);
        MARCA_GALLETA = net.minecraft.world.item.component.CustomData.of(t);
    }

    /**
     * Galletas de Papá Noel: la moneda del mercadillo. Llevan una marca, así que las de la mesa de crafteo
     * (2 de trigo + 1 de cacao = 8) no valen: si no, se podían fabricar sacos con diamantes a base de trigo.
     */
    public static ItemStack galletas(int n) {
        ItemStack s = new ItemStack(Items.COOKIE, n);
        s.set(DataComponents.CUSTOM_DATA, MARCA_GALLETA);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Galleta de Papá Noel").withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
        s.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                Component.literal("Se canjea en el mercadillo y con Papá Noel").withStyle(ChatFormatting.GRAY))));
        return s;
    }

    public static boolean esGalleta(ItemStack s) {
        return s.is(Items.COOKIE) && MARCA_GALLETA.equals(s.get(DataComponents.CUSTOM_DATA));
    }

    /** Lo que pide un trato que se paga con galletas de Papá Noel. */
    public static net.minecraft.world.item.trading.ItemCost costeGalletas(int n) {
        return new net.minecraft.world.item.trading.ItemCost(Items.COOKIE.builtInRegistryHolder(), n,
                net.minecraft.core.component.DataComponentExactPredicate.expect(DataComponents.CUSTOM_DATA, MARCA_GALLETA));
    }

    /** Un saco de regalo (un "bundle" ya lleno) con el nombre dado. */
    public static ItemStack saco(String nombre, List<ItemStack> contenido) {
        ItemStack saco = new ItemStack(Items.RED_BUNDLE);
        saco.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(contenido));
        saco.set(DataComponents.CUSTOM_NAME, Component.literal(nombre).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.RED)));
        return saco;
    }

    public static ItemStack disco(int indice) {
        String[] v = VILLANCICOS[Math.floorMod(indice, VILLANCICOS.length)];
        ItemStack disco = new ItemStack(Items.MUSIC_DISC_CAT);
        ResourceKey<JukeboxSong> cancion = ResourceKey.create(Registries.JUKEBOX_SONG,
                Identifier.fromNamespaceAndPath("pastaland", v[0]));
        disco.set(DataComponents.JUKEBOX_PLAYABLE, new JukeboxPlayable(new EitherHolder<>(cancion)));
        disco.set(DataComponents.CUSTOM_NAME, Component.literal("Villancico: " + v[1])
                .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GREEN)));
        disco.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("PastaLand · Navidad").withStyle(ChatFormatting.GOLD),
                Component.literal("Ponlo en un tocadiscos").withStyle(ChatFormatting.GRAY))));
        return disco;
    }

    /** Gorro de edición limitada: premio del día 24 del calendario. */
    public static ItemStack gorroEdicion(int ano) {
        ItemStack gorro = new ItemStack(Items.LEATHER_HELMET);
        gorro.set(DataComponents.DYED_COLOR, new DyedItemColor(0xC8202A));
        gorro.set(DataComponents.CUSTOM_NAME, Component.literal("Gorro de Navidad · Edición PastaLand " + ano)
                .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true)));
        gorro.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Calendario de Adviento " + ano).withStyle(ChatFormatting.RED),
                Component.literal("Solo para quien abrió el día 24").withStyle(ChatFormatting.GRAY))));
        gorro.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        gorro.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        return gorro;
    }

    /** Sonido que solo oye ese jugador. */
    public static void sonar(ServerPlayer jugador, net.minecraft.sounds.SoundEvent sonido, float volumen, float tono) {
        jugador.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sonido),
                net.minecraft.sounds.SoundSource.PLAYERS, jugador.getX(), jugador.getY(), jugador.getZ(),
                volumen, tono, jugador.getRandom().nextLong()));
    }

    /** Da un objeto al jugador; si no le cabe, lo suelta a sus pies. */
    public static void dar(ServerPlayer jugador, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack copia = stack.copy();
        if (!jugador.getInventory().add(copia) && !copia.isEmpty()) {
            jugador.drop(copia, false);
        }
    }
}

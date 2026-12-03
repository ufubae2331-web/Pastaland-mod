package net.pastaland.mate;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.RemoveStatusEffectsConsumeEffect;

import java.util.ArrayList;
import java.util.List;

/**
 * Los objetos del mate. Son objetos vanilla (una patata venenosa sin comida, que no se usa en ninguna
 * receta) con su propio modelo del paquete de recursos y su estado guardado en {@code custom_data}.
 * <p>
 * IMPORTANTE: las formas "recién fabricadas" (yerba, mate vacío, termo vacío) tienen que ser idénticas a
 * las de las recetas de {@code data/pastaland_mate/recipe}, para que se apilen y se reconozcan igual.
 */
public final class Objetos {

    public static final String CLAVE = "pastaland_mate";
    /** Cebadas que da una carga de yerba antes de lavarse. */
    public static final int CEBADAS_POR_YERBA = 10;
    /** Cebadas que da un termo lleno. */
    public static final int CARGAS_TERMO = 12;

    public enum Tipo { YERBA, MATE, TERMO, YUYO }

    /** Yuyos que se le pueden poner al mate: id, nombre y qué hacen. */
    public enum Yuyo {
        CEDRON("cedron", "cedrón", "Regenera un poco de vida"),
        MENTA("menta", "menta", "Refresca: visión nocturna"),
        BURRITO("burrito", "burrito", "Asienta el estómago: quita náuseas, hambre y veneno");

        public final String id;
        public final String nombre;
        public final String efecto;

        Yuyo(String id, String nombre, String efecto) {
            this.id = id;
            this.nombre = nombre;
            this.efecto = efecto;
        }

        public static Yuyo de(String id) {
            for (Yuyo y : values()) if (y.id.equals(id)) return y;
            return null;
        }
    }

    /** Estado de la yerba dentro del mate. */
    public enum Yerba { SIN, CON, LAVADA }

    /** Estado del agua del termo. */
    public enum Agua { VACIO, FRIA, CALIENTE, HERVIDA }

    private Objetos() {
    }

    // ---- Lectura ---------------------------------------------------------------------------

    private static CompoundTag datos(ItemStack s) {
        if (s.isEmpty() || !s.is(Items.POISONOUS_POTATO)) return null;
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        if (d == null) return null;
        CompoundTag t = d.copyTag();
        return t.contains(CLAVE) ? t : null;
    }

    public static Tipo tipo(ItemStack s) {
        CompoundTag t = datos(s);
        if (t == null) return null;
        return switch (t.getStringOr(CLAVE, "")) {
            case "yerba" -> Tipo.YERBA;
            case "mate" -> Tipo.MATE;
            case "termo" -> Tipo.TERMO;
            case "yuyo" -> Tipo.YUYO;
            default -> null;
        };
    }

    public static boolean es(ItemStack s, Tipo tipo) {
        return tipo(s) == tipo;
    }

    public static Yerba yerba(ItemStack mate) {
        CompoundTag t = datos(mate);
        return t == null ? Yerba.SIN : switch (t.getStringOr("yerba", "sin")) {
            case "con" -> Yerba.CON;
            case "lavada" -> Yerba.LAVADA;
            default -> Yerba.SIN;
        };
    }

    public static int cebadas(ItemStack mate) {
        CompoundTag t = datos(mate);
        return t == null ? 0 : t.getIntOr("cebadas", 0);
    }

    public static boolean cebado(ItemStack mate) {
        CompoundTag t = datos(mate);
        return t != null && t.getBooleanOr("cebado", false);
    }

    public static boolean quemado(ItemStack mate) {
        CompoundTag t = datos(mate);
        return t != null && t.getBooleanOr("quemado", false);
    }

    /** Yuyo del mate o del objeto yuyo (null si no tiene). */
    public static Yuyo yuyo(ItemStack s) {
        CompoundTag t = datos(s);
        return t == null ? null : Yuyo.de(t.getStringOr("yuyo", ""));
    }

    /** ¿Se le echó azúcar a esta yerba? */
    public static boolean dulce(ItemStack mate) {
        CompoundTag t = datos(mate);
        return t != null && t.getBooleanOr("dulce", false);
    }

    public static Agua agua(ItemStack termo) {
        CompoundTag t = datos(termo);
        return t == null ? Agua.VACIO : switch (t.getStringOr("agua", "vacio")) {
            case "fria" -> Agua.FRIA;
            case "caliente" -> Agua.CALIENTE;
            case "hervida" -> Agua.HERVIDA;
            default -> Agua.VACIO;
        };
    }

    public static int cargas(ItemStack termo) {
        CompoundTag t = datos(termo);
        return t == null ? 0 : t.getIntOr("cargas", 0);
    }

    // ---- Creación -------------------------------------------------------------------------

    private static Component gris(String texto) {
        return Component.literal(texto).withStyle(st -> st.withColor(ChatFormatting.GRAY).withItalic(false));
    }

    private static Component color(String texto, ChatFormatting c) {
        return Component.literal(texto).withStyle(st -> st.withColor(c).withItalic(false));
    }

    private static ItemStack base(CompoundTag datos, String modelo, String nombre, List<Component> lore, int maxStack) {
        ItemStack s = new ItemStack(Items.POISONOUS_POTATO);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(datos));
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("pastaland_mate", modelo));
        s.set(DataComponents.ITEM_NAME, Component.literal(nombre));
        s.set(DataComponents.LORE, new ItemLore(lore));
        if (maxStack != 64) s.set(DataComponents.MAX_STACK_SIZE, maxStack);
        s.remove(DataComponents.FOOD);
        s.remove(DataComponents.CONSUMABLE);
        return s;
    }

    private static CompoundTag tipo(String tipo) {
        CompoundTag t = new CompoundTag();
        t.putString(CLAVE, tipo);
        return t;
    }

    /** Yerba mate (igual que la de las recetas de secado). */
    public static ItemStack yerba() {
        return base(tipo("yerba"), "yerba", "Yerba mate",
                List.of(gris("Mate en una mano y yerba en la otra: clic derecho")), 64);
    }

    /** Mate recién fabricado, sin yerba (igual que el de la receta). */
    public static ItemStack mateVacio() {
        return base(tipo("mate"), "mate_vacio", "Mate",
                List.of(gris("Sin yerba"), gris("Cárgalo: mate en una mano y yerba en la otra")), 1);
    }

    /** Termo recién fabricado, vacío (igual que el de la receta). */
    public static ItemStack termoVacio() {
        return base(tipo("termo"), "termo", "Termo",
                List.of(gris("Vacío"), gris("Llénalo con clic derecho en el agua")), 1);
    }

    /** Mate con yerba (sin cebar o ya tomado). {@code cebadas} = las que le quedan a la yerba. */
    public static ItemStack mateConYerba(int cebadas) {
        return mateConYerba(cebadas, null, false);
    }

    public static ItemStack mateConYerba(int cebadas, Yuyo yuyo, boolean dulce) {
        if (cebadas <= 0) return mateLavado();
        CompoundTag t = tipo("mate");
        t.putString("yerba", "con");
        t.putInt("cebadas", cebadas);
        sabor(t, yuyo, dulce);
        List<Component> lore = new ArrayList<>();
        lore.add(color("Con yerba · le quedan " + cebadas + " cebadas", ChatFormatting.GREEN));
        if (yuyo != null || dulce) lore.add(color(descripcion(yuyo, dulce), ChatFormatting.AQUA));
        lore.add(gris("Cébalo: mate en una mano y termo caliente en la otra"));
        if (yuyo == null) lore.add(gris("Con un yuyo o azúcar en la otra mano, se lo agregas"));
        return base(t, "mate_yerba", nombre(yuyo, dulce), lore, 1);
    }

    private static void sabor(CompoundTag t, Yuyo yuyo, boolean dulce) {
        if (yuyo != null) t.putString("yuyo", yuyo.id);
        if (dulce) t.putBoolean("dulce", true);
    }

    private static String nombre(Yuyo yuyo, boolean dulce) {
        return "Mate" + (dulce ? " dulce" : "") + (yuyo != null ? " con " + yuyo.nombre : "");
    }

    private static String descripcion(Yuyo yuyo, boolean dulce) {
        String t = dulce ? "Dulce" : "Amargo";
        return yuyo != null ? t + " · con " + yuyo.nombre : t;
    }

    /** Un yuyo para el mate (sale al cortar pasto y lo vende el matero). */
    public static ItemStack yuyo(Yuyo y) {
        CompoundTag t = tipo("yuyo");
        t.putString("yuyo", y.id);
        return base(t, "yuyo_" + y.id, "Yuyo: " + y.nombre, List.of(
                color(y.efecto, ChatFormatting.AQUA),
                gris("Mate con yerba en una mano y el yuyo en la otra: clic derecho")), 64);
    }

    public static ItemStack mateLavado() {
        CompoundTag t = tipo("mate");
        t.putString("yerba", "lavada");
        return base(t, "mate_lavado", "Mate", List.of(
                color("Yerba lavada", ChatFormatting.YELLOW),
                gris("Cámbiala: mate en una mano y yerba en la otra")), 1);
    }

    /**
     * Mate cebado, listo para tomar. Al tomarlo se queda en la mano el mate con la yerba que le quede.
     * Si se cebó con agua hervida, el mate está quemado: amargo y sin tanta energía.
     */
    public static ItemStack mateCebado(int cebadasRestantes, boolean quemado) {
        return mateCebado(cebadasRestantes, quemado, null, false);
    }

    public static ItemStack mateCebado(int cebadasRestantes, boolean quemado, Yuyo yuyo, boolean dulce) {
        CompoundTag t = tipo("mate");
        t.putString("yerba", "con");
        t.putInt("cebadas", cebadasRestantes);
        t.putBoolean("cebado", true);
        if (quemado) t.putBoolean("quemado", true);
        sabor(t, yuyo, dulce);
        List<Component> lore = new ArrayList<>();
        lore.add(color(quemado ? "Cebado con agua hervida… está quemado" : "Cebado y listo para tomar",
                quemado ? ChatFormatting.RED : ChatFormatting.GOLD));
        lore.add(color(descripcion(yuyo, dulce), ChatFormatting.AQUA));
        lore.add(gris("Mantén clic derecho para tomar"));
        lore.add(gris("Clic derecho a un jugador (o a un aldeano) para pasárselo"));
        ItemStack s = base(t, quemado ? "mate_quemado" : "mate_cebado", nombre(yuyo, dulce), lore, 1);

        List<MobEffectInstance> efectos = new ArrayList<>(quemado
                ? List.of(new MobEffectInstance(MobEffects.NAUSEA, 20 * 6, 0), new MobEffectInstance(MobEffects.SPEED, 20 * 20, 0))
                : List.of(new MobEffectInstance(MobEffects.SPEED, 20 * 60, 0), new MobEffectInstance(MobEffects.HASTE, 20 * 60, 0)));
        if (yuyo == Yuyo.CEDRON) efectos.add(new MobEffectInstance(MobEffects.REGENERATION, 20 * 8, 0));
        if (yuyo == Yuyo.MENTA) efectos.add(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 90, 0));
        if (dulce) efectos.add(new MobEffectInstance(MobEffects.SATURATION, 2, 0));
        Consumable.Builder consumo = Consumable.builder()
                .consumeSeconds(1.4F)
                .animation(ItemUseAnimation.DRINK)
                .sound(SoundEvents.GENERIC_DRINK)
                .hasConsumeParticles(false)
                .onConsume(new ApplyStatusEffectsConsumeEffect(efectos));
        if (yuyo == Yuyo.BURRITO) {
            consumo.onConsume(new RemoveStatusEffectsConsumeEffect(MobEffects.NAUSEA))
                    .onConsume(new RemoveStatusEffectsConsumeEffect(MobEffects.HUNGER))
                    .onConsume(new RemoveStatusEffectsConsumeEffect(MobEffects.POISON));
        }
        s.set(DataComponents.CONSUMABLE, consumo.build());
        s.set(DataComponents.USE_REMAINDER, new UseRemainder(mateConYerba(cebadasRestantes, yuyo, dulce)));
        return s;
    }

    public static ItemStack termo(Agua agua, int cargas) {
        if (agua == Agua.VACIO || cargas <= 0) return termoVacio();
        CompoundTag t = tipo("termo");
        t.putString("agua", switch (agua) {
            case FRIA -> "fria";
            case CALIENTE -> "caliente";
            case HERVIDA -> "hervida";
            default -> "vacio";
        });
        t.putInt("cargas", cargas);
        List<Component> lore = new ArrayList<>();
        switch (agua) {
            case FRIA -> {
                lore.add(color("Agua fría · " + cargas + " cebadas", ChatFormatting.AQUA));
                lore.add(gris("Caliéntala: clic derecho en una fogata, fuego u horno encendido"));
            }
            case CALIENTE -> {
                lore.add(color("Agua caliente · " + cargas + " cebadas", ChatFormatting.GOLD));
                lore.add(gris("Ceba: termo en una mano y mate con yerba en la otra"));
            }
            case HERVIDA -> {
                lore.add(color("Agua hervida · " + cargas + " cebadas", ChatFormatting.RED));
                lore.add(gris("¡El agua para el mate no se hierve! Va a quemar la yerba"));
            }
            default -> {
            }
        }
        return base(t, agua == Agua.FRIA ? "termo" : "termo_caliente", "Termo", lore, 1);
    }
}

package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.datos.DatosEvento.Entrada;
import net.pastaland.eventos.datos.DatosEvento.Posicion;
import net.pastaland.eventos.datos.DatosEvento.Respaldo;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Duelo de construcción contrarreloj.
 * <ol>
 *   <li>OP: {@code /pastaland duelo arena} en un sitio llano y despejado (las parcelas van en fila hacia el este).</li>
 *   <li>OP: {@code /pastaland duelo empezar [minutos]} → 30 s para apuntarse con {@code /navidad duelo unirme}.</li>
 *   <li>Cada uno recibe una parcela de 11×11, modo creativo y un tema sorpresa. Su inventario se guarda y se le
 *       devuelve intacto al terminar (también si se desconecta o se apaga el servidor).</li>
 *   <li>Al acabar el tiempo se abre la votación (igual que en el concurso).</li>
 * </ol>
 */
public final class Duelo {

    private enum Fase { NADA, LLAMADA, CONSTRUCCION }

    private static final int TAM = 11;
    private static final int HUECO = 4;
    private static final int ALTURA_MAX = 24;
    private static final String[] TEMAS = {"Un trineo", "Una casita de jengibre", "Un muñeco de nieve gigante", "Una chimenea con medias",
            "Un reno", "El taller de Papá Noel", "Un árbol de Navidad", "Un regalo enorme", "Una estrella fugaz", "El Krampus",
            "Un pesebre", "Una bola de nieve con algo dentro", "Un faro de invierno", "Fuegos artificiales de Año Nuevo"};

    private static Fase fase = Fase.NADA;
    private static int ticks = 0;
    private static int minutos = 10;
    private static String tema = "";
    /** Participantes y el número de su parcela, en orden de inscripción. */
    private static final Map<UUID, Integer> PARCELAS = new LinkedHashMap<>();

    private Duelo() {
    }

    public static boolean enCurso() {
        return fase != Fase.NADA;
    }

    private static void anunciar(MinecraftServer server, Component c) {
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(c), false);
    }

    public static String marcarArena(ServerPlayer op) {
        BlockPos p = op.blockPosition();
        DatosEvento.get().duelArena = new Posicion(op.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ());
        DatosEvento.marcar();
        return null;
    }

    private static ServerLevel nivelArena(MinecraftServer server) {
        Posicion a = DatosEvento.get().duelArena;
        if (a == null) return null;
        for (ServerLevel l : server.getAllLevels()) if (l.dimension().identifier().toString().equals(a.dimension())) return l;
        return null;
    }

    /** Centro de la parcela n (en fila hacia el este desde la arena). */
    private static BlockPos centro(int n) {
        Posicion a = DatosEvento.get().duelArena;
        return new BlockPos(a.x() + n * (TAM + HUECO), a.y(), a.z());
    }

    public static String empezar(MinecraftServer server, int mins) {
        if (fase != Fase.NADA) return "Ya hay un duelo en marcha.";
        if (DatosEvento.get().duelArena == null || nivelArena(server) == null) return "Primero marca la arena con /pastaland duelo arena.";
        if (!DatosEvento.get().concursoFase.equals("NADA")) return "Termina antes el concurso que está en marcha (el duelo usa su votación).";
        fase = Fase.LLAMADA;
        ticks = 20 * 30;
        minutos = Math.clamp(mins, 2, 60);
        PARCELAS.clear();
        anunciar(server, Component.literal("🔨 ¡Duelo de construcción contrarreloj! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal(minutos + " minutos, tema sorpresa, todo en creativo. Tienes 30 segundos para ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal("[apuntarte]").withStyle(s -> s.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent.RunCommand("/navidad duelo unirme")))));
        return null;
    }

    public static Component unirme(ServerPlayer j) {
        if (fase != Fase.LLAMADA) {
            return GestorEvento.prefijo().append(Component.literal(fase == Fase.CONSTRUCCION
                    ? "El duelo ya empezó. ¡Al próximo!" : "Ahora no hay ningún duelo abierto.").withStyle(ChatFormatting.YELLOW));
        }
        if (PARCELAS.containsKey(j.getUUID())) {
            return GestorEvento.prefijo().append(Component.literal("Ya estás apuntado.").withStyle(ChatFormatting.GRAY));
        }
        PARCELAS.put(j.getUUID(), PARCELAS.size());
        anunciar(j.level().getServer(), Component.literal("🔨 " + j.getGameProfile().name() + " se apunta al duelo (" + PARCELAS.size() + ")")
                .withStyle(ChatFormatting.YELLOW));
        return Component.empty();
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (fase == Fase.NADA) return;
        ticks--;
        if (fase == Fase.LLAMADA) {
            if (ticks % 200 == 0 && ticks > 0) {
                anunciar(server, Component.literal("🔨 El duelo empieza en " + ticks / 20 + " segundos (" + PARCELAS.size() + " apuntados)")
                        .withStyle(ChatFormatting.YELLOW));
            }
            if (ticks <= 0) arrancar(server);
            return;
        }
        ServerLevel level = nivelArena(server);
        if (level == null) {
            terminarConstruccion(server, false);
            return;
        }
        for (Map.Entry<UUID, Integer> e : PARCELAS.entrySet()) {
            ServerPlayer j = server.getPlayerList().getPlayer(e.getKey());
            if (j == null) continue;
            BlockPos c = centro(e.getValue());
            int medio = TAM / 2;
            boolean fuera = j.level() != level || Math.abs(j.getX() - (c.getX() + 0.5)) > medio + 1.5
                    || Math.abs(j.getZ() - (c.getZ() + 0.5)) > medio + 1.5 || j.getY() > c.getY() + ALTURA_MAX || j.getY() < c.getY() - 4;
            if (fuera) {
                j.teleportTo(level, c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, Set.of(), j.getYRot(), j.getXRot(), false);
                j.connection.send(new ClientboundSetActionBarTextPacket(Component.literal("Quédate en tu parcela").withStyle(ChatFormatting.RED)));
            } else if (tick % 20 == 0) {
                int s = ticks / 20;
                j.connection.send(new ClientboundSetActionBarTextPacket(Component.literal("🔨 " + tema + " · " + s / 60 + ":"
                        + String.format("%02d", s % 60)).withStyle(s <= 30 ? ChatFormatting.RED : ChatFormatting.GOLD)));
            }
            if (tick % 10 == 0) bordes(level, c);
        }
        if (ticks == 20 * 60) anunciar(server, Component.literal("🔨 ¡Queda 1 minuto!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        if (ticks > 0 && ticks <= 100 && ticks % 20 == 0) {
            for (UUID id : PARCELAS.keySet()) {
                ServerPlayer j = server.getPlayerList().getPlayer(id);
                if (j != null) GestorEvento.titulo(j, Component.literal(String.valueOf(ticks / 20)).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), Component.empty());
            }
        }
        if (ticks <= 0) terminarConstruccion(server, true);
    }

    private static void bordes(ServerLevel level, BlockPos c) {
        int m = TAM / 2;
        for (int i = -m; i <= m + 1; i += 2) {
            level.sendParticles(ParticleTypes.END_ROD, c.getX() - m + i, c.getY() + 1.1, c.getZ() - m, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.END_ROD, c.getX() - m + i, c.getY() + 1.1, c.getZ() + m + 1, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.END_ROD, c.getX() - m, c.getY() + 1.1, c.getZ() - m + i, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.END_ROD, c.getX() + m + 1, c.getY() + 1.1, c.getZ() - m + i, 1, 0, 0, 0, 0);
        }
    }

    private static void arrancar(MinecraftServer server) {
        ServerLevel level = nivelArena(server);
        PARCELAS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        if (PARCELAS.size() < 2 || level == null) {
            anunciar(server, Component.literal("🔨 Hacen falta al menos 2 jugadores. Duelo cancelado.").withStyle(ChatFormatting.GRAY));
            fase = Fase.NADA;
            PARCELAS.clear();
            return;
        }
        tema = TEMAS[level.getRandom().nextInt(TEMAS.length)];
        int n = 0;
        for (UUID id : PARCELAS.keySet()) {
            PARCELAS.put(id, n++);
            ServerPlayer j = server.getPlayerList().getPlayer(id);
            guardar(j);
            j.getInventory().clearContent();
            j.setGameMode(GameType.CREATIVE);
            BlockPos c = centro(PARCELAS.get(id));
            j.teleportTo(level, c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, Set.of(), 0F, 20F, false);
            GestorEvento.titulo(j, Component.literal("🔨 " + tema).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal(minutos + " minutos · ¡a construir!").withStyle(ChatFormatting.WHITE));
            Premios.sonar(j, SoundEvents.NOTE_BLOCK_PLING.value(), 1F, 2F);
        }
        fase = Fase.CONSTRUCCION;
        ticks = minutos * 1200;
        anunciar(server, Component.literal("🔨 ¡Empieza el duelo! Tema: " + tema + ". Tu inventario está a salvo: se te devuelve al terminar.")
                .withStyle(ChatFormatting.GOLD));
    }

    /** Termina la fase de construcción: devuelve todo y abre la votación (o cancela si {@code votar} es false). */
    public static void terminarConstruccion(MinecraftServer server, boolean votar) {
        if (fase == Fase.NADA) return;
        ServerLevel level = nivelArena(server);
        List<Entrada> entradas = new ArrayList<>();
        for (Map.Entry<UUID, Integer> e : PARCELAS.entrySet()) {
            ServerPlayer j = server.getPlayerList().getPlayer(e.getKey());
            BlockPos c = centro(e.getValue());
            String nombre = DatosEvento.get().nombres.getOrDefault(e.getKey().toString(), j != null ? j.getGameProfile().name() : "?");
            if (j != null) {
                nombre = j.getGameProfile().name();
                restaurar(j);
            }
            // Los visitantes aparecen delante de la parcela, mirándola.
            entradas.add(new Entrada(e.getKey().toString(), nombre,
                    new Posicion(DatosEvento.get().duelArena.dimension(), c.getX(), c.getY() + 1, c.getZ() + TAM / 2 + 3)));
        }
        if (level != null) {
            // Objetos que se tiraron en creativo dentro de la arena: fuera.
            BlockPos a = centro(0);
            AABB zona = new AABB(a.getX() - TAM, a.getY() - 8, a.getZ() - TAM, a.getX() + PARCELAS.size() * (TAM + HUECO) + TAM,
                    a.getY() + ALTURA_MAX + 8, a.getZ() + TAM);
            level.getEntitiesOfClass(ItemEntity.class, zona).forEach(net.minecraft.world.entity.Entity::discard);
            // Cofres, barriles, shulkers, tolvas... que se llenaron en creativo: se vacían (si no, se romperían en survival).
            for (int cx = ((int) zona.minX) >> 4; cx <= ((int) zona.maxX) >> 4; cx++) {
                for (int cz = ((int) zona.minZ) >> 4; cz <= ((int) zona.maxZ) >> 4; cz++) {
                    for (var be : level.getChunk(cx, cz).getBlockEntities().values()) {
                        if (be instanceof net.minecraft.world.Container c && zona.contains(net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos()))) c.clearContent();
                    }
                }
            }
            for (var e : level.getEntities((net.minecraft.world.entity.Entity) null, zona, x -> x instanceof net.minecraft.world.entity.decoration.ItemFrame
                    || x instanceof net.minecraft.world.entity.decoration.ArmorStand || x instanceof net.minecraft.world.entity.vehicle.ContainerEntity)) {
                if (e instanceof net.minecraft.world.entity.decoration.ItemFrame f) f.setItem(ItemStack.EMPTY);
                else e.discard();
            }
        }
        fase = Fase.NADA;
        PARCELAS.clear();
        if (votar && entradas.size() >= 2) {
            anunciar(server, Component.literal("🔨 ¡Tiempo! Todos recuperan su inventario. Ahora, a votar la mejor obra.")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            Concurso.abrirConEntradas(server, "Duelo: " + tema, entradas);
        } else {
            anunciar(server, Component.literal("🔨 Duelo terminado. Todos recuperan su inventario.").withStyle(ChatFormatting.GRAY));
        }
    }

    // ---- Copia de seguridad del inventario -------------------------------------------------

    private static void guardar(ServerPlayer j) {
        Inventory inv = j.getInventory();
        List<String> items = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            items.add(s.isEmpty() ? "" : Estadisticas.aJson(j.level().getServer(), s));
        }
        // También el cofre de ender y la experiencia: en creativo se podrían llenar o subir gratis.
        List<String> ender = new ArrayList<>();
        var ec = j.getEnderChestInventory();
        for (int i = 0; i < ec.getContainerSize(); i++) {
            ItemStack s = ec.getItem(i);
            ender.add(s.isEmpty() ? "" : Estadisticas.aJson(j.level().getServer(), s));
        }
        BlockPos p = j.blockPosition();
        DatosEvento.get().respaldos.put(j.getUUID().toString(), new Respaldo(items, j.gameMode().getName(),
                new Posicion(j.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ()), j.getYRot(),
                ender, j.experienceLevel, j.experienceProgress));
        DatosEvento.guardar(); // Inmediato: si el servidor se cae, el inventario no se pierde.
    }

    /** Devuelve inventario, modo de juego y posición guardados (si los hay). */
    public static void restaurar(ServerPlayer j) {
        Respaldo r = DatosEvento.get().respaldos.remove(j.getUUID().toString());
        if (r == null) return;
        MinecraftServer server = j.level().getServer();
        Inventory inv = j.getInventory();
        inv.clearContent();
        for (int i = 0; i < Math.min(r.inventario().size(), inv.getContainerSize()); i++) {
            String json = r.inventario().get(i);
            if (!json.isEmpty()) {
                int slot = i;
                Estadisticas.deJson(server, json).ifPresent(s -> inv.setItem(slot, s));
            }
        }
        if (r.ender() != null) {
            var ec = j.getEnderChestInventory();
            ec.clearContent();
            for (int i = 0; i < Math.min(r.ender().size(), ec.getContainerSize()); i++) {
                String json = r.ender().get(i);
                if (!json.isEmpty()) {
                    int slot = i;
                    Estadisticas.deJson(server, json).ifPresent(s -> ec.setItem(slot, s));
                }
            }
            j.setExperienceLevels(r.nivel());
            j.experienceProgress = r.progreso();
            j.connection.send(new net.minecraft.network.protocol.game.ClientboundSetExperiencePacket(j.experienceProgress, j.totalExperience, j.experienceLevel));
        }
        j.setGameMode(GameType.byName(r.modo(), GameType.SURVIVAL));
        for (ServerLevel l : server.getAllLevels()) {
            if (l.dimension().identifier().toString().equals(r.pos().dimension())) {
                j.teleportTo(l, r.pos().x() + 0.5, r.pos().y(), r.pos().z() + 0.5, Set.of(), r.yaw(), 0F, false);
            }
        }
        DatosEvento.guardar();
        PastaLandEventos.LOGGER.info("Inventario de {} restaurado tras el duelo", j.getGameProfile().name());
    }

    /** Si alguien se va en mitad del duelo, se le devuelve todo antes de que se guarde su partida. */
    public static void alDesconectar(ServerPlayer j) {
        if (PARCELAS.containsKey(j.getUUID())) {
            PARCELAS.remove(j.getUUID());
            restaurar(j);
        }
    }

    /** Al entrar: si quedó una copia de un duelo que ya no está en marcha (servidor caído), se devuelve. */
    public static void alConectar(ServerPlayer j) {
        if (!PARCELAS.containsKey(j.getUUID()) && DatosEvento.get().respaldos.containsKey(j.getUUID().toString())) restaurar(j);
    }

    public static void alDetenerServidor(MinecraftServer server) {
        if (fase != Fase.NADA) terminarConstruccion(server, false);
    }
}

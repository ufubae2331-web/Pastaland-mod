package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.datos.DatosEvento.Reno;
import net.pastaland.eventos.evento.GestorEvento;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Papá Noel perdido: un día al azar del evento, a Papá Noel se le escapan sus 4 renos. Hay pistas para cada
 * uno y un tiempo límite; quien encuentra un reno (clic derecho) se lleva un regalo, y si aparecen los cuatro,
 * Papá Noel le hace un regalo a todo el servidor.
 * <p>
 * Los renos son caballos temporales: solo existen mientras hay alguien cerca de su escondite.
 */
public final class RenosPerdidos {

    private static final String[] NOMBRES = {"Brisa", "Copito", "Trueno", "Estrella"};
    /** Hora local (desde la que) se pierden los renos el día elegido. */
    private static final int HORA = 19;

    private static final Map<Integer, Horse> CABALLOS = new HashMap<>();

    private RenosPerdidos() {
    }

    private static boolean activos() {
        return GestorEvento.activo() && PastaLandEventos.config().papaNoelPerdido;
    }

    public static boolean enCurso() {
        return DatosEvento.get().renosEstado.equals("EN_CURSO");
    }

    // ---- Tick ------------------------------------------------------------------------------

    public static void alTick(MinecraftServer server, int tick) {
        if (!activos()) {
            quitarCaballos();
            return;
        }
        if (tick % 20 != 0) return;
        DatosEvento d = DatosEvento.get();
        var ahora = PastaLandEventos.config().ahora();
        if (d.renosDia.isEmpty()) {
            // Día sorpresa: entre pasado mañana y dentro de una semana.
            d.renosDia = ahora.toLocalDate().plusDays(2 + server.overworld().getRandom().nextInt(6)).toString();
            DatosEvento.marcar();
        }
        if (d.renosEstado.equals("NADA") && !server.getPlayerList().getPlayers().isEmpty()) {
            LocalDate dia = LocalDate.parse(d.renosDia);
            if (!ahora.toLocalDate().isBefore(dia) && ahora.getHour() >= HORA) empezar(server);
        }
        if (!enCurso()) return;
        if (System.currentTimeMillis() > d.renosFin) {
            terminar(server, false);
            return;
        }
        ServerLevel level = server.overworld();
        for (int i = 0; i < d.renos.size(); i++) {
            Reno r = d.renos.get(i);
            Horse h = CABALLOS.get(i);
            if (r.encontrado()) {
                if (h != null) Piezas.quitar(CABALLOS.remove(i));
                continue;
            }
            if (h != null && (h.isRemoved() || h.level() != level)) {
                CABALLOS.remove(i);
                h = null;
            }
            if (h == null && Lugares.jugadorCerca(level, r.x(), r.z(), 64) != null) {
                Vec3 suelo = Lugares.suelo(level, r.x(), r.z());
                if (suelo != null) CABALLOS.put(i, crear(level, suelo, r.nombre()));
            } else if (h != null && Lugares.jugadorCerca(level, r.x(), r.z(), 110) == null) {
                Piezas.quitar(CABALLOS.remove(i));
            } else if (h != null) {
                // Que no se aleje de su escondite y que se le oiga el cascabel.
                if (h.distanceToSqr(r.x() + 0.5, h.getY(), r.z() + 0.5) > 14 * 14) {
                    Vec3 suelo = Lugares.suelo(level, r.x(), r.z());
                    if (suelo != null) h.teleportTo(suelo.x, suelo.y, suelo.z);
                }
                if (tick % 100 == 0) {
                    level.playSound(null, h.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1.5F, 1.4F);
                    level.sendParticles(ParticleTypes.NOTE, h.getX(), h.getY() + 2.4, h.getZ(), 2, 0.3, 0.2, 0.3, 1.0);
                }
            }
        }
    }

    // ---- Inicio y final ------------------------------------------------------------------------

    /** Empieza la búsqueda ahora (también la usa el OP). Devuelve un error o null. */
    public static String empezar(MinecraftServer server) {
        if (!GestorEvento.activo()) return "El evento no está activo.";
        if (enCurso()) return "Los renos ya están perdidos: búsqueda en curso.";
        DatosEvento d = DatosEvento.get();
        RandomSource r = server.overworld().getRandom();
        BlockPos spawn = Lugares.spawn(server);
        int max = Math.min(450, PastaLandEventos.config().tesorosRadio);
        d.renos.clear();
        double base = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 4; i++) {
            // Uno en cada cuarto del mapa, para que haya que repartirse.
            double ang = base + i * Math.PI / 2 + (r.nextDouble() - 0.5) * 0.9;
            int dist = 150 + r.nextInt(Math.max(1, max - 150));
            int x = spawn.getX() + (int) Math.round(Math.cos(ang) * dist);
            int z = spawn.getZ() + (int) Math.round(Math.sin(ang) * dist);
            d.renos.add(new Reno(NOMBRES[i], x, z, false, ""));
        }
        d.renosEstado = "EN_CURSO";
        d.renosFin = System.currentTimeMillis() + PastaLandEventos.config().renosMinutos * 60_000L;
        DatosEvento.marcar();
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(j, Component.literal("🎅 ¡Papá Noel perdió sus renos!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal("Encuéntralos antes de " + PastaLandEventos.config().renosMinutos + " minutos").withStyle(ChatFormatting.WHITE));
            j.sendSystemMessage(lista(j));
            Premios.sonar(j, SoundEvents.NOTE_BLOCK_BELL.value(), 1F, 0.8F);
        }
        return null;
    }

    private static void terminar(MinecraftServer server, boolean exito) {
        DatosEvento d = DatosEvento.get();
        d.renosEstado = exito ? "HECHO" : "FALLIDO";
        DatosEvento.marcar();
        quitarCaballos();
        if (exito) {
            for (String id : d.participantes) {
                Lugares.entregar(server, id, Premios.saco("Regalo de Papá Noel agradecido", List.of(
                        new ItemStack(Items.COOKIE, 16), new ItemStack(Items.FIREWORK_ROCKET, 8), new ItemStack(Items.GOLDEN_CARROT, 8),
                        new ItemStack(Items.EMERALD, 4))));
            }
            for (ServerPlayer j : server.getPlayerList().getPlayers()) {
                GestorEvento.titulo(j, Component.literal("🦌 ¡Los cuatro renos volvieron!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.literal("Papá Noel les dejó un regalo a todos").withStyle(ChatFormatting.WHITE));
            }
        } else {
            long hallados = d.renos.stream().filter(Reno::encontrado).count();
            server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(Component.literal(
                    "🎅 Se acabó el tiempo: aparecieron " + hallados + " de 4 renos. Los demás volvieron solos al Polo Norte… "
                            + "¡Papá Noel agradece la ayuda de todos modos!").withStyle(ChatFormatting.WHITE)), false);
        }
    }

    /** Estado de la búsqueda, con las pistas de los renos que faltan. */
    public static Component lista(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        MutableComponent m = GestorEvento.prefijo().append(Component.literal("🦌 Renos perdidos de Papá Noel").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        if (!enCurso()) {
            String texto = switch (d.renosEstado) {
                case "HECHO" -> "¡Los encontraron a todos! Gracias a vosotros Papá Noel pudo repartir.";
                case "FALLIDO" -> "Esta vez no se encontraron todos a tiempo.";
                default -> "De momento Papá Noel los tiene bien atados… ¿por cuánto tiempo?";
            };
            return m.append(Component.literal("\n " + texto).withStyle(ChatFormatting.GRAY));
        }
        ServerLevel level = j.level().getServer().overworld();
        for (Reno r : d.renos) {
            m.append(Component.literal("\n • " + r.nombre() + ": ").withStyle(ChatFormatting.GOLD));
            if (r.encontrado()) m.append(Component.literal("✔ encontrado por " + Lugares.nombre(r.encontradoPor())).withStyle(ChatFormatting.DARK_GREEN));
            else m.append(Lugares.pista(level, r.x(), r.z()));
        }
        long min = Math.max(0, (d.renosFin - System.currentTimeMillis()) / 60_000L);
        return m.append(Component.literal("\n Quedan " + min + " min. Se oye su cascabel de cerca; clic derecho para llevarlo de vuelta.")
                .withStyle(ChatFormatting.GRAY));
    }

    // ---- Encontrar -------------------------------------------------------------------------

    public static boolean esReno(Entity e) {
        return CABALLOS.containsValue(e);
    }

    public static boolean alInteractuar(ServerPlayer j, Entity e) {
        for (Map.Entry<Integer, Horse> en : CABALLOS.entrySet()) {
            if (en.getValue() != e) continue;
            encontrar(j, en.getKey());
            return true;
        }
        return false;
    }

    private static void encontrar(ServerPlayer j, int i) {
        DatosEvento d = DatosEvento.get();
        Reno r = d.renos.get(i);
        if (r.encontrado()) return;
        String id = j.getUUID().toString();
        d.renos.set(i, new Reno(r.nombre(), r.x(), r.z(), true, id));
        d.nombres.put(id, j.getGameProfile().name());
        DatosEvento.marcar();
        Horse h = CABALLOS.remove(i);
        if (h != null) {
            ServerLevel level = (ServerLevel) h.level();
            level.sendParticles(ParticleTypes.CLOUD, h.getX(), h.getY() + 1, h.getZ(), 30, 0.6, 0.8, 0.6, 0.05);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, h.getX(), h.getY() + 1.5, h.getZ(), 30, 0.5, 0.6, 0.5, 0.3);
            level.playSound(null, h.blockPosition(), SoundEvents.HORSE_AMBIENT, SoundSource.NEUTRAL, 1F, 1.3F);
            Piezas.quitar(h);
        }
        Premios.dar(j, Premios.saco("Gracias por encontrar a " + r.nombre(), List.of(
                new ItemStack(Items.EMERALD, 5), new ItemStack(Items.GOLDEN_APPLE, 1), new ItemStack(Items.COOKIE, 12))));
        Estadisticas.sumar(j, Estadisticas.RENOS, 1);
        BuenosMalos.ajustar(j.getUUID(), j.getGameProfile().name(), true, 3);
        long quedan = d.renos.stream().filter(x -> !x.encontrado()).count();
        MinecraftServer server = j.level().getServer();
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🦌 " + j.getGameProfile().name()).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" encontró a " + r.nombre() + ". ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(quedan == 0 ? "" : "Faltan " + quedan + " (/navidad renos).").withStyle(ChatFormatting.GRAY)), false);
        if (quedan == 0) terminar(server, true);
    }

    // ---- Piezas -------------------------------------------------------------------------------

    private static Horse crear(ServerLevel level, Vec3 suelo, String nombre) {
        Horse h = EntityType.HORSE.create(level, EntitySpawnReason.EVENT);
        if (h == null) return null;
        h.snapTo(suelo.x, suelo.y, suelo.z, level.getRandom().nextFloat() * 360F, 0F);
        h.addTag("pastaland_rudolph_revisado"); // Que no se convierta en Rudolph Dorado.
        h.setCustomName(Component.literal("🦌 " + nombre + " (reno perdido)").withStyle(ChatFormatting.GOLD));
        h.setCustomNameVisible(true);
        h.setInvulnerable(true);
        h.setPersistenceRequired();
        Piezas.registrar(h);
        Piezas.anadir(level, h);
        return h;
    }

    private static void quitarCaballos() {
        CABALLOS.values().forEach(Piezas::quitar);
        CABALLOS.clear();
    }

    /** Para el OP: reinicia el estado para poder volver a lanzarla. */
    public static void reiniciar() {
        quitarCaballos();
        DatosEvento d = DatosEvento.get();
        d.renosEstado = "NADA";
        d.renos.clear();
        DatosEvento.marcar();
    }
}

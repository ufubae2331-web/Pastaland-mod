package net.pastaland.eventos.krampus;

import net.minecraft.util.Mth;

/**
 * Poses y animaciones del Krampus. Cada función devuelve la pose para un instante: {@code t} son ticks
 * desde que empezó la animación y {@code p} el progreso (0 a 1) de los movimientos con principio y fin.
 * <p>
 * Convención de giros (grados): x positivo inclina hacia delante (el torso) o lleva hacia atrás un miembro
 * que cuelga; x negativo levanta un brazo hacia delante. z abre los brazos hacia los lados.
 */
public final class Animaciones {

    private Animaciones() {
    }

    private static float s(float v) {
        return Mth.sin(v);
    }

    /** De 0 a 1 suave (para entrar y salir de un movimiento). */
    private static float suave(float p) {
        p = Mth.clamp(p, 0F, 1F);
        return p * p * (3 - 2 * p);
    }

    /** Respira, mueve la lengua y balancea los brazos: está esperando y te mira. */
    public static Modelo.Pose quieto(float t) {
        Modelo.Pose p = new Modelo.Pose();
        float r = s(t * 0.09F);
        p.g("torso", r * 3F, 0, 0).g("cabeza", -r * 2F, s(t * 0.03F) * 10F, 0);
        p.g("brazo_i", r * 4F, 0, 4F + r * 3F).g("brazo_d", r * 4F, 0, -4F - r * 3F);
        p.g("antebrazo_i", -r * 5F, 0, 0).g("antebrazo_d", -r * 5F, 0, 0);
        p.g("mandibula", 4F + s(t * 0.13F) * 4F, 0, 0).g("lengua", s(t * 0.11F) * 12F, 0, s(t * 0.07F) * 14F);
        p.raiz.y = -0.04F + r * 0.04F;
        return p;
    }

    /** Camina encorvado, a zancadas largas. {@code vel}: 1 = andar, 2 = correr. */
    public static Modelo.Pose caminar(float t, float vel) {
        Modelo.Pose p = quieto(t);
        float f = t * (0.22F + 0.14F * (vel - 1));
        float a = 26F + 12F * (vel - 1);
        float sw = s(f);
        p.g("muslo_i", -sw * a, 0, 0).g("muslo_d", sw * a, 0, 0);
        p.g("pierna_i", Math.max(0, sw) * a * 0.9F, 0, 0).g("pierna_d", Math.max(0, -sw) * a * 0.9F, 0, 0);
        p.g("brazo_i", sw * a * 0.6F, 0, 0).g("brazo_d", -sw * a * 0.6F, 0, 0);
        p.g("antebrazo_i", -Math.abs(sw) * 10F, 0, 0).g("antebrazo_d", -Math.abs(sw) * 10F, 0, 0);
        p.g("torso", 6F * (vel - 1) + Math.abs(sw) * 3F, sw * 6F, 0).g("cabeza", -4F * (vel - 1), -sw * 5F, sw * 4F);
        p.raiz.y = -Math.abs(Mth.cos(f)) * 0.18F;
        return p;
    }

    /** Ruge: echa la cabeza atrás, abre las fauces y los brazos. */
    public static Modelo.Pose rugir(float t, float progreso) {
        Modelo.Pose p = quieto(t);
        float k = suave(progreso < 0.2F ? progreso / 0.2F : progreso > 0.85F ? (1 - progreso) / 0.15F : 1F);
        float temblor = s(t * 2.7F) * 3F * k;
        p.g("torso", -16F * k, 0, temblor * 0.5F).g("cabeza", -32F * k, temblor, temblor);
        p.g("mandibula", 48F * k, 0, 0).g("lengua", -30F * k + temblor * 4F, 0, temblor * 6F);
        p.g("brazo_i", -40F * k, 0, 55F * k).g("brazo_d", -40F * k, 0, -55F * k);
        p.g("antebrazo_i", -35F * k, 0, 0).g("antebrazo_d", -35F * k, 0, 0);
        p.g("muslo_i", -6F * k, 0, -8F * k).g("muslo_d", -6F * k, 0, 8F * k);
        return p;
    }

    /** Zarpazo con la mano derecha (la de la vara): la levanta sobre la cabeza y la baja de golpe. */
    public static Modelo.Pose zarpazo(float t, float progreso) {
        Modelo.Pose p = quieto(t);
        float carga = suave(progreso / 0.55F);
        float golpe = suave((progreso - 0.55F) / 0.12F);
        float vuelta = suave((progreso - 0.8F) / 0.2F);
        float brazo = -165F * carga + 185F * golpe;
        brazo *= 1 - vuelta;
        p.g("brazo_d", brazo, 0, -20F * carga * (1 - vuelta)).g("antebrazo_d", -40F * carga * (1 - golpe), 0, 0);
        p.g("torso", (-12F * carga + 26F * golpe) * (1 - vuelta), (22F * carga - 40F * golpe) * (1 - vuelta), 0);
        p.g("cabeza", 8F * golpe * (1 - vuelta), -10F * carga * (1 - vuelta), 0).g("mandibula", 30F * carga * (1 - vuelta), 0, 0);
        p.g("muslo_d", 18F * golpe * (1 - vuelta), 0, 0).g("muslo_i", -22F * golpe * (1 - vuelta), 0, 0);
        return p;
    }

    /** Latigazo con la cadena (brazo izquierdo): barre de lado a lado. */
    public static Modelo.Pose latigazo(float t, float progreso) {
        Modelo.Pose p = quieto(t);
        float carga = suave(progreso / 0.5F);
        float golpe = suave((progreso - 0.5F) / 0.15F);
        float vuelta = suave((progreso - 0.8F) / 0.2F);
        float v = 1 - vuelta;
        p.g("brazo_i", (-80F * carga + 10F * golpe) * v, (-60F * carga + 140F * golpe) * v, (70F * carga - 40F * golpe) * v);
        p.g("antebrazo_i", -30F * carga * v, 0, 0);
        p.g("torso", 0, (-30F * carga + 55F * golpe) * v, 0).g("cabeza", 0, (20F * carga - 30F * golpe) * v, 0);
        p.g("mandibula", 25F * carga * v, 0, 0);
        return p;
    }

    /** Salto y pisotón: se agacha, salta (la raíz sube) y cae aplastando. progreso 0..1, altura en bloques. */
    public static Modelo.Pose salto(float t, float progreso, float altura) {
        Modelo.Pose p = quieto(t);
        float agacharse = suave(progreso / 0.25F) * (1 - suave((progreso - 0.25F) / 0.1F));
        float aire = progreso > 0.3F && progreso < 0.8F ? (progreso - 0.3F) / 0.5F : progreso >= 0.8F ? 1 : 0;
        float caida = suave((progreso - 0.8F) / 0.08F) * (1 - suave((progreso - 0.9F) / 0.1F));
        p.raiz.y = -0.6F * agacharse + (progreso > 0.3F && progreso < 0.8F ? 4F * aire * (1 - aire) * altura : 0) - 0.7F * caida;
        float doblar = Math.max(agacharse, caida);
        p.g("muslo_i", -45F * doblar, 0, 0).g("muslo_d", -45F * doblar, 0, 0);
        p.g("pierna_i", 60F * doblar, 0, 0).g("pierna_d", 60F * doblar, 0, 0);
        float arriba = progreso > 0.3F && progreso < 0.8F ? 1 : 0;
        p.g("brazo_i", -150F * arriba + 30F * caida, 0, 30F * arriba).g("brazo_d", -150F * arriba + 30F * caida, 0, -30F * arriba);
        p.g("torso", 25F * doblar - 10F * arriba, 0, 0).g("mandibula", 40F * (arriba + caida), 0, 0);
        return p;
    }

    /** Cae del cielo con los brazos abiertos y las piernas encogidas. */
    public static Modelo.Pose cayendo(float t, float altura) {
        Modelo.Pose p = quieto(t);
        p.raiz.y = altura;
        p.g("brazo_i", -120F, 0, 70F).g("brazo_d", -120F, 0, -70F);
        p.g("muslo_i", -60F, 0, 0).g("muslo_d", -60F, 0, 0).g("pierna_i", 70F, 0, 0).g("pierna_d", 70F, 0, 0);
        p.g("torso", -20F, 0, 0).g("cabeza", -20F, 0, 0).g("mandibula", 45F, 0, 0).g("lengua", -60F, 0, 0);
        return p;
    }

    /** Tras caer: rodilla en el suelo, el puño hundido en la tierra. Se levanta despacio (progreso). */
    public static Modelo.Pose aterrizaje(float t, float progreso) {
        Modelo.Pose p = quieto(t);
        float k = 1 - suave((progreso - 0.4F) / 0.6F);
        p.raiz.y = -1.25F * k;
        p.g("muslo_i", -85F * k, 0, -10F * k).g("pierna_i", 80F * k, 0, 0);
        p.g("muslo_d", 20F * k, 0, 10F * k).g("pierna_d", 75F * k, 0, 0);
        p.g("torso", 35F * k, 0, 0).g("cabeza", -40F * k, 0, 0);
        p.g("brazo_d", -50F * k, 0, -5F * k).g("antebrazo_d", -10F * k, 0, 0);
        p.g("brazo_i", 20F * k, 0, 25F * k);
        return p;
    }

    /** Muere: cae de rodillas, se encorva y se desploma hacia delante. */
    public static Modelo.Pose morir(float t, float progreso) {
        Modelo.Pose p = new Modelo.Pose();
        float rodillas = suave(progreso / 0.35F);
        float desplome = suave((progreso - 0.45F) / 0.35F);
        float temblor = s(t * 3F) * 4F * (1 - desplome);
        p.raiz.y = -1.35F * rodillas - 0.9F * desplome;
        p.raiz.z = 1.2F * desplome;
        p.raizGiro.x = 70F * desplome;
        p.g("muslo_i", -85F * rodillas, 0, 0).g("muslo_d", -85F * rodillas, 0, 0);
        p.g("pierna_i", 95F * rodillas, 0, 0).g("pierna_d", 95F * rodillas, 0, 0);
        p.g("torso", 25F * rodillas, 0, temblor).g("cabeza", 30F * rodillas - 40F * (rodillas - desplome), temblor * 2F, 15F * rodillas);
        p.g("mandibula", 35F, 0, 0).g("lengua", 20F, 0, temblor * 3F);
        p.g("brazo_i", 10F * rodillas - 100F * desplome, 0, 15F).g("brazo_d", 10F * rodillas - 100F * desplome, 0, -15F);
        return p;
    }

    /** Asomado, con la cabeza ladeada (para los sustos en la casa). */
    public static Modelo.Pose acechar(float t) {
        Modelo.Pose p = quieto(t);
        p.g("torso", 18F, 0, 0).g("cabeza", -10F, 0, 32F).g("mandibula", 26F, 0, 0);
        p.g("brazo_i", -70F, 0, 30F).g("antebrazo_i", -60F, 0, 0).g("brazo_d", -20F, 0, -10F);
        return p;
    }

    /** Aturdido: medio arrodillado, la cabeza le da vueltas y la lengua le cuelga. Se recupera al final. */
    public static Modelo.Pose aturdido(float t, float progreso) {
        Modelo.Pose p = quieto(t);
        float k = suave(progreso / 0.12F) * (1 - suave((progreso - 0.85F) / 0.15F));
        float bam = s(t * 0.3F);
        p.raiz.y = -0.7F * k;
        p.raizGiro.z = bam * 6F * k;
        p.g("muslo_i", -50F * k, 0, -8F * k).g("pierna_i", 55F * k, 0, 0);
        p.g("muslo_d", -20F * k, 0, 8F * k).g("pierna_d", 40F * k, 0, 0);
        p.g("torso", 28F * k, bam * 10F * k, bam * 6F * k).g("cabeza", 20F * k, -bam * 25F * k, bam * 18F * k);
        p.g("brazo_i", 15F * k, 0, 20F * k + bam * 5F).g("brazo_d", 15F * k, 0, -20F * k + bam * 5F);
        p.g("mandibula", 30F * k, 0, 0).g("lengua", 40F * k, 0, bam * 20F * k);
        return p;
    }

    /** Agarra con la mano izquierda (la del saco): la echa atrás, la lanza al frente y la recoge. */
    public static Modelo.Pose agarrar(float t, float progreso) {
        Modelo.Pose p = quieto(t);
        float carga = suave(progreso / 0.5F);
        float lanza = suave((progreso - 0.5F) / 0.12F);
        float vuelta = suave((progreso - 0.75F) / 0.25F);
        float v = 1 - vuelta;
        p.g("brazo_i", (30F * carga - 120F * lanza) * v + 20F * vuelta, 0, (25F - 20F * lanza) * v);
        p.g("antebrazo_i", (-50F * carga + 45F * lanza) * v, 0, 0);
        p.g("torso", (-8F * carga + 25F * lanza) * v, (-20F * carga + 30F * lanza) * v, 0);
        p.g("cabeza", -10F * carga * v, 0, 0).g("mandibula", 35F * carga * v, 0, 0).g("lengua", -25F * carga * v, 0, 0);
        return p;
    }

    /** Tic de la cabeza: un giro brusco que se aplica encima de otra pose. */
    public static void tic(Modelo.Pose p, float lado) {
        p.g("cabeza", 6F, 18F * lado, 28F * lado).g("mandibula", 12F, 0, 0);
    }
}

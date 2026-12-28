package rebalia.mod.entidad;

import java.util.Locale;

/** Lo que un NPC hace con los brazos y la cabeza. Cada uno es una animación de assets/rebalia_mod/animaciones/npc.json. */
public enum Gesto {
    NINGUNO, SALUDAR, HABLAR, ESCUCHAR, CRUZAR_BRAZOS, MANOS_EN_LA_CINTURA, RASCARSE, CUBRIRSE, TRABAJAR, COMER, HUIR, ESCONDERSE,
    ALEGRIA, TRISTEZA, ENOJO, MIEDO, VERGUENZA, AVISAR, ACUDIR, SUPLICAR;

    /** Como se llama en ese archivo. */
    public String nombre() {
        return name().toLowerCase(Locale.ROOT);
    }
}

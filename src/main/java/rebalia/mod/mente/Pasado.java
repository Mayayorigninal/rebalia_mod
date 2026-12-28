package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Los días que un pueblo ya vivió antes de que alguien lo visite, para que nadie sea un desconocido el primer día. Al final
 * se borran las penas y los chismes: queda a quién quiere cada quien.
 */
public final class Pasado {
    public static final int DIAS = 60;
    private static final int LUGARES_PARA_COMER = 8;

    /** Dónde suele estar alguien: su casa y su trabajo, o null si no tiene. */
    public record Rutina(String persona, String casa, String trabajo) {
    }

    private Pasado() {
    }

    public static void vivir(Comunidad pueblo, List<Rutina> rutinas, int dias) {
        for (int dia = 0; dia < dias; dia++) {
            dia(pueblo, rutinas);
        }
        for (Mente una : pueblo.mentes.values()) {
            una.estres = 0;
            una.enCrisis = 0;
            una.malDia = false;
            una.vivencias.clear();
            una.versiones.clear();
            una.ideas.clear();
            una.conclusiones.clear();
            una.contadas.clear();
        }
        pueblo.sucesos.clear();
    }

    /** Un día cualquiera: en casa, en el trabajo, comiendo y paseando. */
    static void dia(Comunidad pueblo, List<Rutina> rutinas) {
        for (int hora = 0; hora < 24; hora++) {
            pueblo.calendario.avanzar(Calendario.HORA, List.of());
            int ahora = (hora + 6) % 24;
            if (ahora >= 21 || ahora < 7) {
                continue;
            }
            boolean enCasa = ahora == 7 || ahora >= 19;
            boolean comiendo = ahora == 13;
            Function<Rutina, String> donde = una -> enCasa ? una.casa()
                    : comiendo || una.trabajo() == null || ahora >= 17 ? "calle" + pueblo.azar.nextInt(LUGARES_PARA_COMER) : una.trabajo();
            Map<String, List<String>> juntos = new HashMap<>();
            for (Rutina una : rutinas) {
                String lugar = donde.apply(una);
                if (lugar != null) {
                    juntos.computeIfAbsent(lugar, nadie -> new ArrayList<>()).add(una.persona());
                }
            }
            juntos.values().forEach(pueblo::encuentro);
        }
        pueblo.amanece();
    }
}

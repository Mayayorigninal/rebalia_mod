package rebalia.mod.mente;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Parecidos;

/** Lee mente/acciones.yml, el menú de lo que se le puede hacer a alguien. */
public final class LectorDeAcciones {
    private static final double CARINO = 0.35;

    private LectorDeAcciones() {
    }

    /** En el orden en que están escritas, que es el del menú. */
    public static Map<String, AccionDelMenu> todas(Campos campos) {
        Map<String, AccionDelMenu> todas = new LinkedHashMap<>();
        for (String id : List.copyOf(campos.nombres())) {
            Campos una = campos.dentro(id);
            if (una != null) {
                todas.put(id, accion(id, una));
                una.cerrar();
            }
        }
        return todas;
    }

    private static AccionDelMenu accion(String id, Campos una) {
        String grupo = una.textoObligatorio("grupo");
        if (!grupo.isEmpty() && !AccionDelMenu.Grupo.nombres().contains(grupo)) {
            una.error(una.linea("grupo"), "«grupo» puede ser: " + String.join(", ", AccionDelMenu.Grupo.nombres()) + Parecidos.pista(grupo, AccionDelMenu.Grupo.nombres()));
        }
        Map<String, Double> inclina = new HashMap<>(LectorDeCaracter.numeros(una, "sube", 100));
        LectorDeCaracter.numeros(una, "baja", 100).forEach((cual, cuanto) -> inclina.put(cual, -cuanto));
        String nombre = una.textoObligatorio("nombre");
        String paso = una.texto("paso", "Elegiste «" + nombre + "» con {npc}");
        return new AccionDelMenu(id, AccionDelMenu.Grupo.values()[Math.max(0, AccionDelMenu.Grupo.nombres().indexOf(grupo))], nombre,
                una.numero("base", 0, -200, 200), una.numero("quiere", CARINO, 0, 5), Map.copyOf(inclina), cambia(una), una.numero("gusta", 0, 0, 50),
                deja(una), paso, una.texto("no_paso", paso), pide(una));
    }

    private static Lazo.Cambia cambia(Campos una) {
        Campos lazo = una.dentro("lazo");
        if (lazo == null) {
            return new Lazo.Cambia(0, 0, 0, 0);
        }
        var leido = new Lazo.Cambia(lazo.numero("carino", 0, -50, 50), lazo.numero("confianza", 0, -50, 50), lazo.numero("respeto", 0, -50, 50), 0);
        lazo.cerrar();
        return leido;
    }

    private static Map<AccionDelMenu.Fin, String> deja(Campos una) {
        Map<AccionDelMenu.Fin, String> todos = new EnumMap<>(AccionDelMenu.Fin.class);
        Campos deja = una.dentro("deja");
        if (deja != null) {
            for (AccionDelMenu.Fin fin : AccionDelMenu.Fin.values()) {
                if (deja.tiene(fin.nombre())) {
                    todos.put(fin, deja.textoObligatorio(fin.nombre()));
                }
            }
            deja.cerrar();
        }
        return todos;
    }

    private static AccionDelMenu.Pide pide(Campos una) {
        Campos pide = una.dentro("pide");
        if (pide == null) {
            return new AccionDelMenu.Pide(false, false, false, false, 0);
        }
        var leido = new AccionDelMenu.Pide(pide.siNo("pareja", false), pide.siNo("novios", false), pide.siNo("se_llevan_mal", false), pide.siNo("anda_mal", false),
                pide.numero("gusta", 0, 0, 100));
        pide.cerrar();
        return leido;
    }
}

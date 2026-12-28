package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Parecidos;

/** Lee lo que puede pasarle a alguien y cómo lo siente. */
public final class LectorDeHechos {
    private LectorDeHechos() {
    }

    /** Todos los de un archivo: cada campo es uno. */
    public static Map<String, Hecho> todos(Campos campos) {
        Map<String, Hecho> hechos = new HashMap<>();
        for (String id : List.copyOf(campos.nombres())) {
            Campos uno = campos.dentro(id);
            if (uno != null) {
                hechos.put(id, uno(id, uno));
            }
        }
        return hechos;
    }

    private static Hecho uno(String id, Campos campos) {
        double fuerza = campos.numero("fuerza", 30, 0, 100);
        List<Hecho.Causa> causas = new ArrayList<>();
        Campos emociones = campos.dentro("emociones");
        if (emociones == null) {
            campos.error(campos.linea(), "a «" + id + "» le falta «emociones», como «emociones: {enojo: {sube_con: genio}}»");
        } else {
            for (String nombre : List.copyOf(emociones.nombres())) {
                Emocion emocion = Emocion.conNombre(nombre);
                if (emocion == null) {
                    emociones.error(emociones.linea(nombre), "no conozco la emoción «" + nombre + "». Puede ser: "
                            + String.join(", ", Emocion.nombres()) + Parecidos.pista(nombre, Emocion.nombres()));
                    continue;
                }
                Campos suya = emociones.dentro(nombre);
                causas.add(suya == null ? new Hecho.Causa(emocion, 1, null, null)
                        : new Hecho.Causa(emocion, suya.numero("peso", 1, 0.1, 3), LectorDeCaracter.rasgo(suya, "sube_con"), LectorDeCaracter.rasgo(suya, "baja_con")));
                if (suya != null) {
                    suya.cerrar();
                }
            }
        }
        double aprecio = campos.numero("aprecio", 0, -100, 100);
        double dano = campos.numero("dano", 0, -1, 1);
        boolean violento = campos.siNo("violento", false);
        double dura = campos.numero("dura", 6, 0.1, 1000);
        double seCuenta = campos.numero("se_cuenta", 0, 0, 1);
        boolean imborrable = campos.siNo("imborrable", false);
        Map<String, Double> valores = LectorDeCaracter.numeros(campos, "valores", 1);
        boolean cansa = campos.siNo("cansa", false);
        double perdona = campos.numero("perdona", 0, 0, 1);
        Hecho.Relato relato = relato(id, campos, seCuenta > 0);
        campos.cerrar();
        return new Hecho(id, fuerza, List.copyOf(causas), aprecio, dano, valores, violento, dura, seCuenta, imborrable, cansa, perdona, relato);
    }

    private static Hecho.Relato relato(String id, Campos campos, boolean seCuenta) {
        Campos suyo = campos.dentro("cuenta_como");
        if (suyo == null) {
            campos.error(campos.linea(), "a «" + id + "» le falta «cuenta_como», las palabras con que se cuenta");
            return new Hecho.Relato("", "", List.of(""), List.of(""));
        }
        String deOtro = suyo.textoObligatorio("de_otro");
        List<String> chisme = grados(suyo, "chisme", null);
        if (seCuenta && chisme == null) {
            suyo.error(suyo.linea(), "«" + id + "» se cuenta, y le falta «chisme», cómo lo dice quien no lo vivió");
        }
        List<String> siFalta = chisme == null ? List.of(deOtro) : chisme;
        var relato = new Hecho.Relato(suyo.texto("a_ti", deOtro), deOtro, grados(suyo, "lo_que_hiciste", siFalta), siFalta);
        suyo.cerrar();
        return relato;
    }

    /** Una sola manera de decirlo, o cuatro, de menos a más exagerada. */
    private static List<String> grados(Campos campos, String campo, List<String> siFalta) {
        List<String> suyos = campos.textos(campo);
        if (suyos.size() > 1 && suyos.size() != Version.MAS_EXAGERADO + 1) {
            campos.error(campos.linea(campo), "«" + campo + "» es una frase, o cuatro de menos a más exagerada; la segunda es como fue");
            return siFalta;
        }
        return suyos.isEmpty() ? siFalta : List.copyOf(suyos);
    }
}

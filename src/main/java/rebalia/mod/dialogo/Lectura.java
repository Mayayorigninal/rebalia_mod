package rebalia.mod.dialogo;

import java.util.List;
import java.util.regex.Pattern;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.dinero.Monedas;
import rebalia.mod.dinero.Reservados;

/** Lo que una condición o una acción necesita para leerse de su archivo. */
public record Lectura(Campos campos, Menciones menciones) {
    private static final Pattern CLAVE = Pattern.compile("(?:[\\p{L}\\d_-]|\\{npc})+");
    private static final Pattern MISION = Pattern.compile("[\\p{L}\\d_-]+");

    /** Ese campo como texto, y anota que nombra algo que debe existir. */
    public String nombre(String campo, Menciones.Tipo tipo) {
        String nombre = campos.textoObligatorio(campo);
        if (!nombre.isEmpty()) {
            menciones.agregar(tipo, nombre, campos.linea(campo));
        }
        return nombre;
    }

    /** El nombre de un recuerdo. */
    public String clave(String campo, Menciones.Tipo tipo) {
        String clave = nombre(campo, tipo);
        if (!clave.isEmpty() && !CLAVE.matcher(clave).matches()) {
            campos.error(campos.linea(campo), "«" + clave + "» solo puede llevar letras, números, _ y {npc}");
        }
        return clave;
    }

    /** El nombre de una misión, que en FTB Quests es una etiqueta. Se puede escribir con «#» o sin él. */
    public String mision(String campo) {
        String mision = Misiones.sinGato(campos.textoObligatorio(campo));
        if (!mision.isEmpty() && !MISION.matcher(mision).matches()) {
            campos.error(campos.linea(campo), "el nombre de la misión «" + mision + "» solo puede llevar letras, números, _ y -");
        }
        menciones.agregar(Menciones.Tipo.MISION, mision, campos.linea(campo));
        return mision;
    }

    /** Un objeto o, si empieza con «#», una etiqueta de objetos. */
    public String objetoOEtiqueta(String campo) {
        String nombre = campos.textoObligatorio(campo);
        if (nombre.startsWith("#")) {
            menciones.agregar(Menciones.Tipo.ETIQUETA_DE_OBJETO, nombre.substring(1), campos.linea(campo));
        } else if (!nombre.isEmpty()) {
            menciones.agregar(Menciones.Tipo.OBJETO, nombre, campos.linea(campo));
        }
        return nombre;
    }

    /** Uno o varios de esos nombres. */
    public List<String> unoDe(String campo, List<String> validos) {
        List<String> escritos = campos.textos(campo);
        if (escritos.isEmpty()) {
            campos.error(campos.linea(campo), "«" + campo + "» puede ser: " + String.join(", ", validos));
        }
        for (String escrito : escritos) {
            if (!validos.contains(escrito)) {
                campos.error(campos.linea(campo), "«" + campo + "» no puede ser «" + escrito + "». Puede ser: "
                        + String.join(", ", validos) + Parecidos.pista(escrito, validos));
            }
        }
        return escritos;
    }

    /** Si dice «para: todos» y no solo para este jugador. */
    public boolean esParaTodos() {
        String para = campos.texto("para", "jugador");
        if (!para.equals("todos") && !para.equals("jugador")) {
            campos.error(campos.linea("para"), "«para» puede ser «jugador» o «todos»");
        }
        return para.equals("todos");
    }

    public Espera espera(String campo) {
        String texto = campos.texto(campo, null);
        Espera espera = texto == null ? null : Espera.de(texto);
        if (texto != null && espera == null) {
            campos.error(campos.linea(campo), "«" + campo + "» es un tiempo del juego, como «1 dia» o «6 horas», o del "
                    + "reloj de verdad, como «20 horas reales» o «10 minutos reales», y dice «" + texto + "»");
        }
        return espera;
    }

    public int cantidad() {
        return (int) campos.numero("cantidad", 1, 1, 6400);
    }

    /** Una cantidad de dinero, en monedas de tier 1. */
    public long dinero(String campo) {
        campos.textoObligatorio(campo);
        double valor = campos.numero(campo, 1, 1, Monedas.PRECIO_MAXIMO);
        if (valor != Math.rint(valor)) {
            campos.error(campos.linea(campo), "«" + campo + "» debe ser un número entero de monedas");
        }
        return (long) valor;
    }

    /** Un pago que cuenta para los topes, para revisar después que quepa. */
    public long pagoConTope(String campo) {
        long pago = dinero(campo);
        menciones.agregar(Menciones.Tipo.PAGO, Long.toString(pago), campos.linea(campo));
        return pago;
    }

    /** Las monedas no se dan ni se quitan como cualquier objeto: así quedan en el registro y respetan los topes. */
    public void noEsMoneda(String campo, String enVezDeEso) {
        if (Reservados.esMoneda(campos.texto(campo, ""))) {
            campos.error(campos.linea(campo), "para eso usa «" + enVezDeEso + "», como «" + enVezDeEso + ": 50». Así queda anotado");
        }
    }

    public Condicion condicion(String campo) {
        Nodo nodo = campos.nodo(campo);
        return nodo == null ? Condicion.SIEMPRE : Condiciones.leer(campos, nodo, menciones);
    }

    /** Las condiciones que se combinan en ese campo. */
    public List<Condicion> condiciones(String campo) {
        Nodo nodo = campos.nodo(campo);
        if (nodo == null || !nodo.esLista() || nodo.lista().isEmpty()) {
            campos.error(campos.linea(campo), "«" + campo + "» lleva una lista de condiciones, una por línea");
            return List.of();
        }
        return nodo.lista().stream().map(una -> Condiciones.leer(campos, una, menciones)).toList();
    }
}

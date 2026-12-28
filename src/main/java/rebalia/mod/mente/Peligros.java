package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Parecidos;

/**
 * Qué hace la gente ante cada peligro, de mente/peligros.yml. Ninguna situación tiene una sola salida: lo que diga el archivo
 * es lo que haría alguien común, y el carácter de cada quien lo mueve.
 *
 * @param opciones de cada situación y quién, «vecino» o «guerrero», qué tan seguido escoge cada cosa
 * @param inclina  qué rasgos hacen más probable cada cosa
 */
public record Peligros(Map<Situacion, Map<Boolean, Map<Reaccion, Double>>> opciones, Map<Reaccion, Map<String, Double>> inclina) {
    private static final double MENOS = 0.25;
    private static final double MAS = 4;
    private static final String INCLINA = "inclina";
    private static final String VECINO = "vecino";
    private static final String GUERRERO = "guerrero";

    /**
     * @param guerrero si sabe pelear
     * @param puede    lo que en este momento se puede hacer
     * @param azar     de 0 a 1
     * @return null si nada de lo que haría se puede
     */
    public Reaccion decidir(Situacion cual, boolean guerrero, Caracter suyo, Set<Reaccion> puede, double azar) {
        Map<Reaccion, Double> pesos = new EnumMap<>(Reaccion.class);
        opciones.get(cual).get(guerrero).forEach((una, normal) -> {
            if (puede.contains(una)) {
                pesos.put(una, normal * cuanto(una, suyo));
            }
        });
        double falta = azar * pesos.values().stream().mapToDouble(uno -> uno).sum();
        Reaccion ultima = null;
        for (var par : pesos.entrySet()) {
            ultima = par.getKey();
            falta -= par.getValue();
            if (falta < 0) {
                return ultima;
            }
        }
        return ultima;
    }

    /** Cuánto más o menos probable la hace su carácter. Nadie llega a ser del todo previsible. */
    double cuanto(Reaccion una, Caracter suyo) {
        double total = 0;
        for (var par : inclina.getOrDefault(una, Map.of()).entrySet()) {
            Rasgo rasgo = Rasgo.conNombre(par.getKey());
            total += par.getValue() * (rasgo == null ? suyo.inclina(par.getKey()) : suyo.inclina(rasgo));
        }
        return Math.max(MENOS, Math.min(MAS, Math.exp(total)));
    }

    /** Lo que nombra «inclina» y no es un rasgo ni está en valores.yml. */
    public List<String> faltantes(Set<String> valores) {
        List<String> faltan = new ArrayList<>();
        inclina.forEach((una, suyos) -> suyos.keySet().stream().filter(uno -> Rasgo.conNombre(uno) == null && !valores.contains(uno))
                .forEach(uno -> faltan.add("en «inclina» de peligros.yml, «" + una.nombre() + "»: " + LectorDeCaracter.revisar(uno, valores)
                        + ". También puede ser un rasgo: " + String.join(", ", Rasgo.nombres()))));
        return faltan;
    }

    /** Estos, con los escritos en la carpeta del servidor encima. */
    public Peligros con(Peligros otros) {
        Map<Situacion, Map<Boolean, Map<Reaccion, Double>>> juntas = new EnumMap<>(opciones);
        otros.opciones.forEach((cual, suyas) -> {
            Map<Boolean, Map<Reaccion, Double>> ambas = new HashMap<>(juntas.getOrDefault(cual, Map.of()));
            ambas.putAll(suyas);
            juntas.put(cual, ambas);
        });
        Map<Reaccion, Map<String, Double>> rasgos = new EnumMap<>(Reaccion.class);
        rasgos.putAll(inclina);
        rasgos.putAll(otros.inclina);
        return new Peligros(juntas, rasgos);
    }

    public static Peligros leer(Campos campos) {
        Map<Situacion, Map<Boolean, Map<Reaccion, Double>>> opciones = new EnumMap<>(Situacion.class);
        Map<Reaccion, Map<String, Double>> inclina = new EnumMap<>(Reaccion.class);
        for (Situacion cual : Situacion.values()) {
            Campos una = campos.dentro(cual.nombre());
            if (una != null) {
                Map<Boolean, Map<Reaccion, Double>> suyas = new HashMap<>();
                for (String quien : List.of(VECINO, GUERRERO)) {
                    if (una.tiene(quien)) {
                        suyas.put(quien.equals(GUERRERO), reacciones(una, quien));
                    }
                }
                una.cerrar();
                opciones.put(cual, suyas);
            }
        }
        Campos rasgos = campos.dentro(INCLINA);
        if (rasgos != null) {
            for (String nombre : List.copyOf(rasgos.nombres())) {
                Reaccion una = reaccion(rasgos, INCLINA, nombre);
                if (una != null) {
                    inclina.put(una, LectorDeCaracter.numeros(rasgos, nombre, 5));
                }
            }
            rasgos.cerrar();
        }
        campos.cerrar();
        return new Peligros(opciones, inclina);
    }

    private static Map<Reaccion, Double> reacciones(Campos una, String quien) {
        Map<Reaccion, Double> todas = new EnumMap<>(Reaccion.class);
        LectorDeCaracter.numeros(una, quien, 1000).forEach((nombre, cuanto) -> {
            Reaccion leida = reaccion(una, quien, nombre);
            if (leida != null && cuanto > 0) {
                todas.put(leida, cuanto);
            }
        });
        if (todas.size() < 2) {
            una.error(una.linea(quien), "«" + quien + "» necesita al menos dos cosas que hacer, como «{huir: 60, pedir_ayuda: 30}»");
        }
        return todas;
    }

    private static Reaccion reaccion(Campos campos, String campo, String nombre) {
        int cual = Reaccion.nombres().indexOf(nombre);
        if (cual < 0) {
            campos.error(campos.linea(campo), "no conozco «" + nombre + "»" + Parecidos.pista(nombre, Reaccion.nombres()) + ". Puede ser: " + String.join(", ", Reaccion.nombres()));
            return null;
        }
        return Reaccion.values()[cual];
    }
}

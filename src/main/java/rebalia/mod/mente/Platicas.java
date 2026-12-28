package rebalia.mod.mente;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import rebalia.mod.datos.Semilla;

/** Cómo se llevan los vecinos cuando se ven: con quién platican, si congenian y cómo termina. */
final class Platicas {
    /** Desde aquí a alguien le importa mucho algo, o nada. */
    private static final double MUCHO = 0.4;

    private final Comunidad pueblo;

    Platicas(Comunidad pueblo) {
        this.pueblo = pueblo;
    }

    void encuentro(List<String> juntos) {
        List<Mente> libres = new ArrayList<>(juntos.stream().filter(pueblo::esta).map(pueblo.mentes::get).toList());
        Collections.shuffle(libres, pueblo.azar);
        while (libres.size() > 1) {
            Mente una = libres.removeLast();
            Mente mejor = null;
            double mayor = Double.NEGATIVE_INFINITY;
            for (Mente otra : libres) {
                double gusto = una.aprecio(otra.persona, pueblo.calendario) + pueblo.azar.nextGaussian() * 25;
                if (gusto > mayor) {
                    mayor = gusto;
                    mejor = otra;
                }
            }
            libres.remove(mejor);
            double ganas = (una.caracter.de(Rasgo.SOCIABLE) + mejor.caracter.de(Rasgo.SOCIABLE)) / 200.0;
            if (mayor > -45 && pueblo.azar.nextDouble() < ganas) {
                platicar(una, mejor);
            }
        }
    }

    Resultado.Platica platicar(Mente a, Mente b) {
        Calendario calendario = pueblo.calendario;
        double afin = afinidad(a, b);
        double tension = Math.max(0, -a.aprecio(b.persona, calendario)) / 100 + (a.estres + b.estres) / 4000;
        double pleito = (0.003 + Math.max(0, -afin) * 0.03 + tension * 0.04) * (a.caracter.fuerza(Rasgo.GENIO) + b.caracter.fuerza(Rasgo.GENIO)) / 2;
        for (int turno = 0; turno < 2; turno++) {
            Mente uno = turno == 0 ? a : b;
            Mente otro = turno == 0 ? b : a;
            uno.lazos.put(otro.persona, uno.lazos.getOrDefault(otro.persona, Lazo.nuevo(primeraImpresion(afin), null, calendario.ahora())).platicaron());
            // A quien le echa de más se le va dejando de creer, aunque caiga bien.
            uno.mover(otro.persona, new Lazo.Cambia(afin * 1.6, afin * 0.9 + 0.2 + Math.min(0, otro.caracter.inclina(Rasgo.HONRADEZ)) * 2.6,
                    coinciden(uno, otro) * 0.6, 0), calendario);
            uno.satisfacer(Necesidad.COMPANIA, calendario);
            if (uno.esFamilia(otro.persona)) {
                uno.satisfacer(Necesidad.FAMILIA, calendario);
            }
        }
        if (pueblo.azar.nextDouble() < pleito) {
            pelearse(a, b);
            return new Resultado.Platica(Resultado.PLEITO);
        }
        Resultado como = Resultado.NORMAL;
        if (pueblo.azar.nextDouble() < 0.05 * a.caracter.fuerza(Rasgo.BONDAD) * (1 + afin)) {
            pueblo.paso("ayuda", a.persona, b.persona, List.of());
        } else if (pueblo.azar.nextDouble() < 0.10 * (1 + afin)) {
            pueblo.paso("buen_rato", a.persona, b.persona, List.of());
            pueblo.paso("buen_rato", b.persona, a.persona, List.of());
            como = Resultado.BUEN_RATO;
        }
        consolar(b, a);
        como = consolar(a, b) ? Resultado.CONSUELO : como;
        pueblo.chismes().contar(b, a);
        Version contada = pueblo.chismes().contar(a, b);
        if (contada != null) {
            b.satisfacer(Necesidad.NOVEDAD, calendario);
        }
        return contada == null ? new Resultado.Platica(como) : chisme(a, b, contada);
    }

    private Resultado.Platica chisme(Mente cuenta, Mente oye, Version una) {
        Interior suyo = new Interior(pueblo, cuenta, oye.persona);
        String chisme = suyo.decir(una);
        Suceso suceso = pueblo.sucesos.get(una.suceso());
        String victima = suceso.victima();
        if (cuenta.persona.equals(victima)) {
            // Lo suyo no lo cuenta como «dicen que».
            return new Resultado.Platica(Resultado.CHISME, chisme, Map.of(), Map.of());
        }
        Map<String, String> sabe = new HashMap<>(Map.of("chisme", chisme, "via", una.via().name().toLowerCase(Locale.ROOT),
                "suceso", suceso.acto(), "grado", Integer.toString(una.grado())));
        if (victima != null && !oye.persona.equals(victima)) {
            sabe.put("victima", suyo.nombrar(victima));
        }
        Version creyo = oye.versiones.get(una.suceso());
        Map<String, String> toma = new HashMap<>(Map.of("cree", creyo != null && creyo.laCree() ? "sí" : "no", "suceso", suceso.acto(),
                "grado", Integer.toString(creyo == null ? una.grado() : creyo.grado()), "rol", oye.esFamilia(victima) ? "familia" : "oidas"));
        if (sabe.containsKey("victima")) {
            toma.put("victima", new Interior(pueblo, oye, cuenta.persona).nombrar(victima));
        }
        oye.vivencias.stream().filter(vivencia -> vivencia.suceso() == una.suceso()).findFirst()
                .ifPresent(vivencia -> toma.put("emo", vivencia.emocion().nombre()));
        return new Resultado.Platica(Resultado.CHISME, chisme, sabe, toma);
    }

    void pelearse(Mente a, Mente b) {
        pueblo.paso("pleito", a.persona, b.persona, List.of());
        tambienLoSiente(a, b);
    }

    /** En un pleito los dos salen molestos, pero es uno solo y se cuenta una vez. */
    private void tambienLoSiente(Mente quien, Mente con) {
        Hecho pleito = pueblo.hechos().get("pleito");
        if (pleito != null) {
            pueblo.enterarse(quien, pleito, new Suceso(0, "pleito", con.persona, quien.persona, null, 0, null, pueblo.calendario.ahora()),
                    Version.propia(0, con.persona, Vivencia.Via.VIVIDO, pueblo.calendario.ahora()));
        }
    }

    /** Quien quiere a alguien que está mal, lo anima. */
    private boolean consolar(Mente quien, Mente aQuien) {
        if (aQuien.estres > 250 && quien.aprecio(aQuien.persona, pueblo.calendario) >= Aprecio.SIMPATIA.desde()
                && pueblo.azar.nextDouble() < quien.caracter.fuerza(Rasgo.BONDAD) * 0.5) {
            pueblo.paso("consuelo", quien.persona, aQuien.persona, List.of());
            aQuien.estres = Math.max(0, aQuien.estres - 60);
            aQuien.enCrisis = 0;
            return true;
        }
        return false;
    }

    private static double primeraImpresion(double afin) {
        return 6 + afin * 10;
    }

    /** Qué tanto congenian esos dos, de -1.2 a 1.5. Siempre es igual para la misma pareja, y casi siempre algo bueno. */
    static double afinidad(Mente a, Mente b) {
        boolean orden = a.persona.compareTo(b.persona) < 0;
        double base = Semilla.azar(orden ? a.persona + "+" + b.persona : b.persona + "+" + a.persona, 41).nextGaussian() * 0.45 + 0.3;
        if (a.caracter.alto(Rasgo.GENIO) && b.caracter.alto(Rasgo.GENIO)) {
            base -= 0.5;
        }
        if (a.caracter.alto(Rasgo.ORGULLO) && b.caracter.alto(Rasgo.ORGULLO)) {
            base -= 0.3;
        }
        base += (a.caracter.de(Rasgo.BONDAD) + b.caracter.de(Rasgo.BONDAD) - 100) / 250.0;
        return Math.max(-1.2, Math.min(1.5, base + coinciden(a, b) * 0.25));
    }

    /** Cuántas cosas les importan a los dos, menos las que a uno le importan y al otro no. */
    private static double coinciden(Mente a, Mente b) {
        double suma = 0;
        for (String valor : a.caracter.valores().keySet()) {
            double uno = a.caracter.inclina(valor);
            double otro = b.caracter.inclina(valor);
            suma += uno >= MUCHO && otro >= MUCHO ? 1 : uno >= MUCHO && otro <= -MUCHO || uno <= -MUCHO && otro >= MUCHO ? -1.2 : 0;
        }
        return suma;
    }
}

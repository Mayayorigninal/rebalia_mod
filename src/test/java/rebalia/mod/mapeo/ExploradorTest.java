package rebalia.mod.mapeo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import rebalia.mod.casas.Casa;
import rebalia.mod.casas.Casa.Lugar;
import rebalia.mod.casas.Mueble;

/** Lo que entiende la cámara de una casa, con planos dibujados con letras. */
class ExploradorTest {
    /**
     * Un piso visto desde arriba, a la altura 64: «#» pared, «.» piso con techo, espacio es afuera, «D» puerta, «B» almohada con «b» a su derecha,
     * «S» asiento, «H» horno, «T» una mesa, «C» cofre, «P» portón y «+» parcela sembrada.
     */
    private record Plano(List<String> filas) implements Vista {
        static Plano de(String dibujo) {
            return new Plano(dibujo.lines().toList());
        }

        private char en(int x, int z) {
            return z < 0 || z >= filas.size() || x < 0 || x >= filas.get(z).length() ? ' ' : filas.get(z).charAt(x);
        }

        Bloque donde(char cual) {
            for (int z = 0; z < filas.size(); z++) {
                if (filas.get(z).indexOf(cual) >= 0) {
                    return new Bloque(filas.get(z).indexOf(cual), 64, z);
                }
            }
            throw new AssertionError(cual);
        }

        @Override
        public double suelo(int x, int z, double cerca) {
            return switch (en(x, z)) {
                case '#', 'T', 'H' -> Double.NaN;
                case 'B', 'b', 'S', 'C' -> 64.5;
                default -> 64;
            };
        }

        @Override
        public boolean techo(Celda celda) {
            return " P+".indexOf(en(celda.x(), celda.z())) < 0;
        }

        @Override
        public Mueble mueble(Bloque bloque) {
            char cual = en(bloque.x(), bloque.z());
            if (bloque.y() != 64) {
                return bloque.y() == 63 && cual == '+' ? Mueble.puesto("granjero") : null;
            }
            return switch (cual) {
                case 'B', 'b' -> Mueble.CAMA;
                case 'D' -> Mueble.PUERTA;
                case 'P' -> Mueble.PORTON;
                case 'S' -> Mueble.ASIENTO;
                case 'H' -> Mueble.puesto("panadero");
                case 'C' -> Mueble.GUARDAR;
                default -> null;
            };
        }

        @Override
        public Bloque principal(Bloque bloque) {
            return en(bloque.x(), bloque.z()) == 'b' ? new Bloque(bloque.x() - 1, bloque.y(), bloque.z()) : bloque;
        }

        @Override
        public boolean seCamina(Celda a, Celda b) {
            return true;
        }
    }

    private static final Explorador.Tramo CALLE = new Explorador.Tramo(new Lugar(-20, 64, 14.5), new Lugar(40, 64, 14.5), 3);
    private static final String CASA = """
            ###########
            #Bb..#..Bb#
            #....D....#
            #Bb..#....#
            ###.##.####
            #...#...HH#
            #SS.#C....#
            #...D.....#
            ##D########""";

    private static Explorador.Hallazgo mirar(String dibujo, char desde) {
        var plano = Plano.de(dibujo);
        return new Explorador(plano, "minecraft:overworld", List.of(CALLE)).mirar(plano.donde(desde));
    }

    /** La puerta de la calle es la única de la última fila. */
    private static Explorador.Hallazgo casa() {
        return new Explorador(Plano.de(CASA), "minecraft:overworld", List.of(CALLE)).mirar(new Vista.Bloque(2, 64, 8));
    }

    @Test
    void entiendeUnaCasaDeVariosCuartos() {
        var hallazgo = casa();
        Casa casa = hallazgo.casa();
        assertEquals(List.of(), hallazgo.avisos());
        assertEquals(1, casa.puertas().size());
        assertEquals(new Lugar(2.5, 64, 8.5), casa.puertas().getFirst().en());
        assertEquals(3, casa.cupo());
        assertEquals(2, casa.asientos().size());
        assertEquals(1, casa.puestos().size(), "dos hornos juntos son un puesto");
        assertEquals("panadero", casa.puestos().getFirst().de());
        assertEquals(-90, casa.puestos().getFirst().mira(), "el horno queda al este de donde se para");
        assertEquals(1, hallazgo.paraGuardar());
        assertEquals(new Casa.Caja(0, 63, 0, 10, 67, 8), casa.caja());
        assertEquals(3, casa.camas().stream().map(Casa.Sitio::en).distinct().count());
    }

    /** De la calle a cada mueble, sin atravesar paredes ni camas. */
    @Test
    void losPasillosLleganATodo() {
        Casa casa = casa().casa();
        var plano = Plano.de(CASA);
        for (List<Lugar> pasillo : casa.pasillos()) {
            for (int i = 1; i < pasillo.size(); i++) {
                Lugar a = pasillo.get(i - 1);
                Lugar b = pasillo.get(i);
                for (double parte = 0; parte <= 1; parte += 0.02) {
                    char pisa = plano.en((int) Math.floor(a.x() + (b.x() - a.x()) * parte), (int) Math.floor(a.z() + (b.z() - a.z()) * parte));
                    assertTrue(". D".indexOf(pisa) >= 0, a + " a " + b + " pisa «" + pisa + "»");
                }
            }
        }
        Lugar calle = casa.pasillos().getFirst().getFirst();
        assertTrue(CALLE.distancia(calle) <= 1, calle.toString());
        for (var sitios : List.of(casa.camas(), casa.asientos(), casa.puestos())) {
            sitios.forEach(sitio -> assertTrue(casa.pasillos().stream().anyMatch(uno -> uno.contains(sitio.en())), sitio.toString()));
        }
    }

    @Test
    void desdeUnaCamaTambienSeEntiendeLaCasa() {
        assertEquals(3, mirar(CASA, 'B').casa().cupo());
        assertEquals(1, mirar(CASA, 'B').casa().puertas().size());
    }

    @Test
    void diceDondeEstaElHueco() {
        String rota = CASA.replace("#Bb..#..Bb#", "#Bb..#..Bb ").replace("#....D....#", "#....D..... ");
        var error = assertThrows(IllegalStateException.class, () -> mirar("""
                #####
                #....
                #...#
                ##D##""", 'D'));
        assertTrue(error.getMessage().contains("hay un hueco sin techo en 5, 64, 1"), error.getMessage());
        // Con el resto de la casa cerrado, el cuarto roto queda afuera y los demás sí cuentan.
        assertEquals(2, new Explorador(Plano.de(rota), "minecraft:overworld", List.of(CALLE)).mirar(new Vista.Bloque(2, 64, 8)).casa().cupo());
    }

    @Test
    void entiendeUnTallerSinParedesYUnCorral() {
        Casa taller = mirar("""
                #...#
                .H...
                #...#""", 'H').casa();
        assertEquals(0, taller.puertas().size());
        assertEquals(1, taller.puestos().size());
        assertTrue(CALLE.distancia(taller.pasillos().getFirst().getFirst()) <= 1);
        Casa corral = mirar("""
                ############
                #++++++++++#
                #++++++++++#
                #          #
                #####P######""", 'P').casa();
        assertEquals(3, corral.puestos().size());
        assertEquals(1, corral.puertas().size());
    }

    @Test
    void avisaDeLoQueFalta() {
        var sola = mirar("""
                #######
                #..TBb#
                #..TTT#
                #D#####""", 'D');
        assertEquals(0, sola.casa().cupo());
        var lejos = Plano.de(CASA);
        var sinCalle = new Explorador(lejos, "minecraft:overworld", List.of()).mirar(new Vista.Bloque(2, 64, 8));
        assertTrue(sinCalle.avisos().getFirst().contains("ninguna calle"), sinCalle.avisos().toString());
        assertEquals(new Lugar(2.5, 64, 9.5), sinCalle.casa().pasillos().getFirst().getFirst());
    }
}

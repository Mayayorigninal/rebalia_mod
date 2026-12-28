package rebalia.mod.mente;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Parecidos;

/**
 * Lo que el archivo de un NPC dice de cómo es. Todo es opcional: lo que falte sale de una semilla.
 *
 * @param lazos    a quién quiere o no, y qué es suyo. Solo cuenta la primera vez: después manda lo que pase
 * @param platicar si se le puede preguntar cómo está
 */
public record Alma(Tipo tipo, Map<Rasgo, Integer> caracter, Set<Importa> importa, Map<String, Lazo> lazos, boolean platicar) {
    public static final Alma COMUN = new Alma(Tipo.ALDEANO, Map.of(), Set.of(), Map.of(), true);

    /** Lee «tipo», «caracter», «le_importa», «lazos» y «platicar». */
    public static Alma leer(Campos campos) {
        String escrito = campos.texto("tipo", Tipo.ALDEANO.nombre());
        Tipo tipo = Tipo.conNombre(escrito);
        if (tipo == null) {
            campos.error(campos.linea("tipo"), "«tipo» puede ser: " + String.join(", ", Tipo.nombres()) + Parecidos.pista(escrito, Tipo.nombres()));
            tipo = Tipo.ALDEANO;
        }
        Campos suyo = campos.dentro("caracter");
        Map<Rasgo, Integer> caracter = suyo == null ? Map.of() : LectorDeCaracter.caracter(suyo);
        Set<Importa> importa = LectorDeCaracter.importa(campos, "le_importa");
        Map<String, Lazo> lazos = lazos(campos.dentro("lazos"));
        for (String campo : new String[] {"caracter", "le_importa", "lazos"}) {
            if (!tipo.tieneMente() && campos.tiene(campo)) {
                campos.aviso(campos.linea(campo), "«" + campo + "» no hace nada en un NPC de tipo «" + tipo.nombre() + "», que no tiene mente");
            }
        }
        return new Alma(tipo, caracter, importa, lazos, campos.siNo("platicar", true));
    }

    private static Map<String, Lazo> lazos(Campos campos) {
        if (campos == null) {
            return Map.of();
        }
        Map<String, Lazo> todos = new HashMap<>();
        for (String id : List.copyOf(campos.nombres())) {
            Campos uno = campos.dentro(id);
            if (uno == null) {
                continue;
            }
            String es = uno.texto("es", null);
            Parentesco cual = es == null ? null : Parentesco.conPalabra(es);
            if (es != null && cual == null) {
                uno.error(uno.linea("es"), "«es» puede ser: " + String.join(", ", Parentesco.palabras()) + Parecidos.pista(es, Parentesco.palabras()));
            }
            todos.put(id, new Lazo(uno.numero("aprecio", cual == null ? 40 : 55, -100, 100), 0, cual, 0));
            uno.cerrar();
        }
        return Map.copyOf(todos);
    }
}

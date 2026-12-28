package rebalia.mod.dialogo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import rebalia.mod.datos.Campos;
import rebalia.mod.datos.Nodo;
import rebalia.mod.datos.Parecidos;
import rebalia.mod.dialogo.acciones.Anotar;
import rebalia.mod.dialogo.condiciones.Recuerda;
import rebalia.mod.dialogo.condiciones.Todas;

/** Lee un diálogo: los campos «mostrar», «entrada» y «dialogo» de un archivo de dialogos/ o de npcs/. */
public final class LectorDeDialogo {
    /** Se eligen con las teclas del 1 al 9. */
    private static final int MAXIMO_DE_OPCIONES = 9;
    private static final String PARTES = "dialogo";
    private static final Set<String> HUECOS = Textos.conLosDeLaMente("jugador", "npc", "monedas");

    private record Destino(String parte, int linea) {
    }

    private final Campos campos;
    private final Menciones menciones = new Menciones();
    private final List<Destino> destinos = new ArrayList<>();

    private LectorDeDialogo(Campos campos) {
        this.campos = campos;
    }

    /** Lee esos tres campos y deja los demás a quien llama. */
    public static Dialogo leer(String id, Campos campos) {
        return new LectorDeDialogo(campos).leer(id);
    }

    private Dialogo leer(String id) {
        String forma = campos.texto("mostrar", "ventana");
        if (!forma.equals("ventana") && !forma.equals("chat")) {
            campos.error(campos.linea("mostrar"), "«mostrar» puede ser «ventana» o «chat», y dice «" + forma + "»");
        }
        List<Dialogo.Regla> entrada = entrada();
        Map<String, Dialogo.Parte> partes = new LinkedHashMap<>();
        Nodo nodo = campos.nodo(PARTES);
        if (nodo == null || !nodo.esMapa() || nodo.mapa().isEmpty()) {
            campos.error(campos.linea(PARTES), "«dialogo» lleva sus partes, cada una con un nombre, como «saludo:», y "
                    + "dentro su «texto»");
        } else {
            nodo.mapa().forEach((nombre, suya) -> {
                if (!nombre.matches("[\\p{L}\\d_-]+")) {
                    campos.error(suya.linea(), "la parte «" + nombre + "» solo puede llevar letras, números y _");
                }
                partes.put(nombre, parte(nombre, campos.de(suya)));
            });
            if (entrada.isEmpty()) {
                entrada = List.of(new Dialogo.Regla(Condicion.SIEMPRE, partes.keySet().iterator().next()));
            }
            if (!partes.containsKey(Dialogo.INICIO) && entrada.stream().anyMatch(r -> Dialogo.INICIO.equals(r.irA()))) {
                campos.error(campos.linea("entrada"), "«entrada» no puede llevar a «inicio», porque ahí es donde se elige "
                        + "por dónde empezar. Escribe el nombre de una parte");
            }
            revisarDestinos(partes.keySet());
            revisarQueSeLlegue(nodo, entrada, partes);
        }
        return new Dialogo(id, campos.archivo(), forma.equals("chat"), entrada, partes, menciones);
    }

    private List<Dialogo.Regla> entrada() {
        Nodo nodo = campos.nodo("entrada");
        if (nodo == null) {
            return List.of();
        }
        if (!nodo.esLista()) {
            campos.error(nodo.linea(), "«entrada» es una lista de reglas, como «- ir_a: saludo»");
            return List.of();
        }
        List<Dialogo.Regla> reglas = new ArrayList<>();
        for (Nodo una : nodo.lista()) {
            Campos regla = campos.de(una);
            if (!reglas.isEmpty() && reglas.getLast().si() == Condicion.SIEMPRE) {
                campos.aviso(una.linea(), "nunca llegará a esta regla, porque la anterior no tiene «si» y siempre gana");
            }
            Condicion si = new Lectura(regla, menciones).condicion("si");
            regla.textoObligatorio("ir_a");
            reglas.add(new Dialogo.Regla(si, irA(regla)));
            regla.cerrar();
        }
        if (!reglas.isEmpty() && reglas.getLast().si() != Condicion.SIEMPRE) {
            campos.aviso(nodo.linea(), "la última regla de «entrada» tiene «si»: cuando ninguna se cumpla, no dirá nada");
        }
        return List.copyOf(reglas);
    }

    private String irA(Campos donde) {
        String parte = donde.texto("ir_a", null);
        if (parte != null) {
            destinos.add(new Destino(parte, donde.linea("ir_a")));
        }
        return parte;
    }

    private Dialogo.Parte parte(String nombre, Campos parte) {
        List<Dialogo.Linea> lineas = new ArrayList<>();
        Nodo varias = parte.nodo("lineas");
        if (varias == null) {
            lineas.add(new Dialogo.Linea(null, null, Condicion.SIEMPRE, frases(parte), List.of()));
        } else if (parte.tiene("texto")) {
            parte.error(varias.linea(), "usa «texto» o «lineas», no los dos");
        } else if (!varias.esLista() || varias.lista().isEmpty()) {
            parte.error(varias.linea(), "«lineas» es una lista, con una frase por línea");
        } else {
            varias.lista().forEach(una -> lineas.add(linea(una)));
        }
        List<Dialogo.Entrada> alEntrar = alEntrar(parte);
        List<Dialogo.Opcion> opciones = opciones(parte);
        String sigue = irA(parte);
        if (sigue != null && opciones.isEmpty()) {
            opciones = List.of(new Dialogo.Opcion("", Condicion.SIEMPRE, null, List.of(), sigue));
        } else if (sigue != null) {
            parte.error(parte.linea("ir_a"), "la parte «" + nombre + "» tiene opciones: escribe «ir_a» en cada una");
        }
        parte.cerrar();
        return new Dialogo.Parte(nombre, List.copyOf(lineas), alEntrar, opciones);
    }

    private Dialogo.Linea linea(Nodo nodo) {
        if (nodo.esTexto()) {
            return new Dialogo.Linea(null, null, Condicion.SIEMPRE, List.of(revisar(nodo.texto().strip(), nodo.linea())), List.of());
        }
        Campos linea = campos.de(nodo);
        var lectura = new Lectura(linea, menciones);
        String quien = linea.tiene("quien") ? lectura.nombre("quien", Menciones.Tipo.NPC) : null;
        String como = linea.texto("como", null);
        if (quien != null && como != null) {
            linea.error(linea.linea("como"), "usa «quien» para un NPC o «como» para un nombre cualquiera, no los dos");
        }
        List<String> piezas = linea.tiene("piezas") ? lectura.unoDe("piezas", LectorDePiezas.MOMENTOS.keySet().stream().sorted().toList()) : List.of();
        if (!piezas.isEmpty() && (quien != null || como != null)) {
            linea.error(linea.linea("piezas"), "«piezas» es para lo que dice el NPC de esta charla, sin «quien» ni «como»");
        }
        var leida = new Dialogo.Linea(quien, como, lectura.condicion("si"), piezas.isEmpty() || linea.tiene("texto") ? frases(linea) : List.of(), piezas);
        linea.cerrar();
        return leida;
    }

    /** El campo «texto»: una frase, o varias para elegir una al azar. */
    private List<String> frases(Campos donde) {
        List<String> frases = donde.textos("texto");
        if (frases.isEmpty() || frases.stream().anyMatch(String::isBlank)) {
            donde.error(donde.linea("texto"), "falta «texto», lo que dice");
        }
        return frases.stream().map(frase -> revisar(frase, donde.linea("texto"))).toList();
    }

    private String revisar(String texto, int linea) {
        return Textos.revisar(texto, linea, campos, menciones, HUECOS);
    }

    private List<Dialogo.Entrada> alEntrar(Campos parte) {
        Nodo nodo = parte.nodo("al_entrar");
        if (nodo == null) {
            return List.of();
        }
        List<Dialogo.Entrada> entradas = new ArrayList<>();
        for (Nodo una : nodo.esLista() ? nodo.lista() : List.of(nodo)) {
            Campos entrada = campos.de(una);
            Limite limite = limite(entrada);
            Condicion si = new Lectura(entrada, menciones).condicion("si");
            List<Accion> hacer = acciones(entrada);
            if (hacer.isEmpty()) {
                entrada.error(una.linea(), "a «al_entrar» le falta «hacer», la lista de lo que pasa");
            } else if (hacer.stream().anyMatch(accion -> accion.pide() != null)) {
                entrada.aviso(una.linea(), "«quitar» va mejor en la opción que lleva a esta parte: ahí se bloquea si el "
                        + "jugador no lo tiene. Aquí, si no lo tiene, no pasa nada");
            }
            entrada.cerrar();
            entradas.add(new Dialogo.Entrada(limite.si(si), limite.hacer(hacer)));
        }
        return List.copyOf(entradas);
    }

    private List<Accion> acciones(Campos donde) {
        Nodo nodo = donde.nodo("hacer");
        return nodo == null ? List.of() : Acciones.leer(campos, nodo, menciones);
    }

    private List<Dialogo.Opcion> opciones(Campos parte) {
        Nodo nodo = parte.nodo("opciones");
        if (nodo == null) {
            return List.of();
        }
        if (!nodo.esLista()) {
            parte.error(nodo.linea(), "«opciones» es una lista, como «- {texto: \"Adiós.\", cerrar: sí}»");
            return List.of();
        }
        if (nodo.lista().size() > MAXIMO_DE_OPCIONES) {
            parte.error(nodo.linea(), "caben " + MAXIMO_DE_OPCIONES + " opciones y hay " + nodo.lista().size()
                    + ". Pon las demás en otra parte, con una opción que lleve a ella");
        }
        return nodo.lista().stream().map(una -> opcion(campos.de(una))).toList();
    }

    private Dialogo.Opcion opcion(Campos opcion) {
        String texto = revisar(opcion.textoObligatorio("texto"), opcion.linea("texto"));
        Limite limite = limite(opcion);
        Condicion si = limite.si(new Lectura(opcion, menciones).condicion("si"));
        String motivo = opcion.texto("motivo", null);
        if (motivo != null && si == Condicion.SIEMPRE) {
            opcion.aviso(opcion.linea("motivo"), "este «motivo» nunca se verá, porque la opción no tiene «si» ni «una_vez»");
        }
        List<Accion> hacer = limite.hacer(acciones(opcion));
        String irA = irA(opcion);
        if (opcion.siNo("cerrar", false) && irA != null) {
            opcion.error(opcion.linea("cerrar"), "usa «ir_a» o «cerrar», no los dos");
        }
        opcion.cerrar();
        return new Dialogo.Opcion(texto, si, motivo == null ? null : revisar(motivo, opcion.linea("motivo")), hacer, irA);
    }

    /** «una_vez: clave», y si acaso «cada: 1 dia». Es lo mismo que preguntar por la clave en «si» y anotarla en «hacer». */
    private record Limite(String clave, Espera cada) {
        Condicion si(Condicion otra) {
            if (clave == null) {
                return otra;
            }
            Condicion propia = Recuerda.quePuedaRepetirse(clave, cada);
            return otra == Condicion.SIEMPRE ? propia : new Todas(List.of(propia, otra));
        }

        List<Accion> hacer(List<Accion> otras) {
            if (clave == null) {
                return otras;
            }
            List<Accion> todas = new ArrayList<>(otras);
            // Se anota antes de dar nada: si algo falla a medias, no se puede repetir.
            todas.addFirst(new Anotar(clave, 1, false, false));
            return List.copyOf(todas);
        }
    }

    private Limite limite(Campos donde) {
        var lectura = new Lectura(donde, menciones);
        Espera cada = lectura.espera("cada");
        if (!donde.tiene("una_vez")) {
            if (cada != null) {
                donde.error(donde.linea("cada"), "a «cada» le falta «una_vez», el nombre con el que se recordará");
            }
            return new Limite(null, null);
        }
        return new Limite(lectura.clave("una_vez", Menciones.Tipo.ANOTA), cada);
    }

    private void revisarDestinos(Set<String> partes) {
        for (Destino destino : destinos) {
            if (!partes.contains(destino.parte()) && !destino.parte().equals(Dialogo.INICIO)) {
                campos.error(destino.linea(), "no existe la parte «" + destino.parte() + "»"
                        + Parecidos.pista(destino.parte(), partes));
            }
        }
    }

    private void revisarQueSeLlegue(Nodo nodo, List<Dialogo.Regla> entrada, Map<String, Dialogo.Parte> partes) {
        Set<String> vistas = new HashSet<>();
        Deque<String> porVer = new ArrayDeque<>();
        entrada.stream().map(Dialogo.Regla::irA).filter(partes::containsKey).forEach(porVer::add);
        if (partes.containsKey(Dialogo.OFENDIDO)) {
            // A esta lleva el juego, no una opción.
            porVer.add(Dialogo.OFENDIDO);
        }
        while (!porVer.isEmpty()) {
            String nombre = porVer.remove();
            if (vistas.add(nombre)) {
                partes.get(nombre).opciones().stream().map(Dialogo.Opcion::irA)
                        .filter(otra -> otra != null && partes.containsKey(otra)).forEach(porVer::add);
            }
        }
        for (String nombre : partes.keySet()) {
            if (!vistas.contains(nombre)) {
                campos.aviso(nodo.mapa().get(nombre).linea(), "nada lleva a la parte «" + nombre + "»");
            }
        }
    }
}

package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.casas.Casas;
import rebalia.mod.casas.Reparto;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.Injerto;
import rebalia.mod.dialogo.Repertorio;
import rebalia.mod.mente.Fe;
import rebalia.mod.mente.LectorDeCaracter;
import rebalia.mod.dinero.LectorDeTienda;
import rebalia.mod.dinero.Tienda;

/** Une a un NPC con lo que nombra de otros archivos: su agenda, sus lugares, su diálogo, sus repertorios y su tienda. */
final class Resolvedor {
    private static final Set<String> DE_SU_CASA = Set.of("casa", "cama", "mesa", "trabajo");

    private final Archivos.Npc npc;
    private final Catalogo catalogo;
    private final Caminos caminos;
    private final Map<String, Agenda> agendas;
    private final Map<String, Dia> dias;
    private final Map<String, Dialogo> dialogos;
    private final Map<String, Repertorio> repertorios;
    private final Map<String, Tienda> tiendas;
    private final Reglas reglas;
    private final List<Problema> problemas;
    private final Campos campos;
    private final LectorDeFicha.Leida leida;
    private final Set<String> mundos = new HashSet<>();
    /** Para decir una sola vez que un lugar no existe, aunque la agenda lo use muchas. */
    private final Set<String> yaAvisados = new HashSet<>();
    private boolean sirve = true;
    private Casas.Hogar hogar = Casas.Hogar.NINGUNO;

    Resolvedor(Archivos.Npc npc, Catalogo catalogo, Caminos caminos, Map<String, Agenda> agendas, Map<String, Dia> dias,
               Map<String, Dialogo> dialogos, Map<String, Repertorio> repertorios, Map<String, Tienda> tiendas, Reglas reglas,
               List<Problema> problemas) {
        this.npc = npc;
        this.catalogo = catalogo;
        this.caminos = caminos;
        this.agendas = agendas;
        this.dias = dias;
        this.dialogos = dialogos;
        this.repertorios = repertorios;
        this.tiendas = tiendas;
        this.reglas = reglas;
        this.problemas = problemas;
        // Sus errores propios ya se anotaron al leer el archivo.
        this.campos = new Campos(npc.archivo(), npc.raiz(), problema -> { });
        this.leida = new LectorDeFicha(campos, catalogo, npc.id()).leer(problema -> { });
    }

    private void error(int linea, String mensaje) {
        problemas.add(new Problema(npc.archivo(), linea, mensaje));
        sirve = false;
    }

    private void aviso(int linea, String mensaje) {
        problemas.add(new Problema(npc.archivo(), linea, mensaje, false));
    }

    Reparto.Vecino dondeVive() {
        return new Reparto.Vecino(npc.id(), npc.archivo(), leida.vive(), campos.linea("vive"), leida.trabaja(), campos.linea("trabaja"), leida.lugares(),
                leida.faena() != null ? leida.faena() : porSuRopa());
    }

    /** Devuelve null si algo no existe. */
    Ficha ficha(Casas casas) {
        hogar = casas.de(npc.id());
        Agenda agenda = leida.agendaPropia() != null ? leida.agendaPropia() : agendas.get(leida.agenda());
        if (agenda == null) {
            error(campos.linea("agenda"), "no existe la agenda «" + leida.agenda() + "»"
                    + Parecidos.pista(leida.agenda(), agendas.keySet()));
            return null;
        }
        if (agenda == leida.agendaPropia()) {
            revisarDias(npc.archivo(), agenda, dias.keySet(), agendas.keySet(), problemas);
        }
        var jornada = new Ficha.Jornada(null, agenda.variacion(), pasos(agenda.entradas()));
        List<Ficha.Jornada> otras = agenda.otrosDias().stream().map(otro -> otra(agenda, otro)).filter(una -> una != null).toList();
        if (mundos.size() > 1) {
            error(0, "su agenda usa lugares de dos mundos distintos");
        }
        if (!sirve || jornada.pasos().isEmpty()) {
            return null;
        }
        revisarRutas(Stream.concat(Stream.of(jornada), otras.stream()).flatMap(una -> una.pasos().stream())
                .flatMap(paso -> paso.puntos().stream()).distinct().toList());
        Dialogo dialogo = leida.dialogo() == null ? leida.dialogoPropio() : dialogos.get(leida.dialogo());
        if (dialogo == null && leida.dialogo() != null) {
            aviso(campos.linea("dialogo"), "no existe el diálogo «" + leida.dialogo() + "»"
                    + Parecidos.pista(leida.dialogo(), dialogos.keySet()) + ". Mientras tanto no contestará");
        }
        revisarAlma();
        return new Ficha(npc.id(), leida.nombre(), leida.titulo(), mundos.iterator().next(), leida.velocidad(),
                leida.mano(), leida.apariencia(), jornada, otras, conLaMente(dialogo), queDice(), tienda(),
                leida.vida(), leida.combate(), leida.alma());
    }

    /** Que lo que le importa y en lo que cree estén escritos en mente/. */
    private void revisarAlma() {
        var costumbres = reglas.costumbres();
        leida.alma().valores().keySet().stream().filter(uno -> !costumbres.valores().containsKey(uno)).forEach(uno ->
                aviso(campos.linea("valores"), LectorDeCaracter.revisar(uno, costumbres.valores().keySet())));
        String fe = leida.alma().fe();
        if (fe != null && !fe.equals(Fe.NINGUNA) && !costumbres.fes().containsKey(fe)) {
            aviso(campos.linea("fe"), "no existe la fe «" + fe + "»" + Parecidos.pista(fe, costumbres.fes().keySet())
                    + ". Se escriben en mente/fes.yml; «ninguna» es que no cree en nada");
        }
    }

    /** Quien tiene mente contesta aunque nadie le haya escrito un diálogo, y a quien ya tiene uno se le puede preguntar cómo está. */
    private Dialogo conLaMente(Dialogo suyo) {
        if (!leida.alma().tipo().tieneMente() || !leida.alma().platicar() || suyo == null && leida.dialogo() != null) {
            return suyo;
        }
        return suyo != null ? Injerto.en(suyo, reglas.dialogo()) : leida.tienda() == null ? reglas.dialogo() : null;
    }

    private String tienda() {
        String suya = leida.tienda();
        if (suya == null || suya.equals(LectorDeTienda.CAJERO) || tiendas.containsKey(suya)) {
            return suya;
        }
        aviso(campos.linea("tienda"), "no existe la tienda «" + suya + "»" + Parecidos.pista(suya, tiendas.keySet())
                + ". Se escriben en tiendas/. Mientras tanto no venderá nada");
        return null;
    }

    /** Lo que hace en un día especial, o null si no se puede. */
    private Ficha.Jornada otra(Agenda agenda, Agenda.OtroDia otro) {
        Dia dia = dias.get(otro.dia());
        Agenda suya = otro.otra() == null ? agenda : agendas.get(otro.otra());
        if (dia == null || suya == null) {
            return null;
        }
        List<Ficha.Paso> pasos = pasos(otro.otra() == null ? otro.horas() : suya.entradas());
        return pasos.isEmpty() ? null : new Ficha.Jornada(dia, suya.variacion(), pasos);
    }

    /** Lo que esa agenda nombra en «otros_dias» y no existe. Mientras tanto, esos días se hace lo de siempre. */
    static void revisarDias(String archivo, Agenda agenda, Set<String> dias, Set<String> agendas, List<Problema> problemas) {
        for (Agenda.OtroDia otro : agenda.otrosDias()) {
            if (!dias.contains(otro.dia())) {
                problemas.add(new Problema(archivo, otro.linea(), "no existe el día «" + otro.dia() + "»"
                        + Parecidos.pista(otro.dia(), dias) + ". Se escriben en dias/, un archivo por cada uno", false));
            } else if (otro.otra() != null && !agendas.contains(otro.otra())) {
                problemas.add(new Problema(archivo, otro.linea(), "no existe la agenda «" + otro.otra() + "»"
                        + Parecidos.pista(otro.otra(), agendas), false));
            }
        }
    }

    /** Con ropa subida al servidor, el oficio lo dicen sus etiquetas. */
    private Faena porSuRopa() {
        Apariencia suya = leida.apariencia();
        String parte = Prenda.esPropia(suya.piel()) ? suya.piel() : suya.ropa();
        Prenda prenda = Prenda.esPropia(parte) ? catalogo.propia(parte) : null;
        return prenda == null ? Faena.conRopa(parte) : Faena.conAlguna(prenda.etiquetas());
    }

    private List<Ficha.Paso> pasos(List<Agenda.Entrada> entradas) {
        List<Ficha.Paso> pasos = new ArrayList<>();
        Faena suya = leida.faena() != null ? leida.faena() : porSuRopa();
        if (leida.faena() == null && suya == Faena.MANOS && hogar.oficio() != null) {
            suya = Faena.delOficio(hogar.oficio());
        }
        for (Agenda.Entrada entrada : entradas) {
            List<String> puntos = entrada.lugares().stream().map(this::punto).filter(uno -> uno != null).toList();
            Faena faena = entrada.faena() != null ? entrada.faena() : suya;
            String mano = entrada.mano() != null ? entrada.mano()
                    : leida.mano() == null && entrada.actividad() == Actividad.TRABAJAR ? herramienta(faena) : leida.mano();
            pasos.add(new Ficha.Paso(entrada.hora(), entrada.actividad(), puntos, entrada.pausaMinima(), entrada.pausaMaxima(),
                    mano, faena, entrada.haciendo(), entrada.aunqueLlueva()));
        }
        return List.copyOf(pasos);
    }

    /** Quien vigila lleva su arma en la mano. */
    private String herramienta(Faena faena) {
        return faena == Faena.VIGILAR && leida.combate() != null ? leida.combate().arma() : faena.herramienta();
    }

    /** El punto del mapa al que se refiere la agenda, o null si no existe. */
    private String punto(String lugar) {
        String nombre = leida.lugares().getOrDefault(lugar, hogar.lugares().getOrDefault(lugar, lugar));
        Punto punto = caminos.punto(nombre);
        if (punto != null) {
            mundos.add(punto.mundo());
            return nombre;
        }
        sirve = false;
        if (yaAvisados.add(lugar)) {
            error(campos.linea("lugares"), leida.lugares().containsKey(lugar)
                    ? "«" + lugar + "» apunta a «" + nombre + "», que no existe" + Parecidos.pista(nombre, caminos.nombres())
                    : "su agenda usa «" + lugar + "» y no es un punto del mapa. Escribe «lugares: {" + lugar + ": nombre_del_punto}»"
                    + (DE_SU_CASA.contains(lugar) ? ", o en qué casa es: «" + (lugar.equals("trabajo") ? "trabaja" : "vive") + ": nombre_de_la_casa»" : ""));
        }
        return null;
    }

    private void revisarRutas(List<String> puntos) {
        String primero = puntos.getFirst();
        for (String punto : puntos) {
            if (caminos.ruta(primero, punto) == null) {
                aviso(0, "no hay camino marcado entre «" + primero + "» y «" + punto + "»: aparecerá allá sin caminar");
            }
        }
    }

    /** Lo suyo, lo de los repertorios que nombra, lo que dicen todos y lo que dice quien siente algo. */
    private List<Repertorio> queDice() {
        if (leida.repertorios().contains(Repertorio.NADA)) {
            return List.of();
        }
        Set<Repertorio> suyos = new LinkedHashSet<>();
        if (leida.frasesPropias() != null) {
            suyos.add(leida.frasesPropias());
        }
        for (String nombre : leida.repertorios()) {
            if (repertorios.containsKey(nombre)) {
                suyos.add(repertorios.get(nombre));
            } else {
                aviso(campos.linea("repertorio"), "no existe el repertorio «" + nombre + "»"
                        + Parecidos.pista(nombre, repertorios.keySet()));
            }
        }
        if (repertorios.containsKey(Repertorio.TODOS)) {
            suyos.add(repertorios.get(Repertorio.TODOS));
        }
        if (leida.alma().tipo().tieneMente()) {
            suyos.add(reglas.frases().repertorio());
        }
        return List.copyOf(suyos);
    }
}

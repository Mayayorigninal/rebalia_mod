package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import rebalia.mod.mente.Perfil;

/**
 * Una charla en marcha entre un jugador y un NPC. Lo que se elige se vuelve a comprobar aquí, así que da igual lo
 * que mande la computadora del jugador.
 */
public final class Conversacion {
    /** Nunca se repiten: una opción vieja del chat no puede contestar una pregunta nueva. */
    private static final AtomicInteger NUMEROS = new AtomicInteger();

    private static final String POR_HOY = "Hoy ya no te pueden pagar tanto. Vuelve mañana";

    /**
     * @param quien  id del NPC que lo dice, o null si es el de siempre
     * @param trozos de qué está hecho, para poder corregirlo
     * @param estaba cómo se sentía quien lo dice justo antes; ver {@link AlDecirlo}. Vacía si no tiene mente o si lo dice otra persona
     */
    public record Dicho(String quien, String como, String texto, List<Trozo> trozos, List<Perfil.Dato> estaba) {
        static final Dicho NADA = new Dicho(null, null, "…", List.of(), List.of());

        static Dicho de(String quien, String como, List<Trozo> trozos, List<Perfil.Dato> estaba) {
            return new Dicho(quien, como, Trozo.juntar(trozos), trozos, estaba);
        }

        public List<Parte> partes() {
            return trozos.isEmpty() ? List.of(Parte.dicho(texto)) : Trozo.partes(trozos);
        }
    }

    /**
     * @param opcion su lugar en la lista del archivo, que es lo que se manda al elegirla
     * @param texto  vacío si solo es para seguir
     * @param motivo por qué está bloqueada, o null
     * @param falta  lo que le falta entregar para elegirla, o null
     */
    public record Respuesta(int opcion, String texto, String motivo, Pedido falta) {
        public boolean estaBloqueada() {
            return motivo != null || falta != null;
        }
    }

    /**
     * Lo que se le muestra al jugador de una vez. Sin respuestas, es lo último.
     *
     * @param dichos   vacío si solo cambiaron las respuestas
     * @param acciones lo que además le puede hacer, como abrazarlo
     */
    public record Turno(int numero, List<Dicho> dichos, List<Respuesta> respuestas, List<Menu.Accion> acciones) {
    }

    private final Dialogo dialogo;
    private final Contexto contexto;
    private Dialogo.Parte parte;
    private Turno turno;
    private boolean dormido;

    public Conversacion(Dialogo dialogo, Contexto contexto) {
        this.dialogo = dialogo;
        this.contexto = contexto;
    }

    public Turno turno() {
        return turno;
    }

    /** @return lo primero que dice, o null si ahora no tiene nada que decir */
    public Turno empezar(boolean estaDormido) {
        dormido = estaDormido;
        turno = null;
        for (Dialogo.Regla regla : dialogo.entrada()) {
            if ((!dormido || regla.si().esParaDormidos()) && regla.si().seCumple(contexto)) {
                return irA(regla.irA());
            }
        }
        return null;
    }

    /** Va directo a esa parte, sin mirar «entrada». */
    public Turno irA(String nombre) {
        parte = dialogo.partes().get(nombre);
        if (parte == null) {
            // Es «inicio», y el lector ya revisó que ninguna regla de entrada lleve ahí.
            return empezar(dormido);
        }
        for (Dialogo.Entrada entrada : parte.alEntrar()) {
            if (entrada.si().seCumple(contexto) && Acciones.leFalta(entrada.hacer(), contexto) == null
                    && !Acciones.pasanDelTope(entrada.hacer(), contexto)) {
                Acciones.hacer(entrada.hacer(), contexto);
            }
        }
        List<Dicho> dichos = new ArrayList<>();
        List<Perfil.Dato> estaba = AlDecirlo.comoEsta(contexto.interior());
        // Se escogen todas antes de decir la primera: al contar el último chisme, «nada nuevo» también se cumpliría.
        for (Dialogo.Linea linea : parte.lineas().stream().filter(una -> una.si().seCumple(contexto)).toList()) {
            List<Trozo> frase = frase(linea);
            if (!frase.isEmpty()) {
                dichos.add(Dicho.de(linea.quien(), linea.como() == null ? null : Textos.llenar(linea.como(), contexto), frase,
                        linea.quien() == null && linea.como() == null ? estaba : List.of()));
            }
        }
        if (dichos.isEmpty()) {
            dichos.add(Dicho.NADA);
        }
        if (contexto.hablando() != null) {
            contexto.hablando().hablaron();
        }
        turno = turno(dichos, respuestas());
        return turno;
    }

    private Turno turno(List<Dicho> dichos, List<Respuesta> respuestas) {
        // Si ya no hay nada que contestar la charla terminó, y a un dormido no se le cuentan chistes.
        return new Turno(NUMEROS.incrementAndGet(), dichos, respuestas, respuestas.isEmpty() || dormido ? List.of() : Menu.de(contexto));
    }

    /** Lo que dice esa línea, o vacía si no tiene nada que decir. */
    private List<Trozo> frase(Dialogo.Linea linea) {
        Origen origen = Origen.de(dialogo.archivo());
        if (!linea.piezas().isEmpty() && contexto.hablando() != null) {
            List<Trozo> armada = contexto.hablando().trozos(linea.piezas(), linea.alternativas().stream()
                    .map(una -> new Piezas.Opcion(origen, una, linea.si().peso(), false, linea.si(), 0)).toList());
            if (!armada.isEmpty()) {
                return armada;
            }
        }
        if (linea.alternativas().isEmpty()) {
            return List.of();
        }
        List<String> buenas = contexto.correcciones().sinLasQueNoGustan(linea.alternativas(), una -> contexto.correcciones().noGusta(origen, una));
        return List.of(contexto.correcciones().trozo(origen, buenas.get(contexto.azar(buenas.size())), contexto));
    }

    /**
     * Contesta con esa opción.
     *
     * @return lo que sigue; el mismo turno si esa opción ya no vale; o null si la charla terminó
     */
    public Turno elegir(int numero, int opcion) {
        if (turno != null && turno.numero() == numero && turno.acciones().stream().anyMatch(una -> una.numero() == opcion)) {
            Dicho contesta = Menu.hacer(opcion, contexto);
            turno = turno(contesta == null ? List.of() : List.of(contesta), respuestas());
            return turno;
        }
        if (turno == null || turno.numero() != numero || turno.respuestas().stream().noneMatch(r -> r.opcion() == opcion)) {
            return turno;
        }
        List<Respuesta> ahora = respuestas();
        if (ahora.stream().noneMatch(respuesta -> respuesta.opcion() == opcion && !respuesta.estaBloqueada())) {
            // Algo cambió desde que la vio: ya no tiene el objeto, o pasó la hora.
            if (!ahora.equals(turno.respuestas())) {
                turno = turno(List.of(), ahora);
            }
            return turno;
        }
        Dialogo.Opcion elegida = parte.opciones().get(opcion);
        Acciones.hacer(elegida.hacer(), contexto);
        if (elegida.irA() == null) {
            turno = null;
            return null;
        }
        return irA(elegida.irA());
    }

    private List<Respuesta> respuestas() {
        List<Respuesta> respuestas = new ArrayList<>();
        for (int i = 0; i < parte.opciones().size(); i++) {
            Dialogo.Opcion opcion = parte.opciones().get(i);
            boolean puede = opcion.si().seCumple(contexto);
            if (puede || opcion.motivo() != null) {
                String motivo = !puede ? Textos.llenar(opcion.motivo(), contexto)
                        : Acciones.pasanDelTope(opcion.hacer(), contexto) ? POR_HOY : null;
                respuestas.add(new Respuesta(i, Textos.llenar(opcion.texto(), contexto), motivo,
                        puede ? Acciones.leFalta(opcion.hacer(), contexto) : null));
            }
        }
        return List.copyOf(respuestas);
    }
}

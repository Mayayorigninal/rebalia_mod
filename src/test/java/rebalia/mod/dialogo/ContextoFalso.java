package rebalia.mod.dialogo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Faena;
import rebalia.mod.datos.Reglas;
import rebalia.mod.mente.Interior;

/** Un jugador, un NPC y un mundo de mentiras: lo que se ponga en sus campos es lo que hay. */
final class ContextoFalso implements Contexto {
    final Memoria memoria = new Memoria();
    final Memoria deTodos = new Memoria();
    final Map<String, Integer> mochila = new HashMap<>();
    final List<String> hechos = new ArrayList<>();
    Instante ahora = new Instante(1000, 1000, 0);
    Actividad haciendo = Actividad.TRABAJAR;
    String clima = "despejado";
    String cerca = "";
    String mano = "";
    String muerto = "";
    String dia = "";
    int nivel;
    int azar;
    Interior interior;
    Hablando hablando;
    Correcciones correcciones = Correcciones.NINGUNA;
    int mirones;
    long monedas;
    long porPagarle = Long.MAX_VALUE;

    @Override
    public String jugador() {
        return "Ana";
    }

    @Override
    public String jugadorEnComandos() {
        return "Ana";
    }

    @Override
    public String npc() {
        return "marta";
    }

    @Override
    public String nombreDelNpc() {
        return "Marta Olmo";
    }

    @Override
    public Memoria memoria() {
        return memoria;
    }

    @Override
    public Memoria memoriaDeTodos() {
        return deTodos;
    }

    @Override
    public Instante ahora() {
        return ahora;
    }

    @Override
    public Interior interior() {
        return interior;
    }

    @Override
    public Hablando hablando() {
        if (interior == null) {
            return null;
        }
        if (hablando == null || hablando.interior() != interior) {
            nuevaCharla();
        }
        return hablando;
    }

    /** Lo que ya se dijeron queda en su mente; lo que estaban hablando, no. */
    void nuevaCharla() {
        hablando = new Hablando(interior, Reglas.delMod().piezas(), this);
    }

    @Override
    public boolean platica() {
        return true;
    }

    @Override
    public Faena faena() {
        return Faena.AMASAR;
    }

    @Override
    public int mirones() {
        return mirones;
    }

    @Override
    public void regalar() {
        hechos.add("regalar " + mano);
    }

    @Override
    public Correcciones correcciones() {
        return correcciones;
    }

    @Override
    public int azar(int cuantos) {
        return azar % cuantos;
    }

    @Override
    public int cuantos(String objeto) {
        return mochila.getOrDefault(objeto, 0);
    }

    @Override
    public boolean llevaEnLaMano(String objeto) {
        return mano.equals(objeto);
    }

    @Override
    public boolean murio(String cual) {
        return muerto.equals(cual);
    }

    @Override
    public void atacar() {
        hechos.add("atacar");
    }

    @Override
    public Pedido leFalta(List<Pedido> pedidos) {
        Map<String, Integer> quedan = new HashMap<>(mochila);
        for (Pedido pedido : pedidos) {
            if (quedan.merge(pedido.objeto(), -pedido.cantidad(), Integer::sum) < 0) {
                return pedido;
            }
        }
        return null;
    }

    @Override
    public long monedas() {
        return monedas;
    }

    @Override
    public long quedaPorPagarle() {
        return porPagarle;
    }

    @Override
    public String clima() {
        return clima;
    }

    @Override
    public boolean esDia(String cual) {
        return dia.equals(cual);
    }

    @Override
    public boolean estaCerca(String punto, double bloques) {
        return cerca.equals(punto);
    }

    @Override
    public Actividad haciendo() {
        return haciendo;
    }

    @Override
    public int nivel() {
        return nivel;
    }

    @Override
    public String equipo() {
        return null;
    }

    @Override
    public boolean tieneEtiqueta(String etiqueta) {
        return false;
    }

    @Override
    public int puntos(String marcador) {
        return 0;
    }

    @Override
    public boolean tieneLogro(String logro) {
        return false;
    }

    @Override
    public void dar(String objeto, int cantidad) {
        mochila.merge(objeto, cantidad, Integer::sum);
    }

    @Override
    public void quitar(String objeto, int cantidad) {
        mochila.merge(objeto, -cantidad, Integer::sum);
    }

    @Override
    public void cobrar(long cantidad) {
        monedas -= cantidad;
    }

    @Override
    public void pagar(long cantidad, boolean cuentaParaElTope) {
        monedas += cantidad;
        if (cuentaParaElTope) {
            porPagarle -= cantidad;
        }
    }

    @Override
    public void abrir(String cual) {
        hechos.add("abrir " + cual);
    }

    @Override
    public void sonar(String sonido, double volumen, double tono) {
        hechos.add("sonido " + sonido);
    }

    @Override
    public void comando(String comando) {
        hechos.add(comando);
    }

    @Override
    public void enviarCarta(String carta, int dias) {
        hechos.add("carta " + carta + " en " + dias);
    }

    @Override
    public void ocurrio(String que) {
        hechos.add("ocurrió: " + que);
    }

    @Override
    public void cambioDeMision(String mision, Misiones.Estado antes, Misiones.Estado ahora) {
        hechos.add(mision + " " + ahora.nombre());
    }
}

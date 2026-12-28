package rebalia.mod.dialogo;

import java.util.List;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Faena;
import rebalia.mod.mente.Interior;

/** Lo que las condiciones y las acciones pueden ver y hacer. En las pruebas es uno de mentiras. */
public interface Contexto {
    /** El nombre del jugador. */
    String jugador();

    /** Su nombre o, si lleva signos que un comando entendería como otra cosa, su UUID. */
    String jugadorEnComandos();

    /** El id del NPC con el que habla. */
    String npc();

    String nombreDelNpc();

    /** Lo que se recuerda de este jugador. */
    Memoria memoria();

    /** Lo que se recuerda igual para todos los jugadores. */
    Memoria memoriaDeTodos();

    Instante ahora();

    /** Lo que el NPC siente y piensa del jugador, o null si no tiene mente. */
    Interior interior();

    /** Lo que se está hablando, o null si no tiene mente. Es el mismo durante toda la charla. */
    Hablando hablando();

    /** Si se le puede preguntar cómo está y hacer lo del menú. */
    boolean platica();

    /** En qué trabaja hoy, o null. */
    Faena faena();

    /** Cuántos están viendo lo que pasa. */
    int mirones();

    /** Lo que vale ese campo en la plática, como «amigo» en «trato». Null si no viene al caso. */
    default String deLaPlatica(String campo) {
        return hablando() == null ? null : hablando().campo(campo);
    }

    /** Las frases que alguien corrigió desde el juego. */
    default Correcciones correcciones() {
        return Correcciones.NINGUNA;
    }

    /** Un número al azar desde 0 hasta uno menos que ese. */
    int azar(int cuantos);

    // ---- Lo que se puede preguntar ----

    /** Cuántos lleva de ese objeto o de esa «#etiqueta». */
    int cuantos(String objeto);

    /** Si trae en la mano ese objeto, uno de esa «#etiqueta» o «algo», lo que sea. */
    boolean llevaEnLaMano(String objeto);

    /** El primer pedido que no puede entregar, contando que los anteriores ya los entregó. Null si le alcanza. */
    Pedido leFalta(List<Pedido> pedidos);

    /** Cuánto dinero tiene, entre lo que lleva encima y su cuenta. */
    long monedas();

    /** Cuánto le puede pagar hoy este NPC sin pasarse de los topes. */
    long quedaPorPagarle();

    /** «despejado», «lluvia» o «tormenta». */
    String clima();

    /** Si hoy es ese tipo de día para el NPC. */
    boolean esDia(String dia);

    boolean estaCerca(String punto, double bloques);

    Actividad haciendo();

    /** Si ese NPC murió y nadie ha llegado a ocupar su lugar. */
    boolean murio(String npc);

    int nivel();

    /** El equipo de Minecraft del jugador, o null. */
    String equipo();

    boolean tieneEtiqueta(String etiqueta);

    /** Sus puntos en ese marcador; 0 si no tiene. */
    int puntos(String marcador);

    boolean tieneLogro(String logro);

    // ---- Lo que se puede hacer ----

    void dar(String objeto, int cantidad);

    void quitar(String objeto, int cantidad);

    /** Le da al NPC uno de lo que trae en la mano. */
    void regalar();

    /** Ya se comprobó que le alcanza. */
    void cobrar(long cantidad);

    void pagar(long cantidad, boolean cuentaParaElTope);

    /** Una tienda, o el cajero. */
    void abrir(String cual);

    void sonar(String sonido, double volumen, double tono);

    void comando(String comando);

    /** El NPC se vuelve su enemigo. */
    void atacar();

    /** Una de cartas/, que tarda esos días del juego en llegar. */
    void enviarCarta(String carta, int dias);

    /** Pasó de verdad entre el jugador y ese NPC, y se le enseña aparte de lo que dicen. */
    void ocurrio(String que);

    /** Ya quedó anotado en su memoria. Falta avisarle a FTB Quests, si está. */
    void cambioDeMision(String mision, Misiones.Estado antes, Misiones.Estado ahora);
}

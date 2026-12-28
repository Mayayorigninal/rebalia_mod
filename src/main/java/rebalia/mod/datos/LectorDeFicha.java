package rebalia.mod.datos;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import rebalia.mod.apariencia.Apariencia;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.apariencia.LectorDeApariencia;
import rebalia.mod.dialogo.Dialogo;
import rebalia.mod.dialogo.LectorDeDialogo;
import rebalia.mod.dialogo.LectorDeRepertorio;
import rebalia.mod.dialogo.Repertorio;
import rebalia.mod.mente.Alma;

/** Lee los campos de un archivo de npcs/. */
final class LectorDeFicha {
    /** Unos 2.6 bloques por segundo, un paso tranquilo. Un jugador camina a 4.3. */
    static final double VELOCIDAD = 0.13;

    /**
     * @param agendaPropia  la agenda escrita dentro del mismo archivo, o null si solo dice un nombre
     * @param faena         cómo trabaja, o null para que lo diga su ropa
     * @param dialogo       el nombre de un archivo de dialogos/, o null
     * @param dialogoPropio el diálogo escrito dentro del mismo archivo, o null
     * @param repertorios   nombres de archivos de repertorios/
     * @param frasesPropias lo que dice sin que le hablen, si está en el mismo archivo, o null
     * @param tienda        el nombre de un archivo de tiendas/, «cajero», o null
     * @param combate       cómo pelea, o null
     * @param vive          el id de su casa, o null
     * @param trabaja       el id de donde trabaja, o null
     * @param alma          qué tanta mente tiene y cómo es
     */
    record Leida(String nombre, String titulo, String agenda, Agenda agendaPropia, Map<String, String> lugares,
                 String mano, Faena faena, double velocidad, Apariencia apariencia, String dialogo, Dialogo dialogoPropio,
                 List<String> repertorios, Repertorio frasesPropias, String tienda, Vida vida, Combate combate, Alma alma, String vive, String trabaja) {
    }

    private final Campos campos;
    private final Catalogo catalogo;
    private final String id;

    LectorDeFicha(Campos campos, Catalogo catalogo, String id) {
        this.campos = campos;
        this.catalogo = catalogo;
        this.id = id;
    }

    Leida leer(Consumer<Problema> problemas) {
        campos.nodo("id");
        String nombre = campos.textoObligatorio("nombre");
        String titulo = campos.texto("titulo", "");
        String agenda = "";
        Agenda propia = null;
        Nodo nodoAgenda = campos.nodo("agenda");
        if (nodoAgenda != null && !nodoAgenda.esTexto()) {
            propia = LectorDeAgenda.leer(campos.archivo(), id, nodoAgenda, problemas);
        } else {
            agenda = campos.textoObligatorio("agenda");
        }
        Map<String, String> lugares = new LinkedHashMap<>();
        Campos apodos = campos.dentro("lugares");
        if (apodos != null) {
            for (String apodo : List.copyOf(apodos.nombres())) {
                lugares.put(apodo, apodos.texto(apodo, ""));
            }
        }
        String vive = campos.texto("vive", null);
        String trabaja = campos.texto("trabaja", null);
        String mano = campos.texto("mano", null);
        Faena faena = LectorDeAgenda.faena(campos);
        Campos apariencia = campos.dentro("apariencia");
        if (apariencia == null) {
            apariencia = new Campos(campos.archivo(), new Nodo(Map.of(), campos.linea()), problemas);
        }
        Apariencia vista = LectorDeApariencia.leer(catalogo, apariencia, id, agenda);
        // Cada quien camina un poco distinto, para que dos vecinos no vayan siempre pegados.
        double propiaVelocidad = VELOCIDAD * vista.andar().rapidez * (0.92 + Semilla.azar(id, 3).nextDouble() * 0.16);
        double velocidad = campos.numero("velocidad", propiaVelocidad, 0.03, 0.5);
        Nodo nodoDialogo = campos.nodo("dialogo");
        String dialogo = nodoDialogo != null && nodoDialogo.esTexto() ? campos.texto("dialogo", "") : null;
        Dialogo dialogoPropio = nodoDialogo != null && dialogo == null ? LectorDeDialogo.leer(id, campos) : null;
        if (dialogoPropio == null) {
            avisarDondeVan("mostrar", dialogo);
            avisarDondeVan("entrada", dialogo);
        }
        List<String> repertorios = campos.textos("repertorio");
        Repertorio frasesPropias = LectorDeRepertorio.leer(id, campos);
        String tienda = campos.texto("tienda", null);
        Vida vida = Vida.leer(campos);
        Combate combate = LectorDeCombate.leer(campos);
        Alma alma = Alma.leer(campos);
        campos.cerrar();
        return new Leida(nombre, titulo, agenda, propia, Map.copyOf(lugares), mano, faena, velocidad, vista, dialogo,
                dialogoPropio, repertorios, frasesPropias, tienda, vida, combate, alma, vive, trabaja);
    }

    /** Esos campos acompañan a las partes del diálogo, que no están en este archivo. */
    private void avisarDondeVan(String campo, String dialogo) {
        if (campos.tiene(campo)) {
            campos.error(campos.linea(campo), dialogo == null ? "a «" + campo + "» le falta «dialogo», con lo que dice"
                    : "«" + campo + "» va en dialogos/" + dialogo + ".yml, junto a lo que dice");
        }
    }
}

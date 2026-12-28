package rebalia.mod.cliente.editor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Reglas;
import rebalia.mod.dialogo.condiciones.DeLaPlatica;
import rebalia.mod.dialogo.condiciones.Siente;
import rebalia.mod.mente.Aprecio;
import rebalia.mod.mente.Interior;
import rebalia.mod.mente.Rasgo;
import rebalia.mod.mente.Respuesta;

/**
 * Cómo se enseña una condición o una acción con campos en vez de texto. Si una nueva no se anota aquí, sale como se
 * escribe en el archivo.
 *
 * @param clave   el campo que la distingue, como «tiene»
 * @param nombre  cómo se lee
 * @param inicial lo que se escribe al agregarla
 * @param datos   el primero es el principal
 */
record Forma(String clave, String nombre, String inicial, List<Dato> datos) {
    enum Tipo { TEXTO, OBJETO, SONIDO, PUNTO, DIA, TIENDA, CARTA, NPC, FE, ENTRE }

    /** @param valores lo que se puede escoger, si es ENTRE */
    record Dato(String clave, String nombre, Tipo tipo, String pista, List<String> valores) {
    }

    private static final Dato CANTIDAD = texto("cantidad", "Cantidad", "1");
    private static final Dato PARA = new Dato("para", "De quién", Tipo.ENTRE, "de cada jugador", List.of("todos"));
    private static final Dato MINIMO = texto("minimo", "Mínimo", "5");
    private static final Dato MAXIMO = texto("maximo", "Máximo", "10");

    static final List<Forma> CONDICIONES = construirCondiciones();

    private static List<Forma> construirCondiciones() {
        List<Forma> lista = new ArrayList<>(List.of(
                de("recuerda", "Se anotó", "{recuerda: clave}", texto("recuerda", "", "clave"), texto("hace", "Hace", "2 dias"), MINIMO,
                        MAXIMO, PARA),
                de("mision", "Tiene la misión", "{mision: clave}", texto("mision", "", "clave"),
                        new Dato("estado", "Está", Tipo.ENTRE, "activa", List.of("sin_empezar", "completada")), texto("hace", "Hace", "1 dia")),
                de("tiene", "Lleva encima", "{tiene: minecraft:bread}", dato("tiene", Tipo.OBJETO), CANTIDAD),
                de("en_la_mano", "Trae en la mano", "{en_la_mano: \"#minecraft:swords\"}", dato("en_la_mano", Tipo.OBJETO)),
                de("monedas", "Tiene monedas", "{monedas: 50}", texto("monedas", "", "50")),
                de("hora", "Es la hora", "{hora: 6:00-12:00}", texto("hora", "", "6:00-12:00")),
                de("dia", "Hoy es día de", "{dia: mercado}", dato("dia", Tipo.DIA)),
                de("clima", "El clima es", "{clima: lluvia}", entre("clima", "despejado", "lluvia", "tormenta")),
                de("zona", "Está cerca de", "{zona: plaza}", dato("zona", Tipo.PUNTO), texto("radio", "Bloques", "8")),
                de("haciendo", "El NPC está", "{haciendo: trabajar}", entre("haciendo", Actividad.nombres().toArray(String[]::new))),
                de("siente", "El NPC siente", "{siente: algo}", entre("siente", Siente.valores())),
                de("aprecio", "Le tiene", "{aprecio: amistad}", entre("aprecio", Aprecio.nombres()), new Dato("por", "A", Tipo.NPC, "", List.of())),
                de("caracter", "Es de carácter", "{caracter: sociable}", entre("caracter", Rasgo.nombres()),
                        new Dato("cuanto", "Cuánto", Tipo.ENTRE, "mucho", List.of("poco"))),
                de("vivio", "Le pasó", "{vivio: regalo}", entre("vivio", sucesos()),
                        new Dato("quien", "Por", Tipo.ENTRE, "cualquiera", List.of("jugador"))),
                de("sabe", "Se enteró de", "{sabe: golpe}", entre("sabe", sucesos())),
                de("puede_contar", "Puede contar", "{puede_contar: causa}", entre("puede_contar", Interior.TEMAS)),
                de("murio", "Murió", "{murio: nadie}", dato("murio", Tipo.NPC)),
                de("nivel", "Nivel mínimo", "{nivel: 10}", texto("nivel", "", "10")),
                de("logro", "Tiene el logro", "{logro: minecraft:story/mine_diamond}", texto("logro", "", "minecraft:story/mine_diamond")),
                de("etiqueta", "Tiene la etiqueta", "{etiqueta: vip}", texto("etiqueta", "", "vip")),
                de("equipo", "Es del equipo", "{equipo: rojo}", texto("equipo", "", "rojo")),
                de("marcador", "Sus puntos de", "{marcador: puntos, minimo: 5}", texto("marcador", "", "puntos"), MINIMO, MAXIMO)));
        for (String campo : DeLaPlatica.campos()) {
            List<String> validos = DeLaPlatica.validos(campo);
            String nombre = nombreDeLaPlatica(campo);
            if (!validos.isEmpty()) {
                lista.add(de(campo, nombre, "{" + campo + ": " + validos.getFirst() + "}", entre(campo, validos)));
            } else if (campo.equals("fe")) {
                lista.add(de(campo, nombre, "{fe: lampara}", dato(campo, Tipo.FE)));
            } else if (campo.equals("suceso")) {
                lista.add(de(campo, nombre, "{suceso: golpe}", entre(campo, sucesos())));
            } else {
                lista.add(de(campo, nombre, "{" + campo + ": platicar}", texto(campo, "", "platicar")));
            }
        }
        return List.copyOf(lista);
    }

    private static String nombreDeLaPlatica(String campo) {
        return switch (campo) {
            case "a" -> "Contesta a";
            case "animo" -> "Su ánimo es";
            case "ayer" -> "Pasó ayer";
            case "cree" -> "Es creyente";
            case "devocion" -> "Su devoción es";
            case "emo" -> "Siente ahora";
            case "emo2" -> "También siente";
            case "faena" -> "Su oficio es";
            case "fe" -> "Cree en";
            case "fin" -> "Cómo lo tomó";
            case "fue" -> "Lo que pasó fue";
            case "grado" -> "Grado del chisme";
            case "habla_con" -> "Habla con su";
            case "idea" -> "Piensa de ti";
            case "le_cae" -> "Le caes";
            case "otra_vez" -> "Insiste otra vez";
            case "rel" -> "Su relación es";
            case "rol" -> "Su papel fue";
            case "soy" -> "Para su hijo es";
            case "suceso" -> "Del suceso";
            case "tema" -> "El tema es";
            case "trato" -> "El trato es";
            case "via" -> "Lo sabe por";
            case "voz" -> "Habla con voz";
            default -> "En la plática: " + campo;
        };
    }

    static final List<Forma> ACCIONES = List.of(
            de("dar", "Dar", "{dar: minecraft:bread}", dato("dar", Tipo.OBJETO), CANTIDAD),
            de("quitar", "Quitar", "{quitar: minecraft:wheat}", dato("quitar", Tipo.OBJETO), CANTIDAD),
            de("cobrar", "Cobrar", "{cobrar: 10}", texto("cobrar", "", "10")),
            de("pagar", "Pagar", "{pagar: 10}", texto("pagar", "", "10"),
                    new Dato("sin_tope", "Tope", Tipo.ENTRE, "cuenta para lo del día", List.of("sí"))),
            de("abrir", "Abrir", "{abrir: tienda}", dato("abrir", Tipo.TIENDA)),
            de("iniciar_mision", "Dar misión", "{iniciar_mision: clave}", texto("iniciar_mision", "", "clave")),
            de("completar_mision", "Completar misión", "{completar_mision: clave}", texto("completar_mision", "", "clave")),
            de("reiniciar_mision", "Quitar misión", "{reiniciar_mision: clave}", texto("reiniciar_mision", "", "clave")),
            de("enviar_carta", "Mandar carta", "{enviar_carta: gracias}", dato("enviar_carta", Tipo.CARTA), texto("en_dias", "En días", "0")),
            de("anotar", "Recordar", "{anotar: clave}", texto("anotar", "", "clave"), texto("valor", "Valor", "1"),
                    texto("sumar", "Sumar", "1"), PARA),
            de("olvidar", "Olvidar", "{olvidar: clave}", texto("olvidar", "", "clave"), PARA),
            de("atacar", "Atacar al jugador", "{atacar: sí}", entre("atacar", "sí")),
            de("sentir", "Que sienta", "{sentir: ayuda}", entre("sentir", sucesos())),
            de("responder", "Contestar al asunto", "{responder: disculpa}", entre("responder", Respuesta.nombres())),
            de("regalar", "Aceptar lo que trae en la mano", "{regalar: sí}", entre("regalar", List.of("sí"))),
            de("sonido", "Sonar", "{sonido: minecraft:block.bell.use}", dato("sonido", Tipo.SONIDO), texto("volumen", "Volumen", "1"),
                    texto("tono", "Tono", "1")),
            de("comando", "Comando", "{comando: \"effect give {jugador} minecraft:speed 30\"}",
                    texto("comando", "", "effect give {jugador} minecraft:speed 30")));

    private static Forma de(String clave, String nombre, String inicial, Dato... datos) {
        return new Forma(clave, nombre, inicial, Arrays.asList(datos));
    }

    private static Dato texto(String clave, String nombre, String pista) {
        return new Dato(clave, nombre, Tipo.TEXTO, pista, List.of());
    }

    private static Dato dato(String clave, Tipo tipo) {
        return new Dato(clave, "", tipo, "", List.of());
    }

    /** Los que trae el mod. Uno propio del servidor se escribe en la pestaña del texto. */
    private static List<String> sucesos() {
        return Reglas.delMod().hechos().keySet().stream().sorted().toList();
    }

    private static Dato entre(String clave, List<String> valores) {
        return new Dato(clave, "", Tipo.ENTRE, "", valores);
    }

    private static Dato entre(String clave, String... valores) {
        return new Dato(clave, "", Tipo.ENTRE, "", List.of(valores));
    }
}

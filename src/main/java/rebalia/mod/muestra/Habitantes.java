package rebalia.mod.muestra;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Inventa a la gente del pueblo de muestra: nombre, casa, oficio y horario de cada quien. */
final class Habitantes {
    private static final String[] MUJERES = {"Alba", "Berta", "Clara", "Delia", "Elvira", "Flora", "Greta", "Hilda",
        "Irene", "Julia", "Leonor", "Marta", "Nadia", "Olga", "Petra", "Rosa", "Sonia", "Tilda", "Vera", "Zoe"};
    private static final String[] HOMBRES = {"Aldo", "Bruno", "Ciro", "Dante", "Elio", "Fabio", "Gil", "Hugo",
        "Iker", "Jacobo", "Lino", "Mario", "Nilo", "Omar", "Paco", "Raul", "Saul", "Tito", "Ulises", "Yago"};
    private static final String[] APELLIDOS = {"Arroyo", "Bosque", "Campos", "Duna", "Espino", "Fuentes", "Granado",
        "Hierro", "Laguna", "Molino", "Naranjo", "Olmo", "Prado", "Robles", "Sierra", "Torres", "Valle", "Zarza"};

    /** Cómo se viste cada oficio, qué lleva siempre en la mano y cómo trabaja, si no lo dice su ropa. */
    private record Oficio(String titulo, String ropa, String mano, String faena) {
        private Oficio(String titulo, String ropa) {
            this(titulo, ropa, null, null);
        }
    }

    private static final Map<String, Oficio> OFICIOS = Map.ofEntries(
            Map.entry("panadero", new Oficio("Panadero", "panadero")),
            Map.entry("herrero", new Oficio("Herrero", "herrero")),
            Map.entry("carpintero", new Oficio("Carpintero", "albanil")),
            Map.entry("granjero", new Oficio("Granjero", "granjero")),
            Map.entry("pescador", new Oficio("Pescador", "pescador")),
            Map.entry("pastor", new Oficio("Pastor", "pastor", "shears", null)),
            Map.entry("comerciante", new Oficio("Comerciante", "carnicero", null, "atender")),
            Map.entry("tabernero", new Oficio("Tabernero", "ocioso", null, "mezclar")),
            Map.entry("bibliotecario", new Oficio("Bibliotecario", "bibliotecario")),
            Map.entry("clerigo", new Oficio("Clérigo", "clerigo")),
            Map.entry("armero", new Oficio("Armero", "armero")));

    /** Los de assets/rebalia_mod/muestra/dialogos/. Un oficio que no está aquí usa «vecino». */
    private static final List<String> DIALOGOS =
            List.of("panadero", "guardia", "tabernero", "comerciante", "nino", "vecino");

    /** Los de assets/rebalia_mod/muestra/repertorios/. */
    private static final List<String> REPERTORIOS =
            List.of("pueblo", "panadero", "guardia", "tabernero", "comerciante", "campo", "nino");
    private static final List<String> DEL_CAMPO = List.of("granjero", "pastor");

    private final Pueblo.Lugares lugares;
    private final Random azar = new Random(11);
    private final Map<String, String> archivos = new LinkedHashMap<>();
    /** El primero que haya, para la escena de la taberna. */
    private String panadero;

    Habitantes(Pueblo.Lugares lugares) {
        this.lugares = lugares;
    }

    /** Los archivos de agendas/, dias/, dialogos/, repertorios/ y npcs/, con su ruta y su contenido. */
    Map<String, String> archivos(int cantidad) {
        agendas();
        List<Pueblo.Trabajo> vacantes = new ArrayList<>();
        // Uno de cada lugar por vuelta, para que con poca gente haya de todo.
        for (int vuelta = 0; vuelta < 3; vuelta++) {
            for (Pueblo.Trabajo trabajo : lugares.trabajos) {
                if (vuelta < trabajo.cupo()) {
                    vacantes.add(trabajo);
                }
            }
        }
        for (int i = 0; i < cantidad; i++) {
            String casa = lugares.casas.get(i / 4 % lugares.casas.size());
            String cuarto = i % 4 < 2 ? "1" : "2";
            habitante(i, casa + "_mesa_" + cuarto, casa + "_cama_" + cuarto,
                    i % 10 < 7 && !vacantes.isEmpty() ? vacantes.removeFirst() : null);
        }
        copiar("dialogos", DIALOGOS);
        copiar("repertorios", REPERTORIOS);
        return archivos;
    }

    /** Copia los de ejemplo, que están escritos en los recursos del mod. */
    private void copiar(String carpeta, List<String> cuales) {
        for (String cual : cuales) {
            String ejemplo = "/assets/rebalia_mod/muestra/" + carpeta + "/" + cual + ".yml";
            try (InputStream texto = Habitantes.class.getResourceAsStream(ejemplo)) {
                // En un pueblo con muy poca gente no hay panadero, y su papel lo dice una voz.
                archivos.put(carpeta + "/prueba_" + cual + ".yml", new String(texto.readAllBytes(), StandardCharsets.UTF_8)
                        .replace("quien: PANADERO", panadero == null ? "como: Alguien" : "quien: " + panadero));
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        }
    }

    private void habitante(int numero, String mesa, String cama, Pueblo.Trabajo trabajo) {
        String id = "prueba_%03d".formatted(numero + 1);
        boolean mujer = numero % 2 == 0;
        // Dos de cada cuatro comparten apellido, como si fueran familia.
        String apellido = APELLIDOS[numero / 2 % APELLIDOS.length];
        String nombre = uno(mujer ? MUJERES : HOMBRES) + " " + apellido;
        String agenda = trabajo != null ? "prueba_oficio" : switch (numero % 10) {
            case 7 -> "prueba_nino";
            case 8 -> numero % 20 == 8 ? "prueba_guardia" : "prueba_ronda_nocturna";
            default -> "prueba_paseante";
        };
        Oficio oficio = trabajo != null ? OFICIOS.get(trabajo.oficio())
                : agenda.equals("prueba_nino") ? new Oficio("", "nino")
                : agenda.equals("prueba_paseante") ? new Oficio("", "civil")
                : new Oficio("Guardia", "guardia", "iron_sword", null);
        String dialogo = trabajo != null ? trabajo.oficio() : agenda.equals("prueba_nino") ? "nino"
                : agenda.equals("prueba_paseante") ? "vecino" : "guardia";
        if (dialogo.equals("panadero") && panadero == null) {
            panadero = id;
        }
        StringBuilder texto = new StringBuilder("nombre: " + nombre + "\n");
        if (!oficio.titulo().isEmpty()) {
            texto.append("titulo: ").append(mujer ? oficio.titulo().replaceFirst("o$", "a").replaceFirst("or$", "ora") : oficio.titulo()).append('\n');
        }
        texto.append("agenda: ").append(agenda).append("\nlugares:\n  cama: ").append(cama)
                .append("\n  mesa: ").append(mesa).append("\n  comedor: ").append(uno(lugares.comedores)).append('\n');
        if (trabajo != null) {
            texto.append("  trabajo: ").append(trabajo.lugar()).append('\n');
        } else if (agenda.equals("prueba_paseante")) {
            texto.append("  banca: ").append(uno(lugares.bancas)).append('\n');
        }
        texto.append("dialogo: prueba_").append(DIALOGOS.contains(dialogo) ? dialogo : "vecino").append('\n');
        texto.append("repertorio: ").append(repertorio(dialogo)).append('\n');
        if (oficio.mano() != null) {
            texto.append("mano: minecraft:").append(oficio.mano()).append('\n');
        }
        if (oficio.faena() != null) {
            texto.append("faena: ").append(oficio.faena()).append('\n');
        }
        texto.append("apariencia:\n  genero: ").append(mujer ? "mujer" : "hombre").append("\n  ropa: ")
                .append(oficio.ropa()).append('\n');
        if (agenda.equals("prueba_nino")) {
            texto.append("  estatura: 0.65\n");
        } else if (numero % 11 == 5) {
            texto.append("  andar: anciano\n  estatura: 0.92\n  pelo: {color: gris}\n");
        }
        archivos.put("npcs/prueba/" + id + ".yml", texto.toString());
    }

    /** Los niños solo dicen cosas de niños. Los demás, lo de su oficio y lo que dice todo el pueblo. */
    private static String repertorio(String oficio) {
        String suyo = DEL_CAMPO.contains(oficio) ? "campo" : oficio;
        return suyo.equals("nino") ? "prueba_nino"
                : REPERTORIOS.contains(suyo) ? "[prueba_" + suyo + ", prueba_pueblo]" : "prueba_pueblo";
    }

    private <T> T uno(T[] opciones) {
        return opciones[azar.nextInt(opciones.length)];
    }

    private <T> T uno(List<T> opciones) {
        return opciones.get(azar.nextInt(opciones.size()));
    }

    private void agendas() {
        String paseo = String.join(", ", lugares.paseos);
        String ronda = String.join(", ", lugares.rondas);
        archivos.put("agendas/prueba_oficio.yml", """
                # Desayuna en casa, trabaja, come fuera y pasea antes de dormir.
                variacion: 40
                horas:
                  - {hora: 5:30, hacer: comer, en: mesa, mano: minecraft:bread}
                  - {hora: 6:30, hacer: trabajar, en: trabajo}
                  - {hora: 12:30, hacer: comer, en: comedor, mano: minecraft:bread}
                  - {hora: 14:00, hacer: trabajar, en: trabajo}
                  - {hora: 18:00, hacer: pasear, en: [%1$s], pausa: 10-40, mano: nada}
                  - {hora: 20:45, hacer: dormir, en: cama}
                otros_dias:
                  prueba_enfermo:
                    - {hora: 6:00, hacer: dormir, en: cama, se_lee: "en cama, con fiebre"}
                  prueba_fiesta: prueba_de_fiesta
                  prueba_mercado:
                    - {hora: 5:30, hacer: comer, en: mesa, mano: minecraft:bread}
                    - {hora: 6:30, hacer: trabajar, en: trabajo}
                    - {hora: 11:00, hacer: pasear, en: [%1$s], pausa: 20-60, se_lee: "de compras"}
                    - {hora: 20:45, hacer: dormir, en: cama}
                """.formatted(paseo));
        archivos.put("agendas/prueba_de_fiesta.yml", """
                # La que siguen todos cuando alguien escribe «/rebalia dia anunciar prueba_fiesta».
                variacion: 60
                horas:
                  - {hora: 8:00, hacer: comer, en: mesa, mano: minecraft:bread}
                  - {hora: 10:00, hacer: pasear, en: [%s], pausa: 20-60, se_lee: "de fiesta"}
                  - {hora: 23:30, hacer: dormir, en: cama}
                """.formatted(paseo));
        archivos.put("dias/prueba_mercado.yml", "nombre: Día de mercado\ncada: 4\nempieza: 2\n");
        archivos.put("dias/prueba_enfermo.yml", "# De cada cien días, cada quien se enferma unos cinco.\n"
                + "nombre: Enfermo\nprobabilidad: 5\ncada_quien: sí\n");
        archivos.put("dias/prueba_fiesta.yml", "# Solo toca cuando se anuncia.\nnombre: Fiesta del pueblo\n");
        archivos.put("agendas/prueba_paseante.yml", """
                # Sin oficio: pasea, se sienta en el parque y vuelve a pasear.
                variacion: 60
                horas:
                  - {hora: 6:30, hacer: comer, en: mesa, mano: minecraft:bread}
                  - {hora: 8:00, hacer: pasear, en: [%1$s], pausa: 5-30}
                  - {hora: 13:00, hacer: comer, en: comedor, mano: minecraft:bread}
                  - {hora: 14:30, hacer: sentarse, en: banca}
                  - {hora: 16:00, hacer: pasear, en: [%1$s], pausa: 5-30}
                  - {hora: 21:00, hacer: dormir, en: cama}
                otros_dias:
                  prueba_fiesta: prueba_de_fiesta
                """.formatted(paseo));
        archivos.put("agendas/prueba_nino.yml", """
                variacion: 30
                horas:
                  - {hora: 7:00, hacer: comer, en: mesa, mano: minecraft:cookie}
                  - {hora: 8:00, hacer: pasear, en: [%1$s], pausa: 2-10}
                  - {hora: 13:00, hacer: comer, en: mesa, mano: minecraft:cookie}
                  - {hora: 14:00, hacer: pasear, en: [%1$s], pausa: 2-10}
                  - {hora: 19:30, hacer: dormir, en: cama}
                """.formatted(paseo));
        archivos.put("agendas/prueba_guardia.yml", """
                variacion: 20
                horas:
                  - {hora: 5:30, hacer: pasear, en: [%1$s], pausa: 5-15, aunque_llueva: sí}
                  - {hora: 13:00, hacer: comer, en: comedor, mano: minecraft:bread}
                  - {hora: 14:00, hacer: pasear, en: [%1$s], pausa: 5-15, aunque_llueva: sí}
                  - {hora: 20:00, hacer: dormir, en: cama}
                """.formatted(ronda));
        archivos.put("agendas/prueba_ronda_nocturna.yml", """
                variacion: 20
                horas:
                  - {hora: 18:30, hacer: comer, en: mesa, mano: minecraft:bread}
                  - {hora: 19:30, hacer: pasear, en: [%1$s], pausa: 5-15, aunque_llueva: sí}
                  - {hora: 6:00, hacer: dormir, en: cama}
                """.formatted(ronda));
    }
}

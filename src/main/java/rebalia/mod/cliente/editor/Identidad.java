package rebalia.mod.cliente.editor;

import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;


/** Cómo se llama y otras cosas que no se ven en su cuerpo. */
final class Identidad extends Pestana {
    /** Lo que camina casi todo el mundo, si el archivo no dice otra cosa. */
    private static final double PASO = 0.13;

    Identidad(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Identidad";
    }

    @Override
    void llenar(Panel panel) {
        panel.campo("Nombre", new Campo(hoja().texto("nombre"), "Marta Olmo", texto -> editor.cambiar("nombre", hoja ->
                hoja.escribir(texto, "nombre"))));
        panel.campo("Título", new Campo(hoja().texto("titulo"), "Panadera", texto -> escribir(texto, "titulo")));
        panel.nota("El título se lee junto a su nombre cuando alguien le habla.");
        String mano = hoja().texto("mano");
        panel.campo("En la mano", Selector.de("Qué lleva en la mano", mano, "Nada", Listas::objetos, true,
                nuevo -> cambiar(hoja -> hoja.escribir(nuevo, "mano"))), quitar("mano"));
        panel.campo("Cómo trabaja", Horas.faena(hoja().texto("faena"), this, "faena"));
        panel.campo("Paso", new Deslizador(numero("velocidad", PASO), 0.05, 0.3, 0.005,
                nuevo -> escribir(Deslizador.escrito(nuevo), "velocidad")), quitar("velocidad"));
        panel.nota("0.13 es un paso tranquilo. Un jugador camina a 0.216.");
        String id = hoja().texto("id").isEmpty() ? editor.documento().id() : hoja().texto("id");
        panel.campo("Id", new Letrero(id, 0, Estilo.TENUE));
        var varios = Boton.justo("Sacar varios como este…", () -> new SacarVarios(editor.documento().archivo(), hoja().texto("nombre"),
                hoja().texto("titulo")).abrir());
        panel.campo("", varios.activo(editor.documento().existe() && !editor.documento().sinGuardar())
                .ayuda("Muchos ciudadanos que hacen lo mismo, con otro nombre, otra cara y otra casa. Guarda antes los cambios"));
        panel.nota("El id no cambia aunque cambie su nombre: con él lo buscan los comandos y lo que otros dicen de él.");
    }

    double numero(String campo, double siFalta) {
        try {
            return Double.parseDouble(hoja().texto(campo));
        } catch (NumberFormatException noEsNumero) {
            return siFalta;
        }
    }

    /** Un botón que quita ese campo del archivo, apagado si no está. */
    private Boton quitar(String campo) {
        return Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(campo))).ayuda("Quitarlo").activo(hoja().tiene(campo));
    }
}

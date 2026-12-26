package rebalia.mod.cliente.editor;

import net.minecraft.client.Minecraft;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.datos.Dia;

/** Cada cuánto toca un tipo de día, como el de mercado. Qué hace la gente ese día se dice en cada rutina. */
final class Cuando extends Pestana {
    Cuando(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Cuándo";
    }

    @Override
    void llenar(Panel panel) {
        panel.campo("Nombre", campo("nombre", "Día de mercado"));
        panel.titulo("Cada tantos días");
        panel.campo("Cada", campo("cada", "7").ayuda("Con 7, una vez cada siete días"));
        panel.campo("Desde el día", campo("empieza", "7").ayuda("El primero en que toca. F3 dice qué día es hoy"));
        panel.titulo("Por suerte");
        panel.campo("De cada 100", campo("probabilidad", "5").ayuda("Con 5, toca unos cinco días de cada cien"));
        boolean cadaQuien = diceQueSi("cada_quien");
        panel.campo("Le toca", new Boton("A todos juntos", () -> poner("", "cada_quien")).encendido(!cadaQuien),
                new Boton("A cada quien", () -> poner("sí", "cada_quien")).encendido(cadaQuien)
                        .ayuda("La suerte de cada NPC es distinta, como al enfermarse"));
        panel.titulo("Días sueltos");
        for (int i = 0; i < hoja().cuantos("fechas"); i++) {
            Object[] una = {"fechas", i};
            panel.campo("El día", new Campo(hoja().texto(una), "40", texto -> editor.cambiar("fechas", hoja -> hoja.escribir(texto, una))),
                    Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(una))));
        }
        var mundo = Minecraft.getInstance().level;
        long manana = Dia.numero(mundo.getDayTime()) + 1;
        panel.agregar(new Boton("＋ Un día suelto", () -> cambiar(hoja -> hoja.agregar(Long.toString(manana), "fechas"))));
        panel.nota("Para una fiesta también sirve /rebalia dia anunciar " + editor.documento().id()
                + ". Lo que hace cada quien ese día se escoge en su rutina, en «Días distintos».");
    }

    private Campo campo(String cual, String pista) {
        return new Campo(hoja().texto(cual), pista, texto -> escribir(texto, cual));
    }
}

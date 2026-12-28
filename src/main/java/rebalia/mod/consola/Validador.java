package rebalia.mod.consola;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.datos.Carpeta;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.RevisionDeDialogos;
import rebalia.mod.dialogo.RevisionDePiezas;
import rebalia.mod.dinero.RevisionDeTiendas;
import rebalia.mod.rutina.Revision;

/** Revisa una carpeta sin abrir Minecraft: ./gradlew validar -Pcarpeta=ruta/a/config/rebalia_mod */
public final class Validador {
    private Validador() {
    }

    public static void main(String[] argumentos) {
        Path carpeta = Path.of(argumentos[0]);
        if (!Files.isDirectory(carpeta)) {
            System.err.println("No existe la carpeta " + carpeta.toAbsolutePath());
            System.exit(2);
        }
        Datos.Lectura lectura = Carpeta.leer(carpeta, Catalogo.incluido(), Datos.VACIOS);
        List<Problema> problemas = new ArrayList<>(lectura.problemas());
        problemas.addAll(Revision.avisos(lectura.datos()));
        problemas.addAll(RevisionDeDialogos.avisos(lectura.datos()));
        problemas.addAll(RevisionDePiezas.avisos(lectura.datos().reglas()));
        problemas.addAll(RevisionDeTiendas.avisos(lectura.datos()));
        problemas.forEach(System.out::println);
        System.out.printf("%d NPCs, %d agendas, %d diálogos y %d puntos cargados. %d errores y %d avisos.%n",
                lectura.datos().fichas().size(), lectura.datos().agendas().size(),
                RevisionDeDialogos.todos(lectura.datos()).size(), lectura.datos().caminos().puntos().size(), lectura.graves(), problemas.size() - lectura.graves());
        System.exit(lectura.graves() > 0 ? 1 : 0);
    }
}

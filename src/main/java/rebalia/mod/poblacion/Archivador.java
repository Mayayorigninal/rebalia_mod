package rebalia.mod.poblacion;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import rebalia.mod.RebaliaMod;
import rebalia.mod.apariencia.Catalogo;
import rebalia.mod.charla.NombresDelJuego;
import rebalia.mod.charla.Objetos;
import rebalia.mod.charla.PuenteDeMisiones;
import rebalia.mod.datos.Carpeta;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Problema;
import rebalia.mod.dialogo.RevisionDeDialogos;
import rebalia.mod.dialogo.RevisionDePiezas;
import rebalia.mod.dinero.RevisionDeTiendas;
import rebalia.mod.mercado.RevisionDelMercado;
import rebalia.mod.rutina.Revision;

/** Lee config/rebalia_mod/ y se lo entrega a la población. */
public final class Archivador {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final String EXPLICACION = "LEEME.md";

    private static List<Problema> ultimos = List.of();

    private Archivador() {
    }

    /** Lo que estaba mal la última vez que se leyó la carpeta. */
    public static List<Problema> ultimos() {
        return ultimos;
    }

    public static Path carpeta() {
        return FMLPaths.CONFIGDIR.get().resolve(RebaliaMod.ID);
    }

    /** Vuelve a leer todo. Devuelve lo que está mal escrito, que también queda en el registro del servidor. */
    public static List<Problema> cargar(Poblacion poblacion) {
        prepararCarpeta();
        return usar(poblacion, Carpeta.leer(carpeta(), Catalogo.incluido(), poblacion.datos()));
    }

    /** Pone en uso lo que ya se leyó, y revisa lo que solo se sabe con el servidor abierto. */
    public static List<Problema> usar(Poblacion poblacion, Datos.Lectura lectura) {
        return usar(poblacion, lectura, false);
    }

    /** @param caminando si quien cambia de lugar llega caminando, en vez de aparecer allá */
    public static List<Problema> usar(Poblacion poblacion, Datos.Lectura lectura, boolean caminando) {
        poblacion.usar(lectura.datos(), caminando);
        List<Problema> problemas = new ArrayList<>(lectura.problemas());
        problemas.addAll(Revision.avisos(lectura.datos()));
        problemas.addAll(RevisionDeDialogos.avisos(lectura.datos()));
        problemas.addAll(RevisionDePiezas.avisos(lectura.datos().reglas()));
        problemas.addAll(RevisionDeTiendas.avisos(lectura.datos()));
        problemas.addAll(objetosQueNoExisten(lectura.datos(), poblacion.servidor().registryAccess()));
        problemas.addAll(NombresDelJuego.avisos(lectura.datos(), poblacion.servidor()));
        problemas.addAll(PuenteDeMisiones.avisos(lectura.datos()));
        problemas.addAll(RevisionDelMercado.avisos(lectura.datos(), poblacion.servidor()));
        ultimos = List.copyOf(problemas);
        problemas.forEach(problema -> REGISTRO.warn("{}", problema));
        REGISTRO.info("{} NPCs, {} agendas, {} diálogos y {} puntos leídos de {}", lectura.datos().fichas().size(),
                lectura.datos().agendas().size(), RevisionDeDialogos.todos(lectura.datos()).size(), lectura.datos().caminos().puntos().size(), carpeta());
        return problemas;
    }

    /** Depende de los mods instalados, así que solo se puede revisar con el servidor abierto. */
    private static List<Problema> objetosQueNoExisten(Datos datos, HolderLookup.Provider registros) {
        List<Problema> problemas = new ArrayList<>();
        for (Ficha ficha : datos.fichas().values()) {
            Set<String> objetos = new HashSet<>();
            objetos.add(ficha.mano());
            ficha.todosLosPasos().forEach(paso -> objetos.add(paso.mano()));
            objetos.remove(null);
            objetos.remove(Ficha.NADA);
            for (String objeto : objetos) {
                if (Objetos.leer(objeto, registros) == null) {
                    problemas.add(new Problema(datos.archivoDelNpc(ficha.id()), 0, "no existe el objeto «" + objeto + "»", false));
                }
            }
        }
        return problemas;
    }

    /** La primera vez deja las carpetas vacías y un archivo que explica cómo se escriben. */
    private static void prepararCarpeta() {
        Path explicacion = carpeta().resolve(EXPLICACION);
        try (InputStream texto = Archivador.class.getResourceAsStream("/assets/rebalia_mod/" + EXPLICACION)) {
            for (String nombre : new String[] {"caminos", "casas", "bloques", "agendas", "dias", "dialogos", "repertorios", "tiendas", "cartas", "prendas", "apariencias", "mente/sucesos", "piezas", "correcciones", "npcs"}) {
                Files.createDirectories(carpeta().resolve(nombre));
            }
            if (texto != null && !Files.exists(explicacion)) {
                Files.copy(texto, explicacion);
            }
        } catch (IOException error) {
            REGISTRO.error("No se pudo preparar la carpeta {}", carpeta(), error);
        }
    }
}

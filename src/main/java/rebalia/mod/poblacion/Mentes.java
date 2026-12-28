package rebalia.mod.poblacion;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Faena;
import rebalia.mod.datos.Ficha;
import rebalia.mod.datos.Punto;
import rebalia.mod.datos.Semilla;
import rebalia.mod.mente.Archivo;
import rebalia.mod.mente.Calendario;
import rebalia.mod.mente.Caracter;
import rebalia.mod.mente.Comunidad;
import rebalia.mod.mente.Edades;
import rebalia.mod.mente.Interior;
import rebalia.mod.mente.Limites;
import rebalia.mod.mente.Mente;
import rebalia.mod.mente.Parentesco;
import rebalia.mod.mente.Pasado;
import rebalia.mod.mente.Personas;
import rebalia.mod.mente.Quien;

/**
 * Lo que sienten y recuerdan los NPCs de los archivos. Se guarda con el mundo y no con cada cuerpo, que aparece y desaparece.
 * Lo que un diálogo anota de un jugador, y los premios que ya cobró, siguen en el archivo de ese jugador.
 */
public final class Mentes extends SavedData {
    private static final Logger REGISTRO = LogUtils.getLogger();
    /** Dos camas a menos que esto, en bloques, son de la misma casa. */
    private static final double MISMA_CASA = 7;

    private Comunidad pueblo;

    private Mentes(Comunidad pueblo) {
        this.pueblo = pueblo;
    }

    static Mentes de(MinecraftServer servidor) {
        var fabrica = new SavedData.Factory<>(() -> new Mentes(new Comunidad(new Calendario(), new Random())),
                (etiqueta, registros) -> new Mentes(Archivo.leer(Arbol.leer(etiqueta), new Random())));
        return servidor.overworld().getDataStorage().computeIfAbsent(fabrica, RebaliaMod.ID + "_mentes");
    }

    @Override
    public CompoundTag save(CompoundTag etiqueta, HolderLookup.Provider registros) {
        return Arbol.guardar(Archivo.de(pueblo));
    }

    public Comunidad pueblo() {
        return pueblo;
    }

    /** La mente de ese vecino, o null si no tiene. */
    public Mente de(Vecino vecino) {
        return vecino.ficha().alma().tipo().tieneMente() ? pueblo.de(vecino.ficha().id()) : null;
    }

    /** Lo que siente por ese jugador, o null si no tiene mente. */
    public Interior interior(Vecino vecino, ServerPlayer jugador) {
        Mente suya = de(vecino);
        return suya == null ? null : new Interior(pueblo, suya, Personas.jugador(jugador.getUUID()));
    }

    // ---- Quién vive aquí ----

    /** Cambiaron los archivos. */
    void usar(Datos datos, Difuntos difuntos) {
        boolean esNuevo = pueblo.mentes().isEmpty();
        pueblo.usar(datos.reglas().costumbres());
        pueblo.limitar(new Limites(Ajustes.CONSECUENCIAS_DEL_AMOR.get(), Ajustes.MUEREN_DE_TRISTEZA.get() / 100.0, Ajustes.DIAS_DE_TRISTEZA.get(),
                Ajustes.DIAS_ENTRE_TRISTEZAS.get()));
        List<String> sobran = new ArrayList<>();
        for (Mente una : pueblo.mentes()) {
            Ficha ficha = datos.fichas().get(Personas.id(una.persona()));
            if (ficha == null || !ficha.alma().tipo().tieneMente()) {
                sobran.add(Personas.id(una.persona()));
            }
        }
        sobran.forEach(pueblo::retirar);
        List<Ficha> suyas = datos.fichas().values().stream().filter(ficha -> ficha.alma().tipo().tieneMente()).toList();
        suyas.stream().filter(ficha -> pueblo.de(ficha.id()) == null).forEach(this::llega);
        // Quien no diga su edad y sea hijo de alguien se toma por niño, aunque solo lo diga el archivo de su padre o de su madre.
        Set<String> conPadres = datos.fichas().values().stream().flatMap(una -> una.alma().lazos().entrySet().stream())
                .filter(par -> par.getValue().es() == Parentesco.HIJOS).map(Map.Entry::getKey).collect(Collectors.toSet());
        for (Ficha ficha : suyas) {
            pueblo.alDia(ficha.id(), quien(ficha), ficha.alma(), cuidaElOrden(ficha), esAdulto(ficha) && (ficha.alma().edad() >= Edades.ADULTO || !conPadres.contains(ficha.id())), ficha.vida().mortal());
            pueblo.falta(pueblo.personaDe(ficha.id()), difuntos.tiene(ficha.id()));
        }
        // Quien no tiene mente puede ser familia de alguien que sí.
        datos.fichas().values().stream().filter(ficha -> !ficha.alma().tipo().tieneMente()).forEach(ficha -> {
            Quien quien = quien(ficha);
            pueblo.conocer(pueblo.personaDe(ficha.id()), quien.nombre(), quien.mujer());
        });
        pueblo.pertenecer(suyas.stream().collect(Collectors.toMap(Ficha::id, Ficha::alma)));
        if (esNuevo && suyas.size() > 1) {
            long antes = System.nanoTime();
            Pasado.vivir(pueblo, rutinas(suyas, datos), Pasado.DIAS);
            REGISTRO.info("{} vecinos se conocieron durante {} días en {} ms", suyas.size(), Pasado.DIAS, (System.nanoTime() - antes) / 1_000_000);
        }
        setDirty();
    }

    private void llega(Ficha ficha) {
        String persona = pueblo.personaDe(ficha.id());
        Quien quien = quien(ficha);
        pueblo.llega(ficha.id(), quien.nombre(), quien.mujer(),
                Caracter.nuevo(Semilla.azar(persona, 61), ficha.alma().caracter(), ficha.alma().valores(),
                        pueblo.costumbres().valores().keySet(), List.of()), Map.of());
    }

    /** Lo que uno siente por el otro. Los dos tienen mente. */
    public Interior interior(Vecino uno, Vecino otro) {
        return new Interior(pueblo, de(uno), pueblo.personaDe(otro.ficha().id()));
    }

    /** A quien su archivo no le diga la edad se le ve en la estatura, en el título y en su familia. */
    public static boolean esAdulto(Ficha ficha) {
        boolean tienePadres = ficha.alma().lazos().values().stream().anyMatch(lazo -> lazo.es() == Parentesco.PADRES);
        return Edades.esAdulto(ficha.alma(), ficha.apariencia().estatura(), ficha.nombre(), ficha.titulo(), tienePadres);
    }

    /** Los que trabajan vigilando. */
    private static boolean cuidaElOrden(Ficha ficha) {
        return ficha.pasos().stream().anyMatch(paso -> paso.faena() == Faena.VIGILAR);
    }

    private static Quien quien(Ficha ficha) {
        return new Quien(ficha.nombre(), ficha.apariencia().mujer());
    }

    /** Otra persona ocupó su lugar. Los demás siguen recordando a quien estaba. */
    void releva(Vecino vecino) {
        Ficha ficha = vecino.ficha();
        if (de(vecino) != null && !pueblo.quien(pueblo.personaDe(ficha.id())).nombre().equals(ficha.nombre())) {
            pueblo.releva(ficha.id());
            llega(ficha);
        }
    }

    /** Dónde duerme y trabaja cada quien, para saber con quién se ha visto toda la vida. */
    private static List<Pasado.Rutina> rutinas(List<Ficha> fichas, Datos datos) {
        List<Punto> casas = new ArrayList<>();
        List<Punto> trabajos = new ArrayList<>();
        return fichas.stream().map(ficha -> new Pasado.Rutina(ficha.id(), lugar(ficha, Actividad.DORMIR, datos, casas),
                lugar(ficha, Actividad.TRABAJAR, datos, trabajos))).toList();
    }

    private static String lugar(Ficha ficha, Actividad cual, Datos datos, List<Punto> conocidos) {
        Punto suyo = ficha.pasos().stream().filter(paso -> paso.actividad() == cual).map(paso -> datos.caminos().punto(paso.puntos().getFirst()))
                .findFirst().orElse(null);
        if (suyo == null) {
            return null;
        }
        for (int i = 0; i < conocidos.size(); i++) {
            Punto otro = conocidos.get(i);
            if (otro.mundo().equals(suyo.mundo()) && Math.hypot(otro.x() - suyo.x(), otro.z() - suyo.z()) < MISMA_CASA
                    && Math.abs(otro.y() - suyo.y()) < MISMA_CASA) {
                return cual + "" + i;
            }
        }
        conocidos.add(suyo);
        return cual + "" + (conocidos.size() - 1);
    }

    /** Todos olvidan todo y el pueblo vuelve a empezar. */
    public void olvidarTodo(Poblacion poblacion) {
        pueblo = new Comunidad(new Calendario(), new Random());
        usar(poblacion.datos(), poblacion.difuntos());
    }
}

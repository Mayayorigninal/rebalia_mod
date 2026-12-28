package rebalia.mod.combate;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Actividad;
import rebalia.mod.datos.Punto;
import rebalia.mod.dialogo.Suceso;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.entidad.Suelto;
import rebalia.mod.mente.Mente;
import rebalia.mod.mente.Reaccion;
import rebalia.mod.mente.Situacion;
import rebalia.mod.poblacion.Mentes;
import rebalia.mod.poblacion.Poblacion;
import rebalia.mod.poblacion.Vecino;

/** Qué hace cada quien ante un peligro. Lo que se puede escoger está en mente/peligros.yml; aquí se hace. */
public final class Reacciones {
    /** Ticks que sostiene lo que decidió, aunque el peligro siga ahí. */
    private static final int COMPROMISO = 100;
    private static final double LEJOS_POR_AYUDA = 48;
    private static final double LEJOS_A_CASA = 48;
    private static final double CERCA_DE_CASA = 6;
    private static final double LEJOS_POR_UN_HERIDO = 14;
    private static final double LEJOS_A_VER = 28;
    private static final double HERIDO = 0.75;
    private static final double LO_QUIERE = 45;
    private static final double CORRE = 1.35;
    private static final double RAPIDO = 1.1;

    /** Lo último que decidió. */
    public record Decision(Situacion ante, Reaccion hace, long hasta) {
    }

    private final Poblacion poblacion;
    private final Vigilancia vigilancia;
    private final Map<Vecino, Decision> decisiones = new WeakHashMap<>();

    Reacciones(Poblacion poblacion, Vigilancia vigilancia) {
        this.poblacion = poblacion;
        this.vigilancia = vigilancia;
    }

    Decision ultima(Vecino vecino) {
        return decisiones.get(vecino);
    }

    /** Si acaba de escoger algo que no es pelear, por algo igual o más grave, y todavía va en eso. */
    boolean sostiene(Vecino vecino, Situacion cual) {
        Decision suya = decisiones.get(vecino);
        return suya != null && suya.hasta > vigilancia.ahora() && poblacion.mentes().de(vecino) != null && suya.ante.compareTo(cual) >= 0 && suya.hace != Reaccion.PELEAR
                && suya.hace != Reaccion.LLAMAR && suya.hace != Reaccion.PERSEGUIR && suya.hace != Reaccion.VOLVER;
    }

    /**
     * Decide y lo hace.
     *
     * @param de     de quién viene el peligro, o null si es un ruido
     * @param lugar  dónde está
     * @param aGolpes si se vale pelear: a un jugador al que todavía se le perdona, no
     * @return lo que decidió, o null si ya estaba en algo
     */
    Reaccion ante(Situacion cual, Vecino vecino, Entity de, Vec3 lugar, Suceso suceso, boolean aGolpes) {
        long ahora = vigilancia.ahora();
        Decision antes = decisiones.get(vecino);
        Suelto haciendo = vecino.cuerpo().caminante().aparte();
        if (antes != null && antes.hasta > ahora && antes.ante.compareTo(cual) >= 0 && haciendo != null && haciendo.animo() != Animo.TRANQUILO) {
            // Ya decidió: solo se entera de dónde viene ahora.
            seguir(haciendo, vecino, de, lugar, aGolpes);
            return null;
        }
        exclamar(vecino, suceso);
        Reaccion hace = decidir(cual, vecino, de, lugar, aGolpes);
        decisiones.put(vecino, new Decision(cual, hace, ahora + COMPROMISO));
        hacer(hace, vecino, de, lugar);
        return hace;
    }

    /** Lo que hace cuando el enemigo se le va. Devuelve si ya está en otra cosa, o si lo sigue. */
    boolean seEscapo(Vecino vecino, LivingEntity enemigo, boolean sePerdona) {
        if (poblacion.mentes().de(vecino) == null) {
            return false;
        }
        Decision antes = decisiones.get(vecino);
        if (antes != null && antes.hace == Reaccion.PERSEGUIR) {
            return false;
        }
        Reaccion hace = decidir(Situacion.SE_ESCAPA, vecino, enemigo, enemigo.position(), !sePerdona);
        decisiones.put(vecino, new Decision(Situacion.SE_ESCAPA, hace, vigilancia.ahora() + COMPROMISO));
        hacer(hace, vecino, enemigo, enemigo.position());
        return hace == Reaccion.PERSEGUIR || hace == Reaccion.ATENDER;
    }

    /** Vio que atacaban a otro. */
    void defender(Vecino otro, Vecino victima, LivingEntity quien, Suceso suceso, boolean aGolpes) {
        Mente suya = poblacion.mentes().de(otro);
        String persona = poblacion.sentidos().persona(victima.cuerpo());
        boolean loQuiere = suya != null && (suya.esFamilia(persona) || suya.aprecio(persona, poblacion.mentes().pueblo().calendario()) > LO_QUIERE);
        Reaccion hizo = ante(loQuiere ? Situacion.ATACAN_A_QUIEN_QUIERE : Situacion.ATACAN_A_OTRO, otro, quien, quien.position(), suceso, aGolpes);
        if (hizo == Reaccion.PELEAR && otro.ficha().combate() == null && victima.cuerpo().isAlive()) {
            // Que lo haga un guardia es su trabajo; que lo haga un vecino no se olvida.
            poblacion.sentidos().paso("defendido", otro.cuerpo(), victima);
        }
    }

    private static void seguir(Suelto haciendo, Vecino vecino, Entity de, Vec3 lugar, boolean aGolpes) {
        if (haciendo instanceof Huida huida) {
            huida.huirDe(de, lugar);
        } else if (haciendo instanceof Pelea && aGolpes && de instanceof LivingEntity enemigo) {
            pelear(vecino, enemigo);
        }
    }

    private Reaccion decidir(Situacion cual, Vecino vecino, Entity de, Vec3 lugar, boolean aGolpes) {
        Mente suya = poblacion.mentes().de(vecino);
        boolean guerrero = vecino.ficha().combate() != null;
        if (suya == null) {
            // Quien no tiene mente siempre hace lo mismo.
            return !guerrero ? cual == Situacion.SE_ESCAPA ? Reaccion.VOLVER : Reaccion.HUIR
                    : cual == Situacion.RUIDO || cual == Situacion.SE_ESCAPA || !aGolpes ? Reaccion.CUIDAR_SU_PUESTO : Reaccion.PELEAR;
        }
        Reaccion escoge = poblacion.datos().reglas().peligros().decidir(cual, guerrero, suya.caracter(), puede(vecino, de, lugar, aGolpes),
                vecino.cuerpo().getRandom().nextDouble());
        return escoge != null ? escoge : guerrero ? Reaccion.CUIDAR_SU_PUESTO : Reaccion.HUIR;
    }

    /** Lo que ahora mismo sí tiene cómo hacer. */
    private Set<Reaccion> puede(Vecino vecino, Entity de, Vec3 lugar, boolean aGolpes) {
        Set<Reaccion> todas = EnumSet.allOf(Reaccion.class);
        boolean persona = de instanceof LivingEntity alguien && Enemigos.esPersona(alguien);
        if (!aGolpes || !(de instanceof LivingEntity) || !Mentes.esAdulto(vecino.ficha())) {
            todas.removeAll(Set.of(Reaccion.PELEAR, Reaccion.LLAMAR, Reaccion.PERSEGUIR));
        }
        if (!persona) {
            todas.removeAll(Set.of(Reaccion.EXIGIR, Reaccion.SUPLICAR));
        }
        Decision antes = decisiones.get(vecino);
        if (antes != null && antes.hace == Reaccion.EXIGIR && antes.hasta + 20 * 30 > vigilancia.ahora()) {
            // Ya se lo pidió una vez.
            todas.remove(Reaccion.EXIGIR);
        }
        if (quienPelea(vecino) == null) {
            todas.removeAll(Set.of(Reaccion.PEDIR_AYUDA, Reaccion.REAGRUPARSE, Reaccion.LLAMAR));
        }
        Vec3 casa = casa(vecino);
        if (casa == null || casa.distanceTo(vecino.cuerpo().position()) > LEJOS_A_CASA || lugar != null && casa.distanceTo(lugar) < CERCA_DE_CASA) {
            todas.remove(Reaccion.REFUGIARSE);
        }
        if (herido(vecino) == null) {
            todas.remove(Reaccion.ATENDER);
        }
        if (lugar == null || vecino.cuerpo().position().distanceTo(lugar) > LEJOS_A_VER) {
            todas.remove(Reaccion.INVESTIGAR);
        }
        return todas;
    }

    private void hacer(Reaccion hace, Vecino vecino, Entity de, Vec3 lugar) {
        NpcEntity cuerpo = vecino.cuerpo();
        switch (hace) {
            case PELEAR -> pelear(vecino, (LivingEntity) de);
            case LLAMAR -> {
                vigilancia.llamar(quienPelea(vecino), lugar);
                pelear(vecino, (LivingEntity) de);
            }
            case PERSEGUIR -> {
                vigilancia.llamar(vecino, lugar);
                pelear(vecino, (LivingEntity) de);
            }
            case HUIR -> huir(vecino, de, lugar, false);
            case ESCONDERSE -> huir(vecino, de, lugar, true);
            case RETROCEDER -> cuerpo.caminante().apartar(new Huida(cuerpo, de, lugar, false));
            case SUPLICAR -> cuerpo.caminante().apartar(new Recado(cuerpo, cuerpo::position, 1, 1, 60, Animo.SUPLICA, () -> cuerpo.voltear(lugar, 180)));
            case EXIGIR, CUIDAR_SU_PUESTO -> voltear(vecino, lugar, 60);
            case PEDIR_AYUDA, REAGRUPARSE -> porAyuda(vecino, lugar);
            case REFUGIARSE -> {
                Vec3 casa = casa(vecino);
                cuerpo.caminante().apartar(new Recado(cuerpo, () -> casa, 1.5, CORRE, COMPROMISO, Animo.HUYE, () -> { }));
            }
            case ATENDER -> {
                Vecino cual = herido(vecino);
                cuerpo.caminante().apartar(new Recado(cuerpo, () -> cual.cuerpo() == null ? null : cual.cuerpo().position(), 2, RAPIDO, 80, Animo.ACUDE,
                        () -> poblacion.sentidos().paso("ayuda", cuerpo, cual)));
            }
            case INVESTIGAR -> cuerpo.caminante().apartar(new Recado(cuerpo, () -> lugar, 3, RAPIDO, 60, Animo.ACUDE, () -> { }));
            case VOLVER -> {
                // Ya no hay nada que hacer.
            }
        }
    }

    /** Corre por el que pelee más cerca. En cuanto lo encuentra, ese va a donde está el peligro. */
    private void porAyuda(Vecino vecino, Vec3 lugar) {
        Vecino quien = quienPelea(vecino);
        vecino.cuerpo().caminante().apartar(new Recado(vecino.cuerpo(), () -> quien.cuerpo() == null ? null : quien.cuerpo().position(), 3, CORRE, 40, Animo.AVISA,
                () -> acudir(quien, lugar)));
    }

    private void acudir(Vecino quien, Vec3 lugar) {
        vigilancia.llamar(quien, lugar);
        NpcEntity suyo = quien.cuerpo();
        if (suyo.animo() == Animo.TRANQUILO) {
            // Si en el camino ve al enemigo, Vigilancia lo pone a pelear.
            suyo.caminante().apartar(new Recado(suyo, () -> lugar, 3, CORRE, 40, Animo.ACUDE, () -> { }));
        }
    }

    private Vecino quienPelea(Vecino vecino) {
        return masCerca(vecino, LEJOS_POR_AYUDA, otro -> otro.ficha().combate() != null);
    }

    private Vecino herido(Vecino vecino) {
        return masCerca(vecino, LEJOS_POR_UN_HERIDO, otro -> otro.cuerpo().getHealth() < otro.cuerpo().getMaxHealth() * HERIDO);
    }

    private Vecino masCerca(Vecino vecino, double alcance, Predicate<Vecino> cual) {
        NpcEntity cuerpo = vecino.cuerpo();
        Vecino mejor = null;
        double menor = alcance * alcance;
        for (Vecino otro : poblacion.vecinos()) {
            if (otro != vecino && Vigilancia.estaAtento(otro) && otro.cuerpo().level() == cuerpo.level() && cual.test(otro)) {
                double distancia = otro.cuerpo().distanceToSqr(cuerpo);
                if (distancia < menor) {
                    menor = distancia;
                    mejor = otro;
                }
            }
        }
        return mejor;
    }

    /** Junto a su cama, o null si no tiene. */
    private Vec3 casa(Vecino vecino) {
        String cama = vecino.ficha().todosLosPasos().filter(paso -> paso.actividad() == Actividad.DORMIR).map(paso -> paso.puntos().getFirst()).findFirst().orElse(null);
        Punto punto = cama == null ? null : poblacion.datos().caminos().punto(cama);
        return punto == null || !punto.mundo().equals(vecino.ficha().mundo()) ? null : new Vec3(punto.x(), punto.y(), punto.z());
    }

    // ---- Lo de siempre ----

    static void pelear(Vecino vecino, LivingEntity enemigo) {
        NpcEntity cuerpo = vecino.cuerpo();
        if (cuerpo.caminante().aparte() instanceof Pelea pelea) {
            // Con alguien ya enfrente no se distrae, salvo que el nuevo esté más cerca.
            if (pelea.enemigo() == null || cuerpo.distanceToSqr(enemigo) < cuerpo.distanceToSqr(pelea.enemigo())) {
                pelea.contra(enemigo);
            }
        } else {
            cuerpo.caminante().apartar(new Pelea(cuerpo, enemigo));
        }
    }

    private static void huir(Vecino vecino, Entity de, Vec3 lugar, boolean seAgacha) {
        NpcEntity cuerpo = vecino.cuerpo();
        if (!Ajustes.HUYEN.get()) {
            voltear(vecino, lugar, 40);
        } else if (cuerpo.caminante().aparte() instanceof Huida huida) {
            huida.huirDe(de, lugar);
        } else {
            cuerpo.caminante().apartar(new Huida(cuerpo, de, lugar, seAgacha));
        }
    }

    static void voltear(Vecino vecino, Vec3 lugar, int ticks) {
        vecino.mirar(lugar, ticks);
    }

    static void exclamar(Vecino vecino, Suceso suceso) {
        if (suceso != null) {
            RebaliaMod.ambiente().exclamar(vecino, suceso);
        }
    }
}

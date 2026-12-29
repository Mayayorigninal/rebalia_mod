package rebalia.mod.celular;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import rebalia.mod.RebaliaMod;
import rebalia.mod.casas.Casa;
import rebalia.mod.casas.Mueble;
import rebalia.mod.datos.Datos;
import rebalia.mod.datos.Hoja;
import rebalia.mod.datos.Punto;
import rebalia.mod.editor.Mesa;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.mapeo.Explorador;
import rebalia.mod.mapeo.Reconocedor;
import rebalia.mod.mapeo.Vista;
import rebalia.mod.mapeo.VistaDelJuego;
import rebalia.mod.rutina.QueHace;

/** Una foto: qué es lo que mira el jugador, en palabras, y qué se puede hacer con eso. */
final class Camara {
    private static final double ALCANCE = 12;
    private static final int LETRERO_CERCA = 3;
    private static final String ENSENADOS = "bloques/ensenados.yml";

    private final ServerPlayer jugador;
    private final Datos datos;
    private final int numero;
    private final List<String> renglones = new ArrayList<>();
    private final List<String> avisos = new ArrayList<>();
    private final List<RedDelCelular.Opcion> opciones = new ArrayList<>();
    private final Map<Integer, Consumer<String>> acciones = new HashMap<>();
    private String titulo = "";

    private Camara(ServerPlayer jugador, int numero) {
        this.jugador = jugador;
        this.numero = numero;
        this.datos = RebaliaMod.poblacion().datos();
    }

    /** Lo último que fotografió alguien. */
    record Toma(RedDelCelular.Visto visto, Map<Integer, Consumer<String>> acciones) {
    }

    /** @param numero el de esta foto, para que una opción de otra ya no sirva */
    static Toma tomar(ServerPlayer jugador, int numero) {
        var camara = new Camara(jugador, numero);
        Vec3 ojos = jugador.getEyePosition();
        Vec3 lejos = ojos.add(jugador.getViewVector(1).scale(ALCANCE));
        BlockHitResult bloque = jugador.level().clip(new ClipContext(ojos, lejos, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, jugador));
        Vec3 hasta = bloque.getType() == HitResult.Type.MISS ? lejos : bloque.getLocation();
        var alguien = ProjectileUtil.getEntityHitResult(jugador.level(), jugador, ojos, hasta, new AABB(ojos, hasta).inflate(1), NpcEntity.class::isInstance);
        if (alguien != null) {
            camara.unVecino(alguien.getEntity());
        } else if (bloque.getType() == HitResult.Type.MISS) {
            camara.titulo = "No hay nada cerca";
            camara.renglones.add("Acércate y mira una puerta, una cama, una mesa de trabajo o a un vecino");
        } else {
            camara.unBloque(bloque.getBlockPos());
        }
        return new Toma(new RedDelCelular.Visto(numero, camara.titulo, List.copyOf(camara.renglones), List.copyOf(camara.avisos),
                List.copyOf(camara.opciones)), camara.acciones);
    }

    private void opcion(String etiqueta, RedDelCelular.Pide pide, String sugerido, Consumer<String> accion) {
        int cual = opciones.size() + 1;
        opciones.add(new RedDelCelular.Opcion(cual, etiqueta, pide.ordinal(), sugerido));
        acciones.put(cual, accion);
    }

    private void unVecino(Entity cual) {
        if (!(cual instanceof NpcEntity npc) || npc.vecino() == null) {
            titulo = "No es un vecino";
            return;
        }
        var ficha = npc.vecino().ficha();
        titulo = ficha.nombre();
        var plan = Celular.ahora(npc.vecino());
        String hace = QueHace.de(ficha, plan, npc.caminante().vaDeCamino());
        if (!hace.isBlank()) {
            renglones.add(hace);
        }
        Celular.casaDe(datos, datos.casas().de(ficha.id()).vive(), "Vive en ").ifPresent(renglones::add);
        Celular.casaDe(datos, datos.casas().de(ficha.id()).trabaja(), "Trabaja en ").ifPresent(renglones::add);
        opcion("Editar", RedDelCelular.Pide.NADA, "", nada -> Mesa.abrir(jugador, datos.archivoDelNpc(ficha.id())));
        opcion("Ver su día", RedDelCelular.Pide.NADA, "", nada ->
                Celular.hacerCon(jugador, ficha.id(), RedDelCelular.ConVecino.RUTINA.ordinal()));
    }

    // ---- Bloques ----

    private void unBloque(BlockPos lugar) {
        ServerLevel nivel = jugador.serverLevel();
        BlockState bloque = nivel.getBlockState(lugar);
        Mueble mueble = Reconocedor.queEs(nivel, lugar);
        titulo = bloque.getBlock().getName().getString();
        if (mueble != null && mueble.tipo() != Mueble.Tipo.NADA) {
            renglones.add("Es: " + mueble.queEs());
        }
        if (mueble != null && mueble.tipo() == Mueble.Tipo.LETRERO) {
            renglones.add("Dice: " + loQueDice(nivel, lugar));
        } else if (mueble != null && mueble.tipo() != Mueble.Tipo.CAMPANA && mueble.tipo() != Mueble.Tipo.NADA) {
            laCasa(nivel, lugar, mueble);
        } else if (mueble == null) {
            renglones.add("Los vecinos no lo usan para nada");
        }
        boolean deOtroMod = !BuiltInRegistries.BLOCK.getKey(bloque.getBlock()).getNamespace().equals("minecraft");
        if (deOtroMod && (mueble == null || datos.bloques().containsKey(Reconocedor.id(bloque)))) {
            for (String que : List.of("asiento", "guardar", "nada")) {
                opcion(que.equals("asiento") ? "Es un asiento" : que.equals("guardar") ? "Sirve para guardar cosas" : "No es nada",
                        RedDelCelular.Pide.NADA, "", nada -> ensenar(bloque, que));
            }
            opcion("Aquí trabaja alguien de este oficio…", RedDelCelular.Pide.TEXTO, "herrero", oficio -> ensenar(bloque, oficio.strip().toLowerCase()));
        }
        opcion("Marcar donde estoy", RedDelCelular.Pide.TEXTO, mueble != null && mueble.tipo() == Mueble.Tipo.CAMPANA ? "plaza" : "",
                nombre -> Mesa.marcar(jugador, nombre.strip().replace(' ', '_'), (texto, esError) -> jugador.server.execute(() -> Celular.decir(jugador, texto, esError))));
    }

    private void ensenar(BlockState bloque, String que) {
        if (Mueble.conNombre(que) == null) {
            throw new IllegalStateException("No conozco el oficio «" + que + "». Puede ser: " + String.join(", ", Mueble.nombres()));
        }
        String id = Reconocedor.id(bloque);
        Escritorio.cambiar(jugador, (guardador, enUso) -> {
            String texto = guardador.leer(ENSENADOS);
            var hoja = new Hoja(texto == null ? "" : texto);
            hoja.escribir(que, id);
            return Map.of(ENSENADOS, hoja.texto());
        }, problemas -> Celular.decir(jugador, "Aprendido. Tómale otra foto a la puerta de cada casa que tenga uno", false));
    }

    private void laCasa(ServerLevel nivel, BlockPos lugar, Mueble mueble) {
        String mundo = nivel.dimension().location().toString();
        List<Explorador.Tramo> calles = datos.caminos().tramos().stream().filter(tramo -> tramo[0].mundo().equals(mundo))
                .map(tramo -> new Explorador.Tramo(donde(tramo[0]), donde(tramo[1]), datos.caminos().ancho(tramo[0].nombre(), tramo[1].nombre()))).toList();
        Casa conocida = conocida(mundo, lugar, mueble);
        Explorador.Hallazgo hallazgo = null;
        try {
            hallazgo = new Explorador(new VistaDelJuego(nivel), mundo, calles).mirar(new Vista.Bloque(lugar.getX(), abajo(nivel, lugar, mueble), lugar.getZ()));
            avisos.addAll(hallazgo.avisos());
        } catch (IllegalStateException noSeEntiende) {
            avisos.add(noSeEntiende.getMessage());
        }
        Casa casa = hallazgo == null ? conocida : hallazgo.casa();
        if (casa == null) {
            return;
        }
        contar(casa, hallazgo == null ? 0 : hallazgo.paraGuardar());
        if (conocida == null) {
            if (hallazgo != null) {
                Casa nueva = hallazgo.casa();
                opcion(nueva.puertas().isEmpty() ? "Guardar este lugar" : "Guardar esta casa", RedDelCelular.Pide.TEXTO, sugerido(nivel, lugar, nueva),
                        nombre -> Casero.guardarNueva(jugador, nueva, nombre));
            }
            return;
        }
        titulo = conocida.nombre();
        List<String> viven = datos.casas().vivenEn(conocida.id());
        List<String> trabajan = datos.casas().trabajanEn(conocida.id());
        renglones.add(viven.isEmpty() ? "Nadie vive aquí" : "Viven aquí: " + nombres(viven));
        if (!trabajan.isEmpty()) {
            renglones.add("Trabajan aquí: " + nombres(trabajan));
        }
        if (hallazgo != null && !iguales(conocida, hallazgo.casa())) {
            avisos.add("la casa cambió desde la última foto");
            Casa ahora = hallazgo.casa();
            opcion("Poner al día lo que hay adentro", RedDelCelular.Pide.NADA, "", nada -> Casero.actualizar(jugador, conocida, ahora));
        }
        String exacto = mueble.tipo() == Mueble.Tipo.CAMA ? punto(conocida, "cama", conocida.camas(), lugar)
                : mueble.tipo() == Mueble.Tipo.PUESTO ? punto(conocida, "puesto", conocida.puestos(), lugar) : null;
        if (conocida.cupo() > 0) {
            opcion(exacto != null && mueble.tipo() == Mueble.Tipo.CAMA ? "Que duerma en esta cama…" : "Que viva aquí…", RedDelCelular.Pide.VECINO, "",
                    npc -> Casero.mudar(jugador, npc, conocida, false, mueble.tipo() == Mueble.Tipo.CAMA ? exacto : null));
        }
        if (!conocida.puestos().isEmpty()) {
            opcion(exacto != null && mueble.tipo() == Mueble.Tipo.PUESTO ? "Que trabaje en este puesto…" : "Que trabaje aquí…", RedDelCelular.Pide.VECINO, "",
                    npc -> Casero.mudar(jugador, npc, conocida, true, mueble.tipo() == Mueble.Tipo.PUESTO ? exacto : null));
        }
        opcion("Cambiarle el nombre", RedDelCelular.Pide.TEXTO, conocida.seLlama() == null ? "" : conocida.seLlama(),
                nombre -> Casero.nombrar(jugador, conocida, nombre));
        opcion("Que ya no sea una casa", RedDelCelular.Pide.CONFIRMAR, "", nada -> Casero.borrar(jugador, conocida));
    }

    private static Casa.Lugar donde(Punto punto) {
        return new Casa.Lugar(punto.x(), punto.y(), punto.z());
    }

    /** De una puerta, su mitad de abajo. */
    private static int abajo(ServerLevel nivel, BlockPos lugar, Mueble mueble) {
        Mueble debajo = Reconocedor.queEs(nivel, lugar.below());
        return mueble.tipo() == Mueble.Tipo.PUERTA && debajo != null && debajo.esPuerta() ? lugar.getY() - 1 : lugar.getY();
    }

    /** La que tiene esa puerta o ese mueble, aunque sus paredes hayan cambiado. */
    private Casa conocida(String mundo, BlockPos lugar, Mueble mueble) {
        List<Casa> deAqui = datos.casas().todas().values().stream().filter(casa -> casa.mundo().equals(mundo)).toList();
        if (mueble.esPuerta()) {
            for (Casa casa : deAqui) {
                if (casa.puertas().stream().anyMatch(puerta -> Math.hypot(puerta.en().x() - lugar.getX() - 0.5, puerta.en().z() - lugar.getZ() - 0.5) < 1.2
                        && Math.abs(puerta.en().y() - lugar.getY()) < 2)) {
                    return casa;
                }
            }
        }
        return deAqui.stream().filter(casa -> casa.caja() != null && casa.caja().tiene(lugar.getX() + 0.5, lugar.getY() + 0.5, lugar.getZ() + 0.5))
                .findFirst().orElse(null);
    }

    private static boolean iguales(Casa una, Casa otra) {
        return lugares(una.camas()).equals(lugares(otra.camas())) && lugares(una.asientos()).equals(lugares(otra.asientos()))
                && lugares(una.puestos()).equals(lugares(otra.puestos())) && lugares(una.puertas()).equals(lugares(otra.puertas()));
    }

    private static java.util.Set<Casa.Lugar> lugares(List<Casa.Sitio> sitios) {
        return sitios.stream().map(Casa.Sitio::en).collect(Collectors.toSet());
    }

    private static String punto(Casa casa, String cual, List<Casa.Sitio> sitios, BlockPos lugar) {
        int mejor = -1;
        double menor = 2.6;
        for (int i = 0; i < sitios.size(); i++) {
            double distancia = lugar.getCenter().distanceTo(new Vec3(sitios.get(i).en().x(), sitios.get(i).en().y() + 0.5, sitios.get(i).en().z()));
            if (distancia < menor) {
                menor = distancia;
                mejor = i;
            }
        }
        return mejor < 0 ? null : casa.punto(cual, mejor);
    }

    private void contar(Casa casa, int cofres) {
        List<String> tiene = new ArrayList<>();
        sumar(tiene, casa.camas().size(), "cama", "camas");
        sumar(tiene, casa.asientos().size(), "asiento", "asientos");
        sumar(tiene, casa.puestos().size(), "puesto de trabajo", "puestos de trabajo");
        sumar(tiene, cofres, "lugar para guardar", "lugares para guardar");
        sumar(tiene, casa.puertas().size(), "salida", "salidas");
        renglones.add(tiene.isEmpty() ? "Está vacío" : "Aquí hay " + String.join(", ", tiene));
        String oficios = casa.puestos().stream().map(Casa.Sitio::de).filter(java.util.Objects::nonNull).distinct().collect(Collectors.joining(", "));
        if (!oficios.isEmpty()) {
            renglones.add("Se puede trabajar de: " + oficios);
        }
    }

    private static void sumar(List<String> tiene, int cuantos, String uno, String varios) {
        if (cuantos > 0) {
            tiene.add(cuantos + " " + (cuantos == 1 ? uno : varios));
        }
    }

    private static String nombres(List<String> ids) {
        return ids.stream().map(Casero::nombre).collect(Collectors.joining(", "));
    }

    /** Lo que diga un letrero junto a la puerta, o el siguiente número. */
    private String sugerido(ServerLevel nivel, BlockPos lugar, Casa casa) {
        for (BlockPos cerca : BlockPos.withinManhattan(lugar, LETRERO_CERCA, LETRERO_CERCA, LETRERO_CERCA)) {
            String dice = loQueDice(nivel, cerca);
            if (!dice.isEmpty()) {
                return dice;
            }
        }
        String que = casa.cupo() > 0 || casa.puestos().isEmpty() ? "Casa" : "Taller";
        int cual = 1;
        while (datos.casas().todas().containsKey(que.toLowerCase() + "_" + cual)) {
            cual++;
        }
        return (que.equals("Casa") ? "la " : "el ") + que + " " + cual;
    }

    private static String loQueDice(ServerLevel nivel, BlockPos lugar) {
        if (!nivel.isLoaded(lugar) || !(nivel.getBlockEntity(lugar) instanceof SignBlockEntity letrero)) {
            return "";
        }
        return java.util.Arrays.stream(letrero.getFrontText().getMessages(false)).map(uno -> uno.getString().strip()).filter(uno -> !uno.isEmpty())
                .collect(Collectors.joining(" "));
    }
}

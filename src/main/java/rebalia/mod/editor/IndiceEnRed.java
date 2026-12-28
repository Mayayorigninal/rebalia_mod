package rebalia.mod.editor;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import rebalia.mod.apariencia.Prenda;
import rebalia.mod.datos.Indice;
import rebalia.mod.datos.Punto;
import rebalia.mod.entidad.AparienciaEnRed;

/** Cómo viaja a la ventana del editor la lista de todo lo que hay en la carpeta del servidor. */
final class IndiceEnRed {
    private static final int CUANTOS = 20_000;

    private IndiceEnRed() {
    }

    static void escribir(RegistryFriendlyByteBuf salida, Indice indice) {
        escribirPersonas(salida, indice.npcs());
        for (List<Indice.Suelto> grupo : List.of(indice.agendas(), indice.dias(), indice.dialogos(), indice.repertorios(),
                indice.tiendas(), indice.cartas(), indice.valores(), indice.fes(), indice.casas())) {
            salida.writeCollection(grupo, (buf, suelto) -> {
                buf.writeUtf(suelto.id());
                buf.writeUtf(suelto.archivo());
                buf.writeVarInt(suelto.usos());
                buf.writeCollection(suelto.apodos(), (otro, apodo) -> otro.writeUtf(apodo));
            });
        }
        salida.writeCollection(indice.puntos(), (buf, punto) -> {
            buf.writeUtf(punto.nombre());
            buf.writeUtf(punto.mundo());
            buf.writeDouble(punto.x());
            buf.writeDouble(punto.y());
            buf.writeDouble(punto.z());
        });
        salida.writeCollection(indice.prendas(), (buf, una) -> {
            buf.writeUtf(una.id());
            buf.writeUtf(una.archivo());
            buf.writeUtf(una.nombre());
            buf.writeEnum(una.tipo());
            buf.writeUtf(una.genero());
            buf.writeCollection(una.etiquetas(), (otro, etiqueta) -> otro.writeUtf(etiqueta));
            buf.writeUtf(una.autor());
            buf.writeUtf(una.huella());
            buf.writeBoolean(una.delgada());
        });
        escribirPersonas(salida, indice.apariencias());
    }

    static Indice leer(RegistryFriendlyByteBuf entrada) {
        List<Indice.Persona> npcs = leerPersonas(entrada);
        List<List<Indice.Suelto>> grupos = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grupos.add(entrada.readList(buf -> new Indice.Suelto(buf.readUtf(), buf.readUtf(), buf.readVarInt(),
                    buf.readList(otro -> otro.readUtf()))));
        }
        return new Indice(npcs, grupos.get(0), grupos.get(1), grupos.get(2), grupos.get(3), grupos.get(4), grupos.get(5), grupos.get(6), grupos.get(7), grupos.get(8),
                entrada.readList(buf -> new Punto(buf.readUtf(),
                buf.readUtf(), buf.readDouble(), buf.readDouble(), buf.readDouble(), Float.NaN, 0, false)),
                entrada.readList(buf -> new Prenda(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readEnum(Prenda.Tipo.class), buf.readUtf(),
                        buf.readList(otro -> otro.readUtf()), buf.readUtf(), buf.readUtf(), buf.readBoolean())), leerPersonas(entrada));
    }

    private static void escribirPersonas(RegistryFriendlyByteBuf salida, List<Indice.Persona> personas) {
        salida.writeCollection(personas, (buf, npc) -> {
            buf.writeUtf(npc.id());
            buf.writeUtf(npc.archivo());
            buf.writeUtf(npc.nombre());
            buf.writeUtf(npc.titulo());
            buf.writeBoolean(npc.apariencia() != null);
            if (npc.apariencia() != null) {
                AparienciaEnRed.CODEC.encode(salida, npc.apariencia());
            }
        });
    }

    private static List<Indice.Persona> leerPersonas(RegistryFriendlyByteBuf entrada) {
        List<Indice.Persona> personas = new ArrayList<>();
        for (int quedan = cuantos(entrada); quedan > 0; quedan--) {
            personas.add(new Indice.Persona(entrada.readUtf(), entrada.readUtf(), entrada.readUtf(), entrada.readUtf(),
                    entrada.readBoolean() ? AparienciaEnRed.CODEC.decode(entrada) : null));
        }
        return personas;
    }

    private static int cuantos(RegistryFriendlyByteBuf entrada) {
        return Math.min(entrada.readVarInt(), CUANTOS);
    }
}

package rebalia.mod.social;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;

/** Lo que se publicó y lo que se escribieron, guardado en el mundo. Las fotos van aparte, en rebalia_mod/fotos, una por archivo. */
public final class Almacen extends SavedData {
    private static final Logger REGISTRO = LogUtils.getLogger();
    private static final String DENTRO = "celulares";
    private static final long MEGA = 1_000_000;

    private static final Codec<Adjunto> ADJUNTO = RecordCodecBuilder.create(campos -> campos.group(
            Codec.INT.fieldOf("album").forGetter(Adjunto::album), Codec.INT.fieldOf("cuadros").forGetter(Adjunto::cuadros),
            Codec.INT.fieldOf("por_segundo").forGetter(Adjunto::porSegundo), Codec.INT.fieldOf("ancho").forGetter(Adjunto::ancho),
            Codec.INT.fieldOf("alto").forGetter(Adjunto::alto), Codec.INT.fieldOf("peso").forGetter(Adjunto::peso)).apply(campos, Adjunto::new));
    private static final Codec<Autor> AUTOR = RecordCodecBuilder.create(campos -> campos.group(
            Codec.STRING.fieldOf("quien").forGetter(Autor::quien), Codec.STRING.fieldOf("nombre").forGetter(Autor::nombre)).apply(campos, Autor::new));
    private static final Codec<Muro.Comentario> COMENTARIO = RecordCodecBuilder.create(campos -> campos.group(
            Codec.INT.fieldOf("id").forGetter(Muro.Comentario::id), AUTOR.fieldOf("autor").forGetter(Muro.Comentario::autor),
            Codec.STRING.fieldOf("texto").forGetter(Muro.Comentario::texto), Codec.LONG.fieldOf("cuando").forGetter(Muro.Comentario::cuando))
            .apply(campos, Muro.Comentario::new));
    private static final Codec<Muro.Entrada> ENTRADA = RecordCodecBuilder.create(campos -> campos.group(
            Codec.INT.fieldOf("id").forGetter(Muro.Entrada::id), AUTOR.fieldOf("autor").forGetter(Muro.Entrada::autor),
            Codec.STRING.fieldOf("texto").forGetter(Muro.Entrada::texto), Codec.LONG.fieldOf("cuando").forGetter(Muro.Entrada::cuando),
            ADJUNTO.optionalFieldOf("adjunto", Adjunto.NINGUNO).forGetter(Muro.Entrada::adjunto),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("reacciones").forGetter(Muro.Entrada::reacciones),
            COMENTARIO.listOf().fieldOf("comentarios").forGetter(Muro.Entrada::comentarios),
            Codec.INT.fieldOf("siguiente").forGetter(Muro.Entrada::siguiente)).apply(campos, Muro.Entrada::new));
    private static final Codec<Conversaciones.Mensaje> MENSAJE = RecordCodecBuilder.create(campos -> campos.group(
            UUIDUtil.STRING_CODEC.fieldOf("de").forGetter(Conversaciones.Mensaje::de), Codec.STRING.fieldOf("texto").forGetter(Conversaciones.Mensaje::texto),
            Codec.LONG.fieldOf("cuando").forGetter(Conversaciones.Mensaje::cuando),
            ADJUNTO.optionalFieldOf("adjunto", Adjunto.NINGUNO).forGetter(Conversaciones.Mensaje::adjunto)).apply(campos, Conversaciones.Mensaje::new));
    private static final Codec<Conversaciones.Platica> PLATICA = RecordCodecBuilder.create(campos -> campos.group(
            MENSAJE.listOf().fieldOf("mensajes").forGetter(Conversaciones.Platica::mensajes),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).fieldOf("sin_leer").forGetter(Conversaciones.Platica::sinLeer))
            .apply(campos, Conversaciones.Platica::new));
    private static final Codec<Almacen> TODO = RecordCodecBuilder.create(campos -> campos.group(
            ENTRADA.listOf().fieldOf("publicaciones").forGetter(uno -> uno.muro.todas()),
            Codec.INT.fieldOf("siguiente").forGetter(uno -> uno.muro.siguiente()),
            Codec.unboundedMap(Codec.STRING, PLATICA).fieldOf("platicas").forGetter(uno -> uno.conversaciones.todas()),
            Codec.INT.fieldOf("albumes").forGetter(uno -> uno.albumes)).apply(campos, Almacen::new));

    private final Muro muro;
    private final Conversaciones conversaciones;
    private int albumes;
    private Path carpeta;

    private Almacen(List<Muro.Entrada> publicaciones, int siguiente, Map<String, Conversaciones.Platica> platicas, int albumes) {
        this.muro = new Muro(publicaciones, siguiente);
        this.conversaciones = new Conversaciones(platicas);
        this.albumes = albumes;
    }

    /** Al revés que {@link #save}. */
    public static Almacen leer(CompoundTag etiqueta) {
        return TODO.parse(NbtOps.INSTANCE, etiqueta.get(DENTRO)).getOrThrow();
    }

    public static Almacen de(MinecraftServer servidor) {
        var fabrica = new SavedData.Factory<>(() -> new Almacen(List.of(), 1, Map.of(), 0), (etiqueta, registros) -> leer(etiqueta));
        Almacen almacen = servidor.overworld().getDataStorage().computeIfAbsent(fabrica, RebaliaMod.ID + "_celulares");
        if (almacen.carpeta == null) {
            almacen.carpeta = servidor.getWorldPath(LevelResource.ROOT).resolve(RebaliaMod.ID).resolve("fotos");
            almacen.tirarLasSueltas();
        }
        return almacen;
    }

    @Override
    public CompoundTag save(CompoundTag etiqueta, HolderLookup.Provider registros) {
        etiqueta.put(DENTRO, TODO.encodeStart(NbtOps.INSTANCE, this).getOrThrow());
        return etiqueta;
    }

    public Muro muro() {
        return muro;
    }

    public Conversaciones conversaciones() {
        return conversaciones;
    }

    // ---- Fotos ----

    int nuevoAlbum() {
        setDirty();
        return ++albumes;
    }

    Path archivo(int album, boolean miniatura) {
        return carpeta.resolve(album + (miniatura ? "_chica.jpg" : ".album"));
    }

    /** Quita lo más viejo si ya no cabe. */
    void recortar() {
        long bytes = Ajustes.ESPACIO_DE_FOTOS.get() * MEGA;
        muro.recortar(Ajustes.PUBLICACIONES.get(), bytes).forEach(entrada -> tirar(entrada.adjunto().album()));
        conversaciones.recortar(bytes).forEach(this::tirar);
        setDirty();
    }

    void tirar(int album) {
        if (album != 0) {
            Path entera = archivo(album, false);
            Path chica = archivo(album, true);
            Util.ioPool().execute(() -> {
                borrar(entera);
                borrar(chica);
            });
        }
    }

    private static void borrar(Path archivo) {
        try {
            Files.deleteIfExists(archivo);
        } catch (IOException error) {
            REGISTRO.warn("No se pudo borrar la foto {}", archivo, error);
        }
    }

    /** Si el servidor se cayó, puede haber fotos de algo que no alcanzó a guardarse. Su número se va a volver a usar. */
    private void tirarLasSueltas() {
        if (!Files.isDirectory(carpeta)) {
            return;
        }
        Set<Integer> usadas = new HashSet<>();
        muro.todas().forEach(entrada -> usadas.add(entrada.adjunto().album()));
        conversaciones.todas().values().forEach(platica -> platica.mensajes().forEach(mensaje -> usadas.add(mensaje.adjunto().album())));
        try (Stream<Path> archivos = Files.list(carpeta)) {
            archivos.filter(archivo -> {
                String nombre = archivo.getFileName().toString();
                return nombre.matches("\\d{1,9}(_chica\\.jpg|\\.album)") && !usadas.contains(Integer.parseInt(nombre.replaceAll("\\D.*", "")));
            }).toList().forEach(Almacen::borrar);
        } catch (IOException error) {
            REGISTRO.warn("No se pudo revisar {}", carpeta, error);
        }
    }
}

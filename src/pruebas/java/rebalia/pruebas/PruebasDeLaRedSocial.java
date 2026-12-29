package rebalia.pruebas;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.Registros;
import rebalia.mod.celular.Celular;
import rebalia.mod.celular.RedDelCelular;
import rebalia.mod.llamadas.Fase;
import rebalia.mod.llamadas.RedDeLlamadas;
import rebalia.mod.llamadas.Telefonista;
import rebalia.mod.llamadas.Video;
import rebalia.mod.social.Album;
import rebalia.mod.social.Almacen;
import rebalia.mod.social.Autor;
import rebalia.mod.social.Mensajero;
import rebalia.mod.social.Publicador;
import rebalia.mod.social.RedDeFotos;
import rebalia.mod.social.RedDeMensajes;
import rebalia.mod.social.RedSocial;
import rebalia.mod.social.RedSocial.Quienes;
import rebalia.mod.social.RedSocial.Reaccion;
import rebalia.mod.social.Subidas;
import rebalia.mod.social.Vecindario;

/** El celular de cualquier jugador: la red social, los mensajes, el banco y las llamadas. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeLaRedSocial {
    private static final String PATIO = "patio";

    private PruebasDeLaRedSocial() {
    }

    static byte[] jpeg(int ancho, int alto) {
        var imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < ancho; x++) {
            for (int y = 0; y < alto; y++) {
                imagen.setRGB(x, y, x * 7919 ^ y * 104_729);
            }
        }
        var salida = new ByteArrayOutputStream();
        try {
            ImageIO.write(imagen, "jpg", salida);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        return salida.toByteArray();
    }

    private static Escenario conVecinas(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", "puntos:\n  uno: {en: @11.5,11.5, mira: 0}\n  dos: {en: @14.5,11.5, mira: 0}\n");
        escenario.escribir("npcs/nora.yml", "nombre: Nora\ntipo: aldeano\nagenda: [{hora: 6:00, hacer: esperar, en: uno}]\n");
        escenario.escribir("npcs/lola.yml", "nombre: Lola\ntipo: aldeano\nedad: 9\nagenda: [{hora: 6:00, hacer: esperar, en: dos}]\n");
        escenario.cargar();
        escenario.poblacion().mentes().olvidarTodo(escenario.poblacion());
        Subidas.olvidarTodo();
        Mensajero.olvidarTodo();
        Vecindario.olvidarTodo();
        return escenario;
    }

    private static JugadorFalso conCelular(Escenario escenario, double x) {
        JugadorFalso jugador = escenario.jugador(x, 13.5);
        jugador.getInventory().clearContent();
        jugador.getInventory().add(Registros.CELULAR.toStack());
        return jugador;
    }

    private static <T> T llego(GameTestHelper prueba, JugadorFalso jugador, Class<T> clase) {
        T mensaje = jugador.ultimo(clase);
        prueba.assertTrue(mensaje != null, "No llegó " + clase.getSimpleName() + ": " + jugador.delEditor);
        return mensaje;
    }

    /** Sube la miniatura y los cuadros como lo haría el celular, en pedazos. */
    private static void subir(JugadorFalso jugador, UUID para, String texto, int porSegundo, byte[]... imagenes) {
        jugador.delEditor.clear();
        Subidas.empezar(jugador, new RedDeFotos.Empezar(7, para, texto, Arrays.stream(imagenes).map(una -> una.length).toList(), porSegundo));
        var todo = new ByteArrayOutputStream();
        Arrays.stream(imagenes).forEach(todo::writeBytes);
        byte[] bytes = todo.toByteArray();
        for (int van = 0; van < bytes.length; van += RedDeFotos.PEDAZO) {
            Subidas.pedazo(jugador, new RedDeFotos.Pedazo(7, Arrays.copyOfRange(bytes, van, Math.min(bytes.length, van + RedDeFotos.PEDAZO))));
        }
    }

    private static byte[] bajado(JugadorFalso jugador, int album) {
        jugador.leer();
        var todo = new ByteArrayOutputStream();
        jugador.delEditor.stream().filter(RedDeFotos.Trozo.class::isInstance).map(RedDeFotos.Trozo.class::cast)
                .filter(uno -> uno.album() == album && !uno.miniatura()).forEach(uno -> todo.writeBytes(uno.datos()));
        return todo.toByteArray();
    }

    /** Una foto y un video llegan enteros a otro jugador, que reacciona y comenta; y cada quien borra solo lo suyo. */
    @GameTest(template = PATIO, batch = "red_social", timeoutTicks = 400)
    public static void unaFotoSePublica(GameTestHelper prueba) {
        var escenario = conVecinas(prueba);
        var ana = conCelular(escenario, 11.5);
        var beto = conCelular(escenario, 13.5);
        int[] publicacion = new int[2];
        byte[] cuadro = jpeg(120, 240);
        prueba.startSequence()
                .thenExecute(() -> subir(ana, RedDeFotos.PARA_TODOS, "Mi §ccasa\nnueva", 10, jpeg(30, 60), cuadro, cuadro, cuadro))
                .thenWaitUntil(() -> prueba.assertTrue(llego(prueba, ana, RedDeFotos.Respuesta.class).bien(), "" + ana.delEditor))
                .thenExecute(() -> {
                    Publicador.muro(beto, 0, Quienes.JUGADORES.ordinal());
                    var post = llego(prueba, beto, RedSocial.Hoja.class).publicaciones().getFirst();
                    prueba.assertFalse(post.texto().contains("§") || post.texto().contains("\n"), post.texto());
                    prueba.assertTrue(post.adjunto().esVideo() && post.adjunto().cuadros() == 3 && post.adjunto().alto() == 240, "" + post);
                    prueba.assertFalse(post.sePuedeBorrar(), "Es de otra persona");
                    publicacion[0] = post.id();
                    publicacion[1] = post.adjunto().album();
                    Subidas.traer(beto, new RedDeFotos.Traer(post.adjunto().album(), false));
                })
                .thenWaitUntil(() -> {
                    byte[] todo = bajado(beto, publicacion[1]);
                    prueba.assertTrue(todo.length > 0 && Album.separar(todo).size() == 3, "Aún no llega: " + todo.length);
                })
                .thenExecute(() -> {
                    ana.delEditor.clear();
                    Publicador.reaccionar(beto, publicacion[0], Reaccion.RISA.ordinal());
                    prueba.assertValueEqual(llego(prueba, ana, RedSocial.Novedad.class).reaccion(), Reaccion.RISA.ordinal(), "aviso");
                    prueba.assertValueEqual(llego(prueba, beto, RedSocial.Cambio.class).publicacion().cuentas().mia(), Reaccion.RISA.ordinal(), "la suya");
                    Publicador.comentar(beto, publicacion[0], "¡Qué bonita!");
                    var comentario = llego(prueba, beto, RedSocial.Comentarios.class).todos().getFirst();
                    prueba.assertTrue(comentario.sePuedeBorrar(), "El suyo sí");
                    Publicador.borrar(beto, publicacion[0], 0);
                    prueba.assertTrue(Almacen.de(prueba.getLevel().getServer()).muro().una(publicacion[0]) != null, "Borró lo de otra persona");
                    Publicador.reaccionar(beto, 99_999, 0);
                    prueba.assertValueEqual(llego(prueba, beto, RedSocial.SeFue.class).publicacion(), 99_999, "la que no existe");
                    // Sin esperar no publica otra.
                    subir(ana, RedDeFotos.PARA_TODOS, "otra", 0);
                    prueba.assertFalse(llego(prueba, ana, RedDeFotos.Respuesta.class).bien(), "No esperó");
                    Publicador.borrar(ana, publicacion[0], 0);
                    prueba.assertTrue(Almacen.de(prueba.getLevel().getServer()).muro().una(publicacion[0]) == null, "No se borró");
                    beto.delEditor.clear();
                    Subidas.traer(beto, new RedDeFotos.Traer(publicacion[1], false));
                })
                .thenWaitUntil(() -> prueba.assertValueEqual(llego(prueba, beto, RedDeFotos.Trozo.class).total(), 0, "lo borrado ya no se baja"))
                .thenSucceed();
    }

    @GameTest(template = PATIO, batch = "foto_mala", timeoutTicks = 200)
    public static void loQueNoEsUnaFotoNoSePublica(GameTestHelper prueba) {
        var escenario = conVecinas(prueba);
        var ana = conCelular(escenario, 11.5);
        var sin = escenario.jugador(13.5, 13.5);
        sin.getInventory().clearContent();
        int antes = Almacen.de(prueba.getLevel().getServer()).muro().todas().size();
        subir(sin, RedDeFotos.PARA_TODOS, "hola", 0);
        prueba.assertValueEqual(llego(prueba, sin, RedDeFotos.Respuesta.class).dicho(), Celular.SIN_CELULAR, "sin celular");
        subir(ana, RedDeFotos.PARA_TODOS, "", 0);
        prueba.assertFalse(llego(prueba, ana, RedDeFotos.Respuesta.class).bien(), "Publicó nada");
        subir(ana, RedDeFotos.PARA_TODOS, "", 0, new byte[10], new byte[RedDeFotos.PESO_DE_UN_CUADRO + 1]);
        prueba.assertFalse(llego(prueba, ana, RedDeFotos.Respuesta.class).bien(), "Pesaba de más");
        subir(ana, RedDeFotos.PARA_TODOS, "", 0, jpeg(10, 10), new byte[500]);
        prueba.succeedWhen(() -> {
            prueba.assertFalse(llego(prueba, ana, RedDeFotos.Respuesta.class).bien(), "La aceptó");
            prueba.assertValueEqual(Almacen.de(prueba.getLevel().getServer()).muro().todas().size(), antes, "publicaciones");
        });
    }

    /** Lo que se escribe a quien no está lo encuentra al volver, y nadie más ve la foto. */
    @GameTest(template = PATIO, batch = "mensajes_del_celular", timeoutTicks = 300)
    public static void losMensajesEsperan(GameTestHelper prueba) {
        var escenario = conVecinas(prueba);
        var ana = conCelular(escenario, 11.5);
        var beto = conCelular(escenario, 13.5);
        var caro = conCelular(escenario, 15.5);
        int[] album = new int[1];
        prueba.startSequence()
                .thenExecute(() -> {
                    Mensajero.escribir(ana, beto.getUUID(), "¿Vienes?");
                    prueba.assertValueEqual(llego(prueba, beto, RedDeMensajes.Llego.class).mensaje().texto(), "¿Vienes?", "lo que llegó");
                    prueba.assertTrue(llego(prueba, ana, RedDeMensajes.Llego.class).mensaje().mio(), "El suyo");
                    Mensajero.platica(beto, ana.getUUID());
                    beto.desconectar();
                    subir(ana, beto.getUUID(), "Mira", 0, jpeg(10, 10), jpeg(100, 100));
                })
                .thenWaitUntil(() -> prueba.assertTrue(llego(prueba, ana, RedDeFotos.Respuesta.class).bien(), "" + ana.delEditor))
                .thenExecute(() -> {
                    var vuelve = escenario.jugadorQueVuelve(beto.getGameProfile().getName(), 13.5, 13.5);
                    prueba.assertValueEqual(llego(prueba, vuelve, RedDeMensajes.SinLeer.class).cuantos(), 1, "sin leer");
                    Mensajero.contactos(vuelve);
                    var contacto = llego(prueba, vuelve, RedDeMensajes.Contactos.class).todos().getFirst();
                    prueba.assertTrue(contacto.quien().equals(ana.getUUID()) && contacto.conectado() && contacto.sinLeer() == 1, "" + contacto);
                    Mensajero.platica(vuelve, ana.getUUID());
                    var ultimo = llego(prueba, vuelve, RedDeMensajes.Platica.class).mensajes().getLast();
                    prueba.assertTrue(ultimo.adjunto().hay() && !ultimo.mio(), "" + ultimo);
                    album[0] = ultimo.adjunto().album();
                    Subidas.traer(vuelve, new RedDeFotos.Traer(album[0], true));
                    Subidas.traer(caro, new RedDeFotos.Traer(album[0], true));
                })
                .thenWaitUntil(() -> prueba.assertValueEqual(llego(prueba, caro, RedDeFotos.Trozo.class).total(), 0, "Caro no la ve"))
                .thenSucceed();
    }

    /** Nora publica y contesta, Lola no porque es una niña, y con el filtro se deja de ver a los vecinos. */
    @GameTest(template = PATIO, batch = "vecinos_en_la_red", timeoutTicks = 100)
    public static void losVecinosPublicanYComentan(GameTestHelper prueba) {
        var escenario = conVecinas(prueba);
        var ana = conCelular(escenario, 11.5);
        prueba.runAfterDelay(10, () -> {
            var servidor = prueba.getLevel().getServer();
            // Otra prueba pudo dejar algo de Nora, y nadie publica dos veces seguidas.
            Almacen.de(servidor).muro().todas().forEach(una -> Almacen.de(servidor).muro().borrar(una.id()));
            var suya = Vecindario.publicaAlguien(servidor);
            prueba.assertTrue(suya != null, "Nadie publicó");
            prueba.assertValueEqual(suya.autor().nombre(), "Nora", "quién publicó");
            prueba.assertFalse(suya.texto().contains("{"), suya.texto());
            prueba.assertTrue(Vecindario.publicaAlguien(servidor) == null, "La misma no publica dos veces seguidas");
            subir(ana, RedDeFotos.PARA_TODOS, "Hola a todos", 0);
            prueba.assertTrue(llego(prueba, ana, RedDeFotos.Respuesta.class).bien(), "" + ana.delEditor);
            var deAna = Almacen.de(servidor).muro().hoja(0, autor -> !autor.esVecino(), 1).getFirst();
            for (int i = 0; i < 20 && deAna.cuantosComentan(true) == 0; i++) {
                Vecindario.contestar(servidor, escenario.poblacion().vecino("nora"), deAna);
            }
            prueba.assertTrue(deAna.cuantosComentan(true) == 1 && deAna.reacciones().size() == 1, "No contestó: " + deAna.reacciones());
            prueba.assertTrue(llego(prueba, ana, RedSocial.Novedad.class).esVecino(), "No avisa que es de un vecino");
            Publicador.muro(ana, 0, Quienes.VECINOS.ordinal());
            prueba.assertTrue(llego(prueba, ana, RedSocial.Hoja.class).publicaciones().getFirst().firma().cara().isPresent(), "Sin cara");
            Publicador.muro(ana, 0, Quienes.JUGADORES.ordinal());
            var solo = llego(prueba, ana, RedSocial.Hoja.class).publicaciones();
            prueba.assertTrue(solo.stream().allMatch(una -> una.firma().cara().isEmpty()), "El filtro no filtra");
            prueba.assertValueEqual(solo.getFirst().cuentas().deVecinos(), 1, "comentarios de vecinos, aparte");
            Ajustes.RED_SOCIAL.set(false);
            Publicador.muro(ana, 0, 0);
            Ajustes.RED_SOCIAL.set(true);
            prueba.assertFalse(llego(prueba, ana, RedSocial.Hoja.class).encendida(), "Estaba apagada");
            prueba.succeed();
        });
    }

    /** Cualquiera lo prende, sin permiso para editar, y manda dinero de su cuenta sin crear ni perder nada. */
    @GameTest(template = PATIO, batch = "banco_del_celular", timeoutTicks = 100)
    public static void elBanco(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "12:00");
        escenario.escribir("caminos/patio.yml", "puntos:\n  centro: {en: @11.5,11.5, mira: 0}\n");
        escenario.escribir("npcs/nora.yml", "nombre: Nora\nagenda: [{hora: 6:00, hacer: esperar, en: centro}]\ntienda: celulares\n");
        escenario.escribir("tiendas/celulares.yml", "nombre: Celulares\nvende: [{objeto: rebalia_mod:celular, precio: 50}]\n");
        escenario.cargar();
        var ana = PruebasDelMercado.cliente(escenario, 200);
        var beto = PruebasDelMercado.cliente(escenario, 0);
        prueba.runAfterDelay(20, () -> {
            Celular.banco(ana, beto.getGameProfile().getName(), 10);
            prueba.assertTrue(llego(prueba, ana, RedDelCelular.Banco.class).esError(), "Mandó dinero sin celular");
            ana.hablarCon(escenario.cuerpo("nora"));
            ana.tratar("vende 1 rebalia_mod:celular", 1);
            prueba.assertTrue(Celular.lleva(ana), "No se lo vendieron: " + ana.mensajes);
            Ajustes.EDITORES.set(List.of());
            Celular.abrir(ana);
            prueba.assertFalse(llego(prueba, ana, RedDelCelular.Abrir.class).edita(), "Sin permiso no edita");
            Celular.banco(ana, beto.getGameProfile().getName(), 60);
            var banco = llego(prueba, ana, RedDelCelular.Banco.class);
            prueba.assertTrue(!banco.esError() && banco.saldo() == 90, "" + banco);
            for (long mala : new long[] {0, -5, 1000, Long.MAX_VALUE}) {
                Celular.banco(ana, beto.getGameProfile().getName(), mala);
                prueba.assertTrue(llego(prueba, ana, RedDelCelular.Banco.class).esError(), "Dejó mandar " + mala);
            }
            Celular.banco(ana, "NadieConEseNombre", 1);
            prueba.assertTrue(llego(prueba, ana, RedDelCelular.Banco.class).esError(), "Se lo mandó a nadie");
            prueba.assertValueEqual(ana.getData(Registros.CUENTA).saldo(), 90L, "lo que le queda");
        });
        prueba.succeedWhen(() -> prueba.assertValueEqual(beto.getData(Registros.CUENTA).saldo(), 60L, "lo que recibió"));
    }

    private static RedDeLlamadas.Estado estado(GameTestHelper prueba, JugadorFalso jugador, Fase fase) {
        var estado = llego(prueba, jugador, RedDeLlamadas.Estado.class);
        prueba.assertValueEqual(Fase.values()[estado.fase()], fase, "la llamada, " + estado);
        return estado;
    }

    /** Suena, contesta, se ven ligero y real, y al desconectarse uno se le avisa al otro. */
    @GameTest(template = PATIO, batch = "llamada", timeoutTicks = 300)
    public static void unaVideollamada(GameTestHelper prueba) {
        var escenario = conVecinas(prueba);
        var ana = conCelular(escenario, 11.5);
        var beto = conCelular(escenario, 13.5);
        var caro = escenario.jugador(15.5, 13.5);
        caro.getInventory().clearContent();
        byte[] cuadro = jpeg(64, 128);
        prueba.startSequence()
                .thenExecute(() -> {
                    Telefonista.marcar(ana, caro.getUUID());
                    prueba.assertTrue(estado(prueba, ana, Fase.TERMINO).dicho().contains("no lleva su celular"), "Caro no lo lleva");
                    // La pausa entre una llamada y otra va con el reloj de verdad, y aquí el tiempo corre más rápido.
                    Telefonista.olvidarTodo();
                    Telefonista.marcar(ana, beto.getUUID());
                    estado(prueba, ana, Fase.SUENA);
                    var entra = estado(prueba, beto, Fase.ENTRA);
                    // Mientras suena no ve nada de quien llama.
                    Telefonista.poner(ana, new RedDeLlamadas.Poner(true, Video.REAL.ordinal(), ""));
                    Telefonista.cuadro(ana, cuadro);
                    beto.leer();
                    prueba.assertValueEqual(beto.cuadros, 0, "cuadros antes de contestar");
                    Telefonista.contestar(beto, entra.llamada(), true);
                    estado(prueba, ana, Fase.EN_LLAMADA);
                    Telefonista.poner(beto, new RedDeLlamadas.Poner(false, Video.LIGERO.ordinal(), "perro"));
                    var suyo = estado(prueba, ana, Fase.EN_LLAMADA).personas().getLast();
                    prueba.assertTrue(!suyo.microfono() && suyo.filtro().equals("perro"), "" + suyo);
                    // Muy seguidos, solo pasa uno; y lo que no es una imagen, nunca.
                    for (int i = 0; i < 10; i++) {
                        Telefonista.cuadro(ana, cuadro);
                    }
                    Telefonista.cuadro(beto, cuadro);
                    beto.leer();
                    prueba.assertValueEqual(beto.cuadros, 1, "cuadros");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    Telefonista.cuadro(ana, new byte[100]);
                    beto.leer();
                    ana.leer();
                    prueba.assertValueEqual(beto.cuadros, 1, "cuadros");
                    prueba.assertValueEqual(ana.cuadros, 0, "Beto va en ligero");
                    prueba.assertTrue(ana.poses > 5 && beto.poses == 0, "poses: " + ana.poses + " y " + beto.poses);
                    beto.desconectar();
                    prueba.assertTrue(estado(prueba, ana, Fase.TERMINO).dicho().contains("se fue"), "No le dijo por qué");
                })
                .thenSucceed();
    }

    /** Lo que se guarda con el mundo, vuelto a leer, dice lo mismo. */
    @GameTest(template = PATIO, batch = "red_guardada", timeoutTicks = 60)
    public static void loPublicadoSeGuarda(GameTestHelper prueba) {
        var escenario = conVecinas(prueba);
        var ana = conCelular(escenario, 11.5);
        var beto = conCelular(escenario, 13.5);
        subir(ana, RedDeFotos.PARA_TODOS, "Para guardar", 0);
        Mensajero.escribir(ana, beto.getUUID(), "Guárdame");
        var servidor = prueba.getLevel().getServer();
        var post = Almacen.de(servidor).muro().todas().getFirst();
        Publicador.reaccionar(beto, post.id(), Reaccion.ME_ENCANTA.ordinal());
        Publicador.comentar(beto, post.id(), "¡Sí!");
        var otra = Almacen.leer(Almacen.de(servidor).save(new CompoundTag(), prueba.getLevel().registryAccess()));
        var leida = otra.muro().una(post.id());
        prueba.assertValueEqual(leida.texto(), "Para guardar", "texto");
        prueba.assertValueEqual(leida.reacciones(), post.reacciones(), "reacciones");
        prueba.assertValueEqual(leida.comentarios(), post.comentarios(), "comentarios");
        prueba.assertValueEqual(leida.autor(), new Autor(Autor.jugador(ana.getUUID()), ana.getGameProfile().getName()), "autor");
        prueba.assertValueEqual(otra.muro().siguiente(), Almacen.de(servidor).muro().siguiente(), "siguiente");
        prueba.assertValueEqual(otra.conversaciones().sinLeer(beto.getUUID()), Almacen.de(servidor).conversaciones().sinLeer(beto.getUUID()), "sin leer");
        prueba.succeed();
    }
}

package rebalia.pruebas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.Ajustes;
import rebalia.mod.RebaliaMod;
import rebalia.mod.datos.Hora;
import rebalia.mod.entidad.NpcEntity;
import rebalia.mod.poblacion.Archivador;

/** Qué pasa cuando un NPC muere y quién ocupa su lugar. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeMuerte {
    private static final String PATIO = "patio";

    private PruebasDeMuerte() {
    }

    private static Escenario conMarta(GameTestHelper prueba, int dias, String ademas) {
        Ajustes.DIAS_SIN_REEMPLAZO.set(dias);
        var escenario = PruebasDeCombate.deNoche(prueba);
        PruebasDeCombate.vecino(escenario, "marta", "Marta Olmo", "uno", """
                titulo: Panadera
                # Este comentario debe quedarse.
                mortal: sí
                apariencia: {genero: mujer, ropa: panadero}
                dialogo: {a: {texto: 'Soy {npc}.', opciones: [{texto: Bien.}]}}
                """ + ademas);
        escenario.cargar();
        return escenario;
    }

    private static void matar(Escenario escenario) {
        var zombi = PruebasDeCombate.soltar(escenario, EntityType.ZOMBIE, 8.5, 8.5);
        escenario.cuerpo("marta").hurt(escenario.nivel.damageSources().mobAttack(zombi), 100);
        zombi.discard();
    }

    @GameTest(template = PATIO, batch = "relevo", timeoutTicks = 600)
    public static void llegaOtraPersonaConLaMismaFuncion(GameTestHelper prueba) {
        var escenario = conMarta(prueba, 0, "");
        var ana = escenario.jugador(8.5, 9.5);
        prueba.runAfterDelay(40, () -> {
            var antes = escenario.poblacion().vecino("marta").ficha();
            matar(escenario);
            prueba.assertTrue(escenario.poblacion().vecino("marta").falta(), "No quedó como difunta");
            prueba.succeedWhen(() -> {
                NpcEntity cuerpo = escenario.cuerpo("marta");
                prueba.assertTrue(cuerpo != null && cuerpo.isAlive(), "Todavía no llega nadie");
                var ahora = escenario.poblacion().vecino("marta").ficha();
                prueba.assertFalse(ahora.nombre().equals("Marta Olmo"), "Llegó la misma");
                prueba.assertFalse(ahora.apariencia().equals(antes.apariencia()), "Tiene la misma cara");
                prueba.assertTrue(ahora.apariencia().mujer() && ahora.apariencia().ropa().contains("panadero"),
                        "No parece panadera: " + ahora.apariencia());
                prueba.assertValueEqual(ahora.titulo(), "Panadera", "título");
                prueba.assertValueEqual(cuerpo.getHealth(), 20f, "vida");
                prueba.assertTrue(ana.dijeron("Marta Olmo"), "Nadie se enteró: " + ana.mensajes);
                prueba.assertTrue(texto(Archivador.carpeta().resolve("npcs/marta.yml")).contains("# Este comentario debe quedarse."),
                        "Se perdió un comentario");
                try (Stream<Path> copias = Files.walk(Archivador.carpeta().resolve("copias"))) {
                    prueba.assertTrue(copias.filter(Files::isRegularFile).anyMatch(copia -> texto(copia).contains("Marta Olmo")),
                            "No quedó copia de quien era");
                } catch (IOException error) {
                    throw new UncheckedIOException(error);
                }
                Ajustes.DIAS_SIN_REEMPLAZO.set(1);
            });
        });
    }

    private static String texto(Path archivo) {
        try {
            return Files.readString(archivo);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @GameTest(template = PATIO, batch = "vuelve", timeoutTicks = 600)
    public static void tardaLosDiasQueDigaElAjuste(GameTestHelper prueba) {
        var escenario = conMarta(prueba, 1, "al_morir: vuelve\n");
        escenario.jugador(8.5, 9.5);
        prueba.runAfterDelay(40, () -> matar(escenario));
        prueba.runAfterDelay(140, () -> {
            prueba.assertTrue(escenario.cuerpo("marta") == null, "Volvió antes de amanecer");
            escenario.nivel.setDayTime(Hora.aTicks("6:00") + 24000 * (escenario.nivel.getDayTime() / 24000 + 1));
            prueba.succeedWhen(() -> {
                prueba.assertTrue(escenario.cuerpo("marta") != null, "No volvió");
                prueba.assertValueEqual(escenario.poblacion().vecino("marta").ficha().nombre(), "Marta Olmo", "nombre");
            });
        });
    }

    @GameTest(template = PATIO, batch = "nadie", timeoutTicks = 600)
    public static void nadieLlegaHastaQueLoRevivan(GameTestHelper prueba) {
        var escenario = conMarta(prueba, 0, "al_morir: nadie\n");
        var ana = escenario.jugador(8.5, 9.5);
        prueba.runAfterDelay(40, () -> matar(escenario));
        prueba.runAfterDelay(140, () -> {
            prueba.assertTrue(escenario.cuerpo("marta") == null, "Volvió sola");
            escenario.comando(ana, "rebalia npc difuntos");
            prueba.assertTrue(ana.dijeron("Marta Olmo"), "No sale en la lista: " + ana.mensajes);
            escenario.comando(ana, "rebalia npc revivir marta");
            Ajustes.DIAS_SIN_REEMPLAZO.set(1);
            prueba.succeedWhen(() -> prueba.assertTrue(escenario.cuerpo("marta") != null, "No revivió"));
        });
    }

    @GameTest(template = PATIO, batch = "asesino", timeoutTicks = 900)
    public static void quienMataNoSeVaSinMas(GameTestHelper prueba) {
        var escenario = conMarta(prueba, 1, "al_morir: nadie\n");
        PruebasDeCombate.vecino(escenario, "bruno", "Bruno", "dos", "combate: {arma: minecraft:iron_sword}\n");
        escenario.cargar();
        var ana = escenario.jugador(9.5, 8.5);
        ana.setGameMode(GameType.SURVIVAL);
        prueba.runAfterDelay(40, () -> {
            escenario.cuerpo("marta").hurt(escenario.nivel.damageSources().playerAttack(ana), 100);
            prueba.succeedWhen(() -> prueba.assertTrue(ana.getHealth() < ana.getMaxHealth(), "Bruno no hizo nada"));
        });
    }
}

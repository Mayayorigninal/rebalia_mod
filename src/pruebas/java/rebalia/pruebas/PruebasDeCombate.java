package rebalia.pruebas;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rebalia.mod.RebaliaMod;
import rebalia.mod.entidad.Animo;
import rebalia.mod.entidad.NpcEntity;

/** Quién pelea, quién huye y cómo vuelve cada uno a lo suyo. */
@GameTestHolder(RebaliaMod.ID)
@PrefixGameTestTemplate(false)
public final class PruebasDeCombate {
    private static final String PATIO = "patio";
    private static final String ESPADA =
            "combate: {arma: minecraft:iron_sword, armadura: hierro, escudo: sí, ataca: [monstruos], cuida: 14}\n";

    private PruebasDeCombate() {
    }

    /** De noche, para que el sol no haga el trabajo de los guardias. */
    static Escenario deNoche(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "22:00");
        prueba.killAllEntities();
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  uno: {en: @8.5,6.5, mira: 0}
                  dos: {en: @14.5,6.5, mira: 0}
                  lejos: {en: @11.5,3.5, mira: 0}
                caminos:
                  - [uno, dos]
                  - [uno, lejos]
                """);
        return escenario;
    }

    static void vecino(Escenario escenario, String id, String nombre, String en, String ademas) {
        escenario.escribir("npcs/" + id + ".yml", "nombre: " + nombre + "\nagenda: [{hora: 6:00, hacer: esperar, en: " + en + "}]\n" + ademas);
    }

    static Mob soltar(Escenario escenario, EntityType<? extends Mob> tipo, double x, double z) {
        Mob criatura = tipo.create(escenario.nivel);
        Vec3 lugar = escenario.en(x, z);
        criatura.moveTo(lugar.x, lugar.y, lugar.z, 0, 0);
        criatura.setPersistenceRequired();
        if (tipo == EntityType.SKELETON) {
            criatura.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        }
        escenario.nivel.addFreshEntity(criatura);
        return criatura;
    }

    private static boolean enSuPuesto(Escenario escenario, String id, double x, double z) {
        return escenario.estaEn(id, x, z) && escenario.cuerpo(id).caminante().aparte() == null
                && escenario.cuerpo(id).animo() == Animo.TRANQUILO;
    }

    @GameTest(template = PATIO, batch = "guardias", timeoutTicks = 1200)
    public static void dosGuardiasLimpianLaPuertaYVuelven(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        vecino(escenario, "bruno", "Bruno", "uno", "mortal: sí\n" + ESPADA);
        vecino(escenario, "nora", "Nora", "dos", "mortal: sí\n" + ESPADA);
        escenario.cargar();
        escenario.jugador(11.5, 2.5);
        prueba.runAfterDelay(40, () -> {
            for (int i = 0; i < 4; i++) {
                soltar(escenario, EntityType.ZOMBIE, 8.5 + i * 2, 17.5);
            }
        });
        boolean[] seCubrio = new boolean[1];
        prueba.onEachTick(() -> {
            NpcEntity bruno = escenario.cuerpo("bruno");
            seCubrio[0] |= bruno != null && bruno.isBlocking();
        });
        prueba.runAfterDelay(60, () -> prueba.succeedWhen(() -> {
            prueba.assertEntityNotPresent(EntityType.ZOMBIE);
            prueba.assertTrue(enSuPuesto(escenario, "bruno", 8.5, 6.5) && enSuPuesto(escenario, "nora", 14.5, 6.5),
                    "Alguno no volvió a su puesto");
            prueba.assertTrue(seCubrio[0], "Bruno nunca levantó el escudo");
        }));
    }

    @GameTest(template = PATIO, batch = "arquera", timeoutTicks = 900)
    public static void laArqueraNoLeDaAQuienEstaEnMedio(GameTestHelper prueba) {
        dispara(prueba, "minecraft:bow");
    }

    @GameTest(template = PATIO, batch = "ballesta", timeoutTicks = 900)
    public static void conBallestaTampoco(GameTestHelper prueba) {
        dispara(prueba, "minecraft:crossbow");
    }

    private static void dispara(GameTestHelper prueba, String arma) {
        var escenario = deNoche(prueba);
        vecino(escenario, "nora", "Nora", "lejos", "combate: {arma: " + arma + ", ataca: ['minecraft:zombie'], cuida: 20}\n");
        escenario.cargar();
        // Alguien que podría recibir la flecha, justo en la línea de tiro.
        var ana = escenario.jugador(11.5, 7.5);
        ana.setGameMode(GameType.SURVIVAL);
        prueba.runAfterDelay(40, () -> {
            Mob blanco = soltar(escenario, EntityType.ZOMBIE, 11.5, 17.5);
            blanco.setNoAi(true);
            prueba.succeedWhen(() -> {
                prueba.assertFalse(blanco.isAlive(), "El zombi sigue en pie");
                prueba.assertTrue(ana.getHealth() == ana.getMaxHealth(), "Le dio a quien estaba en medio");
                prueba.assertTrue(enSuPuesto(escenario, "nora", 11.5, 3.5), "No volvió a su lugar");
            });
        });
    }

    @GameTest(template = PATIO, batch = "huye", timeoutTicks = 900)
    public static void quienNoPeleaHuyeYLuegoRegresa(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        vecino(escenario, "marta", "Marta", "uno", "sustos: [{por: monstruo, texto: '¡Un zombi, {jugador}!'}, {por: golpe, texto: '¡Ay!'}]\n");
        escenario.cargar();
        var ana = escenario.jugador(6.5, 4.5);
        prueba.runAfterDelay(40, () -> {
            Mob zombi = soltar(escenario, EntityType.ZOMBIE, 8.5, 2.5);
            zombi.setNoAi(true);
            prueba.runAfterDelay(80, () -> {
                prueba.assertTrue(escenario.cuerpo("marta").distanceTo(zombi) > 8, "No se alejó: está a "
                        + escenario.cuerpo("marta").distanceTo(zombi));
                prueba.assertTrue(escenario.cuerpo("marta").animo() != Animo.TRANQUILO, "Está muy tranquila");
                prueba.assertTrue(ana.oidos.stream().anyMatch(uno -> uno.texto().getString().equals("¡Un zombi, Falso0!")),
                        "No gritó: " + ana.oidos);
                zombi.discard();
                prueba.succeedWhen(() -> prueba.assertTrue(enSuPuesto(escenario, "marta", 8.5, 6.5), "No regresó"));
            });
        });
    }

    @GameTest(template = PATIO, batch = "acorralada", timeoutTicks = 900)
    public static void quienNoTieneSalidaSeAgacha(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        vecino(escenario, "marta", "Marta", "uno", "");
        escenario.cargar();
        escenario.jugador(6.5, 4.5);
        prueba.runAfterDelay(40, () -> {
            NpcEntity marta = escenario.cuerpo("marta");
            BlockPos aqui = marta.blockPosition();
            for (BlockPos lugar : BlockPos.betweenClosed(aqui.offset(-1, 0, -1), aqui.offset(1, 0, 1))) {
                if (!lugar.equals(aqui)) {
                    escenario.nivel.setBlockAndUpdate(lugar, Blocks.OAK_FENCE.defaultBlockState());
                }
            }
            Mob zombi = soltar(escenario, EntityType.ZOMBIE, 8.5, 2.5);
            zombi.setNoAi(true);
            prueba.runAfterDelay(100, () -> {
                prueba.assertTrue(marta.blockPosition().equals(aqui), "Se salió de la cerca");
                prueba.assertValueEqual(marta.animo(), Animo.SE_ESCONDE, "Marta");
                zombi.discard();
                prueba.succeedWhen(() -> prueba.assertValueEqual(marta.animo(), Animo.TRANQUILO, "Marta"));
            });
        });
    }

    @GameTest(template = PATIO, batch = "explosion", timeoutTicks = 900)
    public static void unaExplosionEspanta(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        vecino(escenario, "marta", "Marta", "uno", "mortal: sí\n");
        vecino(escenario, "bruno", "Bruno", "dos", ESPADA);
        escenario.cargar();
        escenario.jugador(6.5, 4.5);
        prueba.runAfterDelay(40, () -> {
            Vec3 lugar = escenario.en(11.5, 14.5);
            escenario.nivel.explode(null, lugar.x, lugar.y, lugar.z, 1, Level.ExplosionInteraction.NONE);
            prueba.assertValueEqual(escenario.cuerpo("marta").animo(), Animo.HUYE, "Marta");
            prueba.assertValueEqual(escenario.cuerpo("bruno").animo(), Animo.TRANQUILO, "Bruno, que es guardia,");
            prueba.runAfterDelay(40, () -> {
                prueba.assertFalse(escenario.estaEn("marta", 8.5, 6.5), "No se movió");
                prueba.succeedWhen(() -> prueba.assertTrue(enSuPuesto(escenario, "marta", 8.5, 6.5), "No regresó"));
            });
        });
    }

    @GameTest(template = PATIO, batch = "agresor", timeoutTicks = 900)
    public static void unJugadorQueInsisteEsSuEnemigo(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        vecino(escenario, "marta", "Marta", "uno", "");
        vecino(escenario, "bruno", "Bruno", "dos", ESPADA);
        escenario.cargar();
        var ana = escenario.jugador(9.5, 6.5);
        ana.setGameMode(GameType.SURVIVAL);
        prueba.runAfterDelay(40, () -> {
            for (int golpe = 0; golpe < 3; golpe++) {
                boolean ultimo = golpe == 2;
                prueba.runAfterDelay(golpe * 15L + 1, () -> {
                    NpcEntity marta = escenario.cuerpo("marta");
                    marta.hurt(escenario.nivel.damageSources().playerAttack(ana), 5);
                    prueba.assertTrue(marta.getHealth() == marta.getMaxHealth(), "A Marta nada la lastima y perdió vida");
                    prueba.assertValueEqual(escenario.cuerpo("bruno").animo(), ultimo ? Animo.PELEA : Animo.TRANQUILO, "Bruno");
                });
            }
            prueba.runAfterDelay(40, () -> prueba.succeedWhen(() -> {
                prueba.assertTrue(ana.getHealth() < ana.getMaxHealth() || !ana.isAlive(), "Bruno no la alcanzó");
                // En creativo ya no hay a quién perseguir.
                ana.setGameMode(GameType.CREATIVE);
                prueba.assertTrue(enSuPuesto(escenario, "bruno", 14.5, 6.5), "Bruno no volvió");
            }));
        });
    }

    @GameTest(template = PATIO, batch = "dosgolpes", timeoutTicks = 200)
    public static void cadaGolpeCuentaAunqueNoSeMueva(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        vecino(escenario, "marta", "Marta", "uno", "mortal: sí\n");
        escenario.cargar();
        var ana = escenario.jugador(9.5, 6.5);
        ana.setGameMode(GameType.SURVIVAL);
        for (int golpe = 0; golpe < 2; golpe++) {
            int cual = golpe;
            prueba.runAfterDelay(40 + golpe * 25L, () -> {
                NpcEntity marta = escenario.cuerpo("marta");
                prueba.assertTrue(marta.hurt(escenario.nivel.damageSources().playerAttack(ana), 3), "No le dolió el golpe " + cual);
                prueba.assertValueEqual(marta.animo(), Animo.TRANQUILO, "Marta");
                if (cual == 1) {
                    prueba.succeed();
                }
            });
        }
    }

    @GameTest(template = PATIO, batch = "provocado", timeoutTicks = 600)
    public static void unDialogoPuedeAcabarMal(GameTestHelper prueba) {
        var escenario = deNoche(prueba);
        vecino(escenario, "bruno", "Bruno", "uno", """
                combate: {arma: minecraft:iron_sword}
                dialogo:
                  a: {texto: '¿Qué quieres?', opciones: [{texto: Pelear., hacer: {atacar: sí}, ir_a: b}]}
                  b: {texto: Tú lo pediste., opciones: [{texto: Ups.}]}
                """);
        escenario.cargar();
        var ana = escenario.jugador(8.5, 8.5);
        ana.setGameMode(GameType.SURVIVAL);
        prueba.runAfterDelay(40, () -> {
            ana.hablarCon(escenario.cuerpo("bruno"));
            ana.elegir(0);
            prueba.assertValueEqual(escenario.cuerpo("bruno").animo(), Animo.PELEA, "Bruno");
            prueba.succeedWhen(() -> {
                prueba.assertTrue(ana.ventana == null, "La charla sigue abierta");
                prueba.assertTrue(ana.getHealth() < ana.getMaxHealth(), "No le pegó");
            });
        });
    }

    @GameTest(template = PATIO, batch = "despierta", timeoutTicks = 600)
    public static void quienDuermeSeLevantaSiLePegan(GameTestHelper prueba) {
        var escenario = new Escenario(prueba, "22:00");
        prueba.killAllEntities();
        escenario.casa();
        escenario.escribir("caminos/patio.yml", """
                puntos:
                  cama: @3.5,4.5
                  puerta: @5.5,8.5
                  patio: @5.5,14.5
                caminos:
                  - [cama, puerta, patio]
                """);
        escenario.escribir("npcs/marta.yml", "nombre: Marta\nmortal: sí\nagenda: [{hora: 20:00, hacer: dormir, en: cama}]\n");
        escenario.cargar();
        escenario.jugador(5.5, 12.5);
        prueba.runAfterDelay(40, () -> {
            NpcEntity marta = escenario.cuerpo("marta");
            prueba.assertTrue(marta.isSleeping(), "Marta no está dormida");
            Mob zombi = soltar(escenario, EntityType.ZOMBIE, 4.5, 5.5);
            zombi.setNoAi(true);
            marta.hurt(escenario.nivel.damageSources().mobAttack(zombi), 2);
            prueba.assertFalse(marta.isSleeping(), "Sigue dormida");
            prueba.runAfterDelay(60, zombi::discard);
            prueba.runAfterDelay(100, () -> prueba.succeedWhen(() -> {
                prueba.assertTrue(marta.isSleeping(), "No volvió a la cama");
                prueba.assertFalse(escenario.puertaAbierta(5, 8), "Dejó la puerta abierta");
                prueba.assertTrue(marta.getHealth() > 18, "No se curó");
            }));
        });
    }
}

package rebalia.mod.cliente.editor;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.MobCategory;
import rebalia.mod.cliente.piezas.Boton;
import rebalia.mod.cliente.piezas.Campo;
import rebalia.mod.cliente.piezas.Estilo;
import rebalia.mod.datos.Combate;
import rebalia.mod.datos.LectorDeCombate;
import rebalia.mod.datos.Vida;

/** Si puede morir, quién llega después y cómo pelea. */
final class Peleas extends Pestana {
    private static final String COMBATE = "combate";
    private final ListaDeFormas formas = new ListaDeFormas(this);

    Peleas(Editor editor) {
        super(editor);
    }

    @Override
    String nombre() {
        return "Combate";
    }

    @Override
    void llenar(Panel panel) {
        panel.titulo("Vida");
        boolean mortal = diceQueSi("mortal");
        panel.campo("Puede morir", new Boton(mortal ? "Sí" : "No, nada lo lastima", () -> cambiar(hoja -> {
            if (mortal) {
                hoja.quitar("mortal");
                hoja.quitar("al_morir");
                hoja.quitar("vida");
            } else {
                hoja.escribir("sí", "mortal");
            }
        })));
        if (mortal) {
            panel.campo("Después", Selector.entre("Quién ocupa su lugar", hoja().texto("al_morir"), List.of(
                    new Escoger.Opcion("", "Llega otra persona", "con su oficio y su casa"),
                    new Escoger.Opcion(Vida.AlMorir.VUELVE.nombre(), "Regresa la misma", ""),
                    new Escoger.Opcion(Vida.AlMorir.NADIE.nombre(), "Nadie", "hasta que un administrador lo decida")),
                    elegido -> poner(elegido, "al_morir")));
            panel.campo("Vida", new Campo(hoja().texto("vida"), "20, como un jugador", texto -> escribir(texto, "vida")));
        }
        panel.titulo("Pelear");
        if (hoja().nodo(COMBATE) == null) {
            panel.nota("No sabe pelear: si ve un monstruo o le pegan, huye.");
            panel.agregar(new Boton("＋ Que sepa pelear", () -> cambiar(hoja ->
                    hoja.poner("{arma: minecraft:iron_sword, ataca: [monstruos], cuida: 16}", COMBATE))));
            return;
        }
        pelea(panel);
    }

    private void pelea(Panel panel) {
        panel.campo("Arma", Selector.de("Con qué pelea", hoja().texto(COMBATE, "arma"), "Con las manos", Listas::objetos, true,
                elegida -> poner(elegida, COMBATE, "arma")), quitar("arma"));
        panel.nota("Una espada o un hacha, un arco o una ballesta.");
        boolean escudo = diceQueSi(COMBATE, "escudo");
        panel.campo("Escudo", new Boton(escudo ? "Sí" : "No", () -> poner(escudo ? "" : "sí", COMBATE, "escudo")));
        var armadura = hoja().nodo(COMBATE, "armadura");
        panel.campo("Armadura", armadura != null && armadura.esLista()
                ? new Letrero(String.join(", ", hoja().textos(COMBATE, "armadura")), 0, Estilo.TENUE)
                : Selector.entre("De qué es su armadura", hoja().texto(COMBATE, "armadura"), Listas.con(
                        List.of(new Escoger.Opcion("", "Ninguna", "")), Listas.simples(LectorDeCombate.materiales())),
                        elegida -> poner(elegida, COMBATE, "armadura")), quitar("armadura"));
        panel.campo("Cuida", new Campo(hoja().texto(COMBATE, "cuida"), "16", texto -> escribir(texto, COMBATE, "cuida"))
                .ayuda("A cuántos bloques de su lugar llega a pelear. Después regresa"));
        panel.titulo("A quién ataca");
        panel.nota("Sin que lo provoquen. De un golpe se defiende siempre.");
        List<String> atacados = hoja().textos(COMBATE, "ataca");
        var ataca = hoja().nodo(COMBATE, "ataca");
        for (int i = 0; i < atacados.size(); i++) {
            Object[] ruta = ataca.esLista() ? new Object[] {COMBATE, "ataca", i} : new Object[] {COMBATE, "ataca"};
            panel.agregar(new Letrero(atacados.get(i), 0, Estilo.TEXTO), Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(ruta))));
        }
        panel.agregar(Selector.de("A quién ataca", "", "＋ Agregar", Peleas::criaturas, true, elegida -> cambiar(hoja -> {
            if (!atacados.contains(elegida)) {
                hoja.agregar(elegida.startsWith("#") ? "\"" + elegida + "\"" : elegida, COMBATE, "ataca");
            }
        })));
        if (atacados.contains(Combate.JUGADORES)) {
            panel.nota("Ataca a los jugadores que cumplan todo esto. Sin nada, ataca a todos.");
            formas.condiciones(panel, COMBATE, "si");
        }
        panel.agregar(new Boton("Que ya no pelee", () -> cambiar(hoja -> hoja.quitar(COMBATE))));
    }

    private static List<Escoger.Opcion> criaturas() {
        return Listas.con(List.of(new Escoger.Opcion(Combate.MONSTRUOS, "Monstruos", "los que atacan a la gente"),
                new Escoger.Opcion(Combate.JUGADORES, "Jugadores", "todos, o los que cumplan algo")),
                BuiltInRegistries.ENTITY_TYPE.stream().filter(tipo -> tipo.getCategory() != MobCategory.MISC).map(tipo -> {
                    String id = BuiltInRegistries.ENTITY_TYPE.getKey(tipo).toString();
                    return new Escoger.Opcion(id, tipo.getDescription().getString(), id.replace("minecraft:", ""));
                }).toList());
    }

    private Boton quitar(String campo) {
        return Boton.justo("×", () -> cambiar(hoja -> hoja.quitar(COMBATE, campo))).ayuda("Quitarlo").activo(hoja().tiene(COMBATE, campo));
    }
}

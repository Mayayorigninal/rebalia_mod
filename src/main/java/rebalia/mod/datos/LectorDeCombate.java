package rebalia.mod.datos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import rebalia.mod.dialogo.Condicion;
import rebalia.mod.dialogo.Lectura;
import rebalia.mod.dialogo.Menciones;

/** Lee el campo «combate» de un NPC. */
public final class LectorDeCombate {
    private static final int CUIDA = 16;
    private static final Pattern CRIATURA = Pattern.compile("[a-z\\d_.-]+(:[a-z\\d_./-]+)?");
    /** «armadura: hierro» son las cuatro piezas de ese material. */
    private static final Map<String, String> MATERIALES = Map.of("cuero", "leather", "malla", "chainmail", "hierro", "iron",
            "oro", "golden", "diamante", "diamond", "netherita", "netherite");
    private static final List<String> PIEZAS = List.of("helmet", "chestplate", "leggings", "boots");

    private LectorDeCombate() {
    }

    public static List<String> materiales() {
        return MATERIALES.keySet().stream().sorted().toList();
    }

    /** Null si no pelea. */
    static Combate leer(Campos npc) {
        Campos campos = npc.dentro("combate");
        if (campos == null) {
            return null;
        }
        var menciones = new Menciones();
        var lectura = new Lectura(campos, menciones);
        String arma = campos.tiene("arma") ? lectura.nombre("arma", Menciones.Tipo.OBJETO) : null;
        boolean escudo = campos.siNo("escudo", false);
        List<String> armadura = armadura(campos, menciones);
        List<String> ataca = ataca(campos, menciones);
        Condicion si = lectura.condicion("si");
        if (campos.tiene("si") && !ataca.contains(Combate.JUGADORES)) {
            campos.error(campos.linea("si"), "«si» escoge a qué jugadores ataca, y le falta «ataca: [jugadores]»");
        }
        int cuida = (int) campos.numero("cuida", CUIDA, 1, 48);
        campos.cerrar();
        return new Combate(campos.archivo(), arma, escudo, armadura, ataca, si, cuida, menciones);
    }

    private static List<String> armadura(Campos campos, Menciones menciones) {
        List<String> piezas = new ArrayList<>();
        for (String escrita : campos.textos("armadura")) {
            String material = MATERIALES.get(escrita);
            if (material == null && !escrita.contains(":")) {
                campos.error(campos.linea("armadura"), "no conozco la armadura «" + escrita + "». Puede ser: "
                        + String.join(", ", materiales()) + ", o una lista de piezas como «minecraft:iron_helmet»"
                        + Parecidos.pista(escrita, materiales()));
            }
            (material == null ? Stream.of(escrita) : PIEZAS.stream().map(pieza -> "minecraft:" + material + "_" + pieza))
                    .forEach(piezas::add);
        }
        piezas.forEach(pieza -> menciones.agregar(Menciones.Tipo.OBJETO, pieza, campos.linea("armadura")));
        return List.copyOf(piezas);
    }

    private static List<String> ataca(Campos campos, Menciones menciones) {
        List<String> ataca = new ArrayList<>();
        for (String escrita : campos.textos("ataca")) {
            if (escrita.equals(Combate.MONSTRUOS) || escrita.equals(Combate.JUGADORES)) {
                ataca.add(escrita);
                continue;
            }
            String nombre = escrita.startsWith("#") ? escrita.substring(1) : escrita;
            if (!CRIATURA.matcher(nombre).matches() || !nombre.contains(":")) {
                campos.error(campos.linea("ataca"), "no conozco «" + escrita + "». Puede ser «monstruos», «jugadores» o una criatura "
                        + "como «minecraft:zombie»" + Parecidos.pista(escrita, List.of(Combate.MONSTRUOS, Combate.JUGADORES)));
                continue;
            }
            menciones.agregar(escrita.startsWith("#") ? Menciones.Tipo.ETIQUETA_DE_CRIATURA : Menciones.Tipo.CRIATURA, nombre,
                    campos.linea("ataca"));
            ataca.add(escrita);
        }
        return List.copyOf(ataca);
    }
}

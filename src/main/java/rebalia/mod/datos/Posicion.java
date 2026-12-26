package rebalia.mod.datos;

/** Dónde está alguien y hacia dónde mira. Se reutiliza para no crear objetos en cada tick. */
public final class Posicion {
    public double x;
    public double y;
    public double z;
    public float giro;

    public Posicion poner(double x, double y, double z, float giro) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.giro = giro;
        return this;
    }

    public double distanciaCuadrada(double otroX, double otroY, double otroZ) {
        double dx = x - otroX;
        double dy = y - otroY;
        double dz = z - otroZ;
        return dx * dx + dy * dy + dz * dz;
    }
}

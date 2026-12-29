package rebalia.mod.cliente.celular;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import rebalia.mod.cliente.AjustesDelCliente;

/** Tonos del celular usando bloques musicales de Minecraft, sin archivos de audio externos. */
public final class Tonos {
    static final String[] LLAMADAS = {"Clásico", "Campanas", "Alegre", "Suave", "Silencio"};
    static final String[] MENSAJES = {"Chispa", "Gotita", "Timbre", "Doble", "Silencio"};

    private record Nota(Holder<SoundEvent> sonido, float tono, int espera) {
    }

    private static final Nota[][] MELODIAS_LLAMADA = {
            {n(SoundEvents.NOTE_BLOCK_HARP, 1.0f, 0), n(SoundEvents.NOTE_BLOCK_HARP, 1.25f, 3), n(SoundEvents.NOTE_BLOCK_HARP, 1.5f, 6), n(SoundEvents.NOTE_BLOCK_HARP, 1.25f, 10)},
            {n(SoundEvents.NOTE_BLOCK_BELL, 1.2f, 0), n(SoundEvents.NOTE_BLOCK_BELL, 1.5f, 4), n(SoundEvents.NOTE_BLOCK_BELL, 1.8f, 8)},
            {n(SoundEvents.NOTE_BLOCK_CHIME, 1.0f, 0), n(SoundEvents.NOTE_BLOCK_CHIME, 1.19f, 3), n(SoundEvents.NOTE_BLOCK_CHIME, 1.5f, 6), n(SoundEvents.NOTE_BLOCK_CHIME, 2.0f, 9)},
            {n(SoundEvents.NOTE_BLOCK_PLING, 0.9f, 0), n(SoundEvents.NOTE_BLOCK_PLING, 1.12f, 5), n(SoundEvents.NOTE_BLOCK_PLING, 1.33f, 10)},
            {}
    };

    private static final Nota[][] MELODIAS_MENSAJE = {
            {n(SoundEvents.NOTE_BLOCK_BELL, 1.5f, 0), n(SoundEvents.NOTE_BLOCK_BELL, 1.9f, 3)},
            {n(SoundEvents.NOTE_BLOCK_PLING, 1.4f, 0)},
            {n(SoundEvents.NOTE_BLOCK_CHIME, 1.25f, 0), n(SoundEvents.NOTE_BLOCK_CHIME, 1.6f, 3)},
            {n(SoundEvents.NOTE_BLOCK_BIT, 1.1f, 0), n(SoundEvents.NOTE_BLOCK_BIT, 1.45f, 2)},
            {}
    };

    private static Nota[] sonando = {};
    private static int paso;
    private static int tickActual;

    private Tonos() {
    }

    private static Nota n(Holder<SoundEvent> sonido, float tono, int espera) {
        return new Nota(sonido, tono, espera);
    }

    public static void sonarLlamada() {
        iniciar(MELODIAS_LLAMADA[Math.clamp(AjustesDelCliente.CELULAR_TONO_LLAMADA.get(), 0, MELODIAS_LLAMADA.length - 1)]);
    }

    public static void sonarMensaje() {
        iniciar(MELODIAS_MENSAJE[Math.clamp(AjustesDelCliente.CELULAR_TONO_MENSAJE.get(), 0, MELODIAS_MENSAJE.length - 1)]);
    }

    static void probarLlamada(int cual) {
        iniciar(MELODIAS_LLAMADA[Math.clamp(cual, 0, MELODIAS_LLAMADA.length - 1)]);
    }

    static void probarMensaje(int cual) {
        iniciar(MELODIAS_MENSAJE[Math.clamp(cual, 0, MELODIAS_MENSAJE.length - 1)]);
    }

    private static void iniciar(Nota[] notas) {
        if (AjustesDelCliente.CELULAR_VOLUMEN.get() <= 0 || notas.length == 0) {
            return;
        }
        sonando = notas;
        paso = 0;
        tickActual = 0;
        tocarPendientes();
    }

    public static void tick() {
        if (paso >= sonando.length) {
            return;
        }
        tickActual++;
        tocarPendientes();
    }

    private static void tocarPendientes() {
        float vol = AjustesDelCliente.CELULAR_VOLUMEN.get() / 100f;
        if (vol <= 0) {
            sonando = new Nota[0];
            return;
        }
        var sonidos = Minecraft.getInstance().getSoundManager();
        while (paso < sonando.length && sonando[paso].espera <= tickActual) {
            Nota nota = sonando[paso++];
            sonidos.play(SimpleSoundInstance.forUI(nota.sonido.value(), nota.tono, vol));
        }
    }
}

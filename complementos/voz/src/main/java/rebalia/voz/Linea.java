package rebalia.voz;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import java.util.UUID;

/** Pasa la voz de quien habla a los demás de su llamada. Corre en el hilo de Simple Voice Chat, no en el del juego. */
@ForgeVoicechatPlugin
public final class Linea implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "rebalia_voz";
    }

    @Override
    public void registerEvents(EventRegistration registro) {
        registro.registerEvent(MicrophonePacketEvent.class, Linea::alHablar);
    }

    static void alHablar(MicrophonePacketEvent evento) {
        VoicechatConnection habla = evento.getSenderConnection();
        var todos = RebaliaVoz.llamadas();
        if (habla == null || todos.isEmpty()) {
            return;
        }
        VoicechatServerApi voz = evento.getVoicechat();
        // Quien susurra o habla solo con su grupo no se oye alrededor, así que siempre va por teléfono.
        double cerca = habla.isInGroup() || evento.getPacket().isWhispering() ? 0 : voz.getVoiceChatDistance() / 2;
        for (UUID quien : EnLlamada.quienesOyen(todos, habla.getPlayer().getUuid(), cerca)) {
            VoicechatConnection otro = voz.getConnectionOf(quien);
            if (otro != null && otro.isConnected() && !otro.isDisabled()) {
                voz.sendStaticSoundPacketTo(otro, evento.getPacket().toStaticSoundPacket());
            }
        }
    }
}

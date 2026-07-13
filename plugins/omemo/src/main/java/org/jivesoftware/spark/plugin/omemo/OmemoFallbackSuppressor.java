package org.jivesoftware.spark.plugin.omemo;

import org.jivesoftware.smack.StanzaListener;
import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smack.packet.Stanza;
import org.jivesoftware.spark.util.log.Log;

import static org.jivesoftware.spark.plugin.omemo.OmemoPlugin.containsLegacyOmemo;

/**
 * Removes the OMEMO compatibility body before Spark inserts it into the  transcript.
 * The OMEMO engine in Smack then decrypts the OmemoElement_VAxolotl
 * payload, and OmemoPlugin.onSecureMessage() displays the plaintext.
 * This listener must be registered using addSyncStanzaListener(), not via a
 * Spark MessageEventListener; the latter triggers too late—after the
 * fallback has already been displayed.
 */
public final class OmemoFallbackSuppressor implements StanzaListener {
    public interface Listener {
        void onFallbackSuppressed(
            String from,
            String stanzaId,
            String originalBody);
    }

    private final Listener listener;

    public OmemoFallbackSuppressor(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void processStanza(Stanza stanza) {
        if (!(stanza instanceof Message)) {
            return;
        }
        Message message = (Message) stanza;
        if (!containsLegacyOmemo(message)) {
            return;
        }
        String body = message.getBody();
        if (body == null) {
            return;
        }
        /*
         * The body is removed only if a valid legacy OMEMO payload is present.
         * The encrypted text remains within the <encrypted/> extension and will be decrypted by OmemoManager.
         */
        message.removeExtension(Message.Body.ELEMENT, Message.Body.NAMESPACE);
        String from = message.getFrom() == null ? "(inconnu)" : message.getFrom().toString();
        Log.debug("Fallback OMEMO deleted before display : " + from + " stanza=" + message.getStanzaId());
        if (listener != null) {
            listener.onFallbackSuppressed(from, message.getStanzaId(), body);
        }
    }
}

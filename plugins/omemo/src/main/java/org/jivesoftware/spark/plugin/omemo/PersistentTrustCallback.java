package org.jivesoftware.spark.plugin.omemo;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

import org.jivesoftware.smackx.omemo.internal.OmemoDevice;
import org.jivesoftware.smackx.omemo.trust.OmemoTrustCallback;
import org.jivesoftware.smackx.omemo.trust.TrustState;
import org.jivesoftware.smackx.omemo.trust.OmemoFingerprint;
import org.jivesoftware.spark.util.log.Log;

/**
 * Local persistence of OMEMO trust decisions.
 * Alpha 0.11 policy: TOFU (Trust On First Use).
 * A new fingerprint is accepted the first time it is encountered, and is
 * subsequently stored. Any later change results in a new entry, which must
 * be verified via the fingerprint management interface in a future version.
 */
public final class PersistentTrustCallback implements OmemoTrustCallback {
    private final File trustFile;
    private final Properties states = new Properties();

    public PersistentTrustCallback(File trustFile) throws IOException {
        this.trustFile = trustFile;
        File parent = trustFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Impossible de créer le dossier de confiance : " + parent);
        }
        load();
    }

    @Override
    public synchronized TrustState getTrust(OmemoDevice device, OmemoFingerprint fingerprint) {
        String key = key(device, fingerprint);
        String stored = states.getProperty(key);
        if (stored != null) {
            try {
                return TrustState.valueOf(stored);
            } catch (IllegalArgumentException invalidState) {
                Log.warning("État de confiance invalide pour " + key, invalidState);
            }
        }

        // TOFU: first observed impression accepted and then locked locally.
        states.setProperty(key, TrustState.trusted.name());
        try {
            save();
        } catch (IOException ex) {
            Log.warning("Impossible d'enregistrer la décision TOFU.", ex);
        }

        return TrustState.trusted;
    }

    @Override
    public synchronized void setTrust(OmemoDevice device, OmemoFingerprint fingerprint, TrustState state) {
        if (state == null) {
            state = TrustState.undecided;
        }
        states.setProperty(key(device, fingerprint), state.name());
        try {
            save();
        } catch (IOException ex) {
            Log.error( "Impossible d'enregistrer la décision de confiance.", ex);
        }
    }

    private static String key(OmemoDevice device, OmemoFingerprint fingerprint) {
        return device.toString() + "|" + fingerprint.toString().toLowerCase();
    }

    private void load() throws IOException {
        if (!trustFile.isFile()) {
            return;
        }
        try (FileInputStream input = new FileInputStream(trustFile)) {
            states.load(input);
        }
    }

    private void save() throws IOException {
        File temporary = new File(trustFile.getParentFile(), trustFile.getName() + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            states.store(output, "OMEMO trust decisions - local TOFU store");
            output.getFD().sync();
        }
        if (trustFile.exists() && !trustFile.delete()) {
            throw new IOException("Impossible de remplacer le fichier de confiance.");
        }
        if (!temporary.renameTo(trustFile)) {
            throw new IOException("Impossible d'activer le nouveau fichier de confiance.");
        }
    }
}

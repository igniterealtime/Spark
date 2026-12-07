package org.jivesoftware.spark.plugin.omemo.pref;

import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.plugin.omemo.util.OmemoRes;
import org.jivesoftware.spark.preference.Preference;
import org.jivesoftware.spark.util.log.Log;

import javax.swing.*;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;


public class OmemoPreference implements Preference {
    public static final String NAMESPACE = "OMEMO";
    private OmemoPrefPanel panel;
    private final File pluginSettingsFile = new File(SparkManager.getUserDirectory(), "omemo.properties");
    private Properties props = new Properties();

    @Override
    public String getTitle() {
        return OmemoRes.getString("omemo.title");
    }

    @Override
    public Icon getIcon() {
        return OmemoRes.PLUGIN_ICON;
    }

    @Override
    public String getBriefDescription() {
        return OmemoRes.getString("omemo.description");
    }

    @Override
    public String getListName() {
        return OmemoRes.getString("omemo.list.entry");
    }

    @Override
    public String getNamespace() {
        return NAMESPACE;
    }

    @Override
    public Properties getData() {
        return props;
    }

    @Override
    public JComponent getGUI() {
        panel = new OmemoPrefPanel();
        panel.setOmemoEnabled(Boolean.parseBoolean(props.getProperty("omemoEnabled")));
        panel.setBlindTrust(Boolean.parseBoolean(props.getProperty("blindTrust")));
        return panel;
    }

    @Override
    public void load() {
        loadFromFile();
    }

    @Override
    public void commit() {
        props = new Properties();
        props.setProperty("omemoEnabled", String.valueOf(panel.isOmemoEnabled()));
        props.setProperty("blindTrust", String.valueOf(panel.isBlindTrust()));
        savePreferences();
    }

    private void loadFromFile() {
        if (!pluginSettingsFile.exists()) {
            return;
        }
        try {
            props.load(new FileInputStream(pluginSettingsFile));
        } catch (IOException ioe) {
            Log.error("OMEMO plugin: Unable to load settings:", ioe);
        }
    }

    private void savePreferences() {
        try {
            FileOutputStream outputStream = new FileOutputStream(pluginSettingsFile);
            props.store(outputStream, null);
            outputStream.close();
        } catch (Exception e) {
            Log.error("OMEMO plugin: unable to save settings", e);
        }
    }
}

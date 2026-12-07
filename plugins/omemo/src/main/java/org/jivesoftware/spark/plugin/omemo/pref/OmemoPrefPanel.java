package org.jivesoftware.spark.plugin.omemo.pref;

import org.jivesoftware.spark.plugin.omemo.util.OmemoRes;

import javax.swing.*;
import java.awt.*;

import static java.awt.GridBagConstraints.HORIZONTAL;
import static java.awt.GridBagConstraints.NORTHWEST;

public class OmemoPrefPanel extends JPanel {
    private final JCheckBox _enableOmemo = new JCheckBox();
    private final JCheckBox _blindTrust = new JCheckBox();

    public OmemoPrefPanel() {
        _enableOmemo.setText(OmemoRes.getString("omemo.enable"));
        _blindTrust.setText(OmemoRes.getString("omemo.blindTrust"));
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createTitledBorder(OmemoRes.getString("omemo.settings")));
        Insets insets = new Insets(0, 0, 0, 0);
        add(_enableOmemo, new GridBagConstraints(0, 0, 1, 1, 1, 0, NORTHWEST, HORIZONTAL, insets, 0, 0));
        add(_blindTrust, new GridBagConstraints(0, 1, 1, 1, 1, 1, NORTHWEST, HORIZONTAL, insets, 0, 0));

//        JMenuItem purge = new JMenuItem("Republier mes appareils OMEMO");
//        purge.addActionListener(event -> purgeOwnDevices());

        init();
    }

    private void init() {
        loadRemoteKeys();
    }

    private void loadRemoteKeys() {
    }

    public boolean isOmemoEnabled() {
        return _enableOmemo.isSelected();
    }

    public void setOmemoEnabled(boolean value) {
        _enableOmemo.setSelected(value);
    }

    public boolean isBlindTrust() {
        return _blindTrust.isSelected();
    }

    public void setBlindTrust(boolean value) {
        _blindTrust.setSelected(value);
    }



}

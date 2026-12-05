package org.jivesoftware.spark.ui.login;

import org.jivesoftware.resource.Default;
import org.jivesoftware.resource.Res;
import org.jivesoftware.spark.util.ResourceUtils;
import org.jivesoftware.sparkimpl.settings.local.LocalPreferences;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;

import javax.swing.*;
import java.awt.*;
import java.util.Properties;

import static java.awt.GridBagConstraints.*;
import static org.apache.commons.lang3.StringUtils.isBlank;

/**
 * Internal class to allow setting of proxies within Spark.
 */
class ProxyLoginSettingsPanel extends JPanel
{
    private final static Insets DEFAULT_INSETS = new Insets( 5, 5, 5, 5 );
    private final LocalPreferences localPreferences = SettingsManager.getLocalPreferences();
    private final JLabel protocolLabel = new JLabel();
    private final JLabel hostLabel = new JLabel();
    private final JLabel portLabel = new JLabel();
    private final JLabel usernameLabel = new JLabel();
    private final JLabel passwordLabel = new JLabel();
    private final JCheckBox useProxyBox = new JCheckBox();
    private final JComboBox<String> protocolBox = new JComboBox<>();
    private final JTextField hostField = new JTextField();
    private final JSpinner portField = new JSpinner(new SpinnerNumberModel(1080, 9, 65535, 1));
    private final JTextField usernameField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private boolean defaultPortConfigured;

    public ProxyLoginSettingsPanel() {
        protocolBox.addItem("SOCKS");
        protocolBox.addItem("HTTP");

        ResourceUtils.resButton(useProxyBox, Res.getString("checkbox.use.proxy.server"));
        ResourceUtils.resLabel(protocolLabel, protocolBox, Res.getString("label.protocol"));
        ResourceUtils.resLabel(hostLabel, hostField, Res.getString("label.host"));
        ResourceUtils.resLabel(portLabel, portField, Res.getString("label.port"));
        ResourceUtils.resLabel(usernameLabel, usernameField, Res.getString("label.username"));
        ResourceUtils.resLabel(passwordLabel, passwordField, Res.getString("label.password"));

        setLayout(new GridBagLayout());
        add(useProxyBox, new GridBagConstraints(0, 0, 2, 1, 1, 0, NORTHWEST, NONE, DEFAULT_INSETS, 0, 0));
        add(protocolLabel, new GridBagConstraints(0, 1, 1, 1, 0, 0, NORTHWEST, NONE, DEFAULT_INSETS, 0, 0));
        add(protocolBox, new GridBagConstraints(1, 1, 1, 1, 1, 0, NORTHWEST, HORIZONTAL, DEFAULT_INSETS, 0, 0));
        add(hostLabel, new GridBagConstraints(0, 2, 1, 1, 0, 0, NORTHWEST, NONE, DEFAULT_INSETS, 0, 0));
        add(hostField, new GridBagConstraints(1, 2, 1, 1, 1, 0, NORTHWEST, HORIZONTAL, DEFAULT_INSETS, 0, 0));
        add(portLabel, new GridBagConstraints(0, 3, 1, 1, 0, 0, NORTHWEST, NONE, DEFAULT_INSETS, 0, 0));
        add(portField, new GridBagConstraints(1, 3, 1, 1, 1, 0, NORTHWEST, HORIZONTAL, DEFAULT_INSETS, 0, 0));
        add(usernameLabel, new GridBagConstraints(0, 4, 1, 1, 0, 0, NORTHWEST, NONE, DEFAULT_INSETS, 0, 0));
        add(usernameField, new GridBagConstraints(1, 4, 1, 1, 1, 0, NORTHWEST, HORIZONTAL, DEFAULT_INSETS, 0, 0));
        add(passwordLabel, new GridBagConstraints(0, 5, 1, 1, 0, 0, NORTHWEST, NONE, DEFAULT_INSETS, 0, 0));
        add(passwordField, new GridBagConstraints(1, 5, 1, 1, 1, 1, NORTHWEST, HORIZONTAL, DEFAULT_INSETS, 0, 0));

        useProxyBox.addActionListener(e -> enableFields(useProxyBox.isSelected()));

        // Check localSettings
        if (localPreferences.isProxyEnabled()) {
            useProxyBox.setSelected( true );
        }

        enableFields( useProxyBox.isSelected() );

        if (!isBlank(localPreferences.getHost())) {
            hostField.setText( localPreferences.getHost() );
        }
        portField.setValue(localPreferences.getPort());
        if (!isBlank(localPreferences.getProxyPassword())) {
            passwordField.setText( localPreferences.getProxyPassword() );
        }
        if (!isBlank(localPreferences.getProxyUsername())) {
            usernameField.setText( localPreferences.getProxyUsername() );
        }
        if (!isBlank(localPreferences.getProtocol())) {
            protocolBox.setSelectedItem( localPreferences.getProtocol() );
        }

        if (!Default.getString(Default.PROXY_PROTOCOL).isEmpty())
        {
            protocolBox.setSelectedItem( Default.getString( Default.PROXY_PROTOCOL ) );
            protocolBox.setEnabled( false );
            useProxyBox.setSelected( true );
            useProxyBox.setVisible( false );
        }
        if (!Default.getString(Default.PROXY_HOST).isEmpty())
        {
            hostField.setText( Default.getString( Default.PROXY_HOST ) );
            hostField.setEnabled( false );
            useProxyBox.setSelected( true );
            useProxyBox.setVisible( false );
        }
        String defaultPort = Default.getString(Default.PROXY_PORT);
        if (!isBlank(defaultPort)) {
            portField.setValue(Integer.parseInt(defaultPort));
            defaultPortConfigured = true;
            portField.setEnabled(false);
        }
    }

    /**
     * Enables the fields of the proxy panel.
     *
     * @param enable true if all fields should be enabled, otherwise false.
     */
    private void enableFields( boolean enable )
    {
        for (Component comp : getComponents()) {
            if (comp instanceof JTextField || comp instanceof JComboBox || comp instanceof JSpinner) {
                comp.setEnabled(enable);
            }
        }
        portField.setEnabled(enable && !defaultPortConfigured);
    }

    /**
     * Returns the protocol to use for this proxy.
     */
    public String getProtocol()
    {
        return (String) protocolBox.getSelectedItem();
    }

    /**
     * Returns the host to use for this proxy.
     */
    public String getHost()
    {
        return hostField.getText().trim();
    }

    /**
     * Returns the port to use with this proxy.
     */
    public int getPort()
    {
        return ((Number) portField.getValue()).intValue();
    }

    /**
     * Returns the username to use with this proxy.
     */
    public String getUsername()
    {
        return usernameField.getText().trim();
    }

    /**
     * Returns the password to use with this proxy.
     */
    public String getPassword()
    {
        return new String(passwordField.getPassword()).trim();
    }

    public boolean validate_settings()
    {
        if (useProxyBox.isSelected() && isBlank(hostField.getText())) {
            JOptionPane.showMessageDialog(this,
                Res.getString("message.supply.valid.host"),
                Res.getString("title.error"),
                JOptionPane.ERROR_MESSAGE);
            hostField.requestFocus();
            return false;
        }
        return true;
    }

    public void useDefault() {
        useProxyBox.setSelected(Default.getBoolean(Default.PROXY_ENABLED));
        enableFields(useProxyBox.isSelected());
    }

    /**
     * Persist the proxy settings to local preferences.
     */
    public void saveSettings()
    {
        localPreferences.setProxyEnabled( useProxyBox.isSelected() );
        localPreferences.setProtocol(getProtocol());
        localPreferences.setHost(getHost());
        localPreferences.setPort(getPort());
        localPreferences.setProxyUsername(getUsername());
        localPreferences.setProxyPassword(getPassword());

        if ( !localPreferences.isProxyEnabled() )
        {
            Properties props = System.getProperties();
            props.remove( "socksProxyHost" );
            props.remove( "socksProxyPort" );
            props.remove( "http.proxyHost" );
            props.remove( "http.proxyPort" );
            props.remove( "http.proxySet" );
        }
        else
        {
            String host = localPreferences.getHost();
            int port = localPreferences.getPort();
            String protocol = localPreferences.getProtocol();
            boolean isValid = !isBlank(host) && port != 0;
            if ( isValid )
            {
                if ( protocol.equals( "SOCKS" ) )
                {
                    System.setProperty( "socksProxyHost", host );
                    System.setProperty( "socksProxyPort", String.valueOf(port));
                }
                else
                {
                    System.setProperty( "http.proxySet", "true" );
                    // Set https settings
                    System.setProperty( "https.proxyHost", host );
                    System.setProperty( "https.proxyPort", String.valueOf(port));
                    // Set http settings
                    System.setProperty( "http.proxyHost", host );
                    System.setProperty( "http.proxyPort", String.valueOf(port));
                }
            }
            else
            {
                localPreferences.setProxyEnabled( false );
            }
        }
    }
}

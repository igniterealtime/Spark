/**
 * Copyright (C) 2004-2011 Jive Software. All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jivesoftware.fastpath;

import org.jivesoftware.fastpath.resources.FastpathRes;
import org.jivesoftware.fastpath.workspace.Workpane;
import org.jivesoftware.fastpath.workspace.panes.BackgroundPane;
import org.jivesoftware.resource.Res;
import org.jivesoftware.smack.ConnectionListener;
import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.XMPPConnection;
import org.jivesoftware.smack.XMPPException;
import org.jivesoftware.smack.packet.Presence;
import org.jivesoftware.smack.packet.StanzaBuilder;
import org.jivesoftware.smackx.workgroup.agent.Agent;
import org.jivesoftware.smackx.workgroup.agent.AgentSession;
import org.jivesoftware.smackx.workgroup.user.Workgroup;
import org.jivesoftware.spark.SessionManager;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.Workspace;
import org.jivesoftware.spark.component.RolloverButton;
import org.jivesoftware.spark.plugin.Plugin;
import org.jivesoftware.spark.util.SwingTimerTask;
import org.jivesoftware.spark.util.SwingWorker;
import org.jivesoftware.spark.util.TaskEngine;
import org.jivesoftware.spark.util.log.Log;
import org.jxmpp.jid.DomainBareJid;
import org.jxmpp.jid.EntityBareJid;
import org.jxmpp.jid.EntityFullJid;
import org.jxmpp.jid.Jid;
import org.jxmpp.jid.impl.JidCreate;
import org.jxmpp.util.XmppStringUtils;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.Collection;
import java.util.Collections;
import java.util.TimerTask;

import static java.awt.GridBagConstraints.CENTER;
import static java.awt.GridBagConstraints.EAST;
import static java.awt.GridBagConstraints.HORIZONTAL;
import static java.awt.GridBagConstraints.NONE;
import static java.awt.GridBagConstraints.WEST;
import static org.jivesoftware.spark.util.StringUtils.makeFirstWordCapital;

public class FastpathPlugin implements Plugin, ConnectionListener {
    private static Workgroup wgroup;
    private static AgentSession agentSession;
    private static Workpane litWorkspace;
    private String componentAddress;
    private static BackgroundPane mainPanel;
    private static FastpathContainer container;
    private JLabel workgroupLabel;
    private JComboBox<String> comboBox;
    private JButton joinButton;
    private RolloverButton logoutButton;
    private static boolean wasConnected;

    private FastpathTabHandler fastpathTabHandler;

    @Override
    public void initialize() {
        new WorkgroupInitializer().initialize();
        EventQueue.invokeLater(() -> {
            container = new FastpathContainer();
            workgroupLabel = new JLabel(FpRes.getString("workgroup"));
            comboBox = new JComboBox<>();
            joinButton = new JButton(Res.getString("join"), null);
            logoutButton = new RolloverButton(FpRes.getString("logout"), null);
            // Initialize tab handler for Fastpath chats.
            fastpathTabHandler = new FastpathTabHandler();
            mainPanel = new BackgroundPane();
        });
        try {
            SessionManager sessionManager = SparkManager.getSessionManager();
            DomainBareJid serverDomain = sessionManager.getServerAddress();
            final EntityFullJid jid = sessionManager.getJID();
            var items = sessionManager.getDiscoveredItems();
            Jid workgroupService = JidCreate.fromOrNull("workgroup." + serverDomain);
            if (items.containsKey(workgroupService)) {
                // Log into workgroup
                    SwingWorker worker = new SwingWorker() {
                        @Override
                        public Object construct() {
                            try {
                                return Agent.getWorkgroups(workgroupService, jid, SparkManager.getConnection());
                            }
                            catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                return Collections.emptyList();
                            }
                            catch (XMPPException | SmackException e1) {
                                return Collections.emptyList();
                            }
                        }

                        @Override
                        public void finished() {
                            Collection<String> agents = (Collection<String>)get();
                            if (agents.isEmpty()) {
                                return;
                            }
                            showSelection(agents);
                        }
                    };
                    worker.start();
            }
        }
        catch (Exception e) {
            Log.error(e);
        }
        SparkManager.getConnection().addConnectionListener(this);
    }

    private void showSelection(Collection<String> col) {
        if (col.isEmpty()) {
            return;
        }
        mainPanel.setLayout(new GridBagLayout());
        mainPanel.setBorder(BorderFactory.createLineBorder(Color.lightGray, 1));
        workgroupLabel.setFont(new Font("Dialog", Font.BOLD, 11));
        logoutButton.setVisible(false);
        // Add workgroups to combobox
        for (String workgroup : col) {
            String componentAddress = XmppStringUtils.parseDomain(workgroup);
            setComponentAddress(componentAddress);
            comboBox.addItem(XmppStringUtils.parseLocalpart(workgroup));
        }

        Insets insets = new Insets(5, 5, 5, 5);
        mainPanel.add(workgroupLabel, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0, WEST, NONE, insets, 0, 0));
        mainPanel.add(logoutButton, new GridBagConstraints(1, 0, 1, 1, 0.0, 0.0, WEST, NONE, insets, 0, 0));

        mainPanel.add(comboBox, new GridBagConstraints(1, 0, 1, 1, 1.0, 0.0, CENTER, HORIZONTAL, insets, 0, 0));
        mainPanel.add(joinButton, new GridBagConstraints(2, 0, 1, 1, 0.0, 0.0, EAST, NONE, insets, 0, 0));

        container.getTopPanel().add(mainPanel, BorderLayout.CENTER);

        final Workspace workspace = SparkManager.getWorkspace();
        workspace.getWorkspacePane().addTab(FpRes.getString("tab.fastpath"), FastpathRes.getImageIcon(FastpathRes.FASTPATH_IMAGE_16x16), container);

        Action joinAction = new AbstractAction() {
			@Override
            public void actionPerformed(ActionEvent actionEvent) {
                joinWorkgroup();
            }
        };
        Action leaveAction = new AbstractAction() {
			@Override
            public void actionPerformed(ActionEvent actionEvent) {
                leaveWorkgroup();
            }
        };

        if (col.size() == 1) {
            joinAction.actionPerformed(null);
        }

        logoutButton.addActionListener(leaveAction);
        joinButton.addActionListener(joinAction);
    }

    @Override
    public void shutdown() {
    }

    @Override
    public boolean canShutDown() {
        return true;
    }

    @Override
    public void uninstall() {
    }

    public static Workgroup getWorkgroup() {
        return wgroup;
    }

    public static AgentSession getAgentSession() {
        return agentSession;
    }

    public static Workpane getLitWorkspace() {
        return litWorkspace;
    }

    public String getComponentAddress() {
        return componentAddress;
    }

    public void setComponentAddress(String componentAddress) {
        this.componentAddress = componentAddress;
    }


    public static JPanel getMainPanel() {
        return mainPanel;
    }

    public static FastpathContainer getUI() {
        return container;
    }


    @Override
    public void authenticated( XMPPConnection xmppConnection, boolean b )
    {
        // Rejoin the workgroup after 15 seconds.
        final TimerTask rejoinTask = new SwingTimerTask() {
            @Override
            public void doRun() {
                if (wasConnected) {
                    joinWorkgroup();
                }
            }
        };
        TaskEngine.getInstance().schedule(rejoinTask, 15000);
    }

    @Override
    public void connectionClosed() {
        lostConnection();
    }

    @Override
    public void connectionClosedOnError(Exception e) {
        lostConnection();
    }

    private void lostConnection() {
        SwingUtilities.invokeLater(() -> {
            if (agentSession != null) {
                resetWorkgroups();
                wasConnected = true;
                agentSession = null;
            }
        });
    }

    private void joinWorkgroup() {
        wasConnected = false;
        joinButton.setEnabled(false);
        SwingWorker worker = new SwingWorker() {
            @Override
            public Object construct() {
                try {
                    Thread.sleep(50);
                }
                catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
                return true;
            }

            @Override
            public void finished() {
                if (Boolean.FALSE.equals(get())) {
                    joinButton.setEnabled(true);
                    return;
                }
                XMPPConnection con = SparkManager.getConnection();
                String selectedWorkgroup = (String) comboBox.getSelectedItem();
                String workgroupName = makeFirstWordCapital(selectedWorkgroup);
                workgroupLabel.setText(FpRes.getString("message.workgroup.logged.into", workgroupName));
                logoutButton.setVisible(true);
                joinButton.setVisible(false);
                comboBox.setVisible(false);
                EntityBareJid workgroup = JidCreate.entityBareFromOrThrowUnchecked(comboBox.getSelectedItem() + "@" + getComponentAddress());
                if (agentSession != null && agentSession.isOnline()) {
                    try {
                        agentSession.setOnline(false);
                        agentSession.setOnline(true);
                    }
                    catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        workgroupLabel.setText(FpRes.getString("workgroup") + ":");
                        logoutButton.setVisible(false);
                        joinButton.setVisible(true);
                        comboBox.setVisible(true);
                        joinButton.setEnabled(true);
                        return;
                    }
                    catch (XMPPException | SmackException e) {
                        Log.error(e);
                        leaveWorkgroup();
                        joinButton.setEnabled(true);
                        return;
                    }
                }
                else {
                    agentSession = new AgentSession(workgroup, con);
                    try {
                        agentSession.setOnline(true);
                    }
                    catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        workgroupLabel.setText(FpRes.getString("workgroup") + ":");
                        logoutButton.setVisible(false);
                        joinButton.setVisible(true);
                        comboBox.setVisible(true);
                        joinButton.setEnabled(true);
                        return;
                    }
                    catch (XMPPException | SmackException e1) {
                        Log.error(e1);
                        leaveWorkgroup();
                        joinButton.setEnabled(true);
                        return;
                    }
                }

                // Send actual presence to workgroup.
                final Presence actualPresence = SparkManager.getWorkspace().getStatusBar().getPresence();
                Presence toWorkgroupPresence = StanzaBuilder.buildPresenceFrom(actualPresence, (String) null)
                    .to(workgroup)
                    .build();
                try {
                    con.sendStanza(toWorkgroupPresence);
                    wgroup = new Workgroup(workgroup, con);
                }
                catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    workgroupLabel.setText(FpRes.getString("workgroup") + ":");
                    logoutButton.setVisible(false);
                    joinButton.setVisible(true);
                    comboBox.setVisible(true);
                    joinButton.setEnabled(true);
                    return;
                }
                catch (Exception e) {
                    Log.error(e);
                    joinButton.setEnabled(true);
                    return;
                }
                // Initialize Workspace
                litWorkspace = new Workpane();
                litWorkspace.listenForOffers();
                joinButton.setEnabled(true);
                // Register tab handler
                SparkManager.getChatManager().addSparkTabHandler(fastpathTabHandler);
            }
        };
        worker.start();
    }

    private void leaveWorkgroup() {
        workgroupLabel.setText(FpRes.getString("workgroup") + ":");
        logoutButton.setVisible(false);
        joinButton.setVisible(true);
        comboBox.setVisible(true);
        comboBox.removeAllItems();
        // Log into workgroup
        DomainBareJid workgroupService = JidCreate.domainBareFromOrThrowUnchecked("workgroup." + SparkManager.getSessionManager().getServerAddress());
        EntityFullJid jid = SparkManager.getSessionManager().getJID();

        try {
            Collection<String> col = Agent.getWorkgroups(workgroupService, jid, SparkManager.getConnection());
            // Add workgroups to combobox
            for (String workgroup : col) {
                String componentAddress = XmppStringUtils.parseDomain(workgroup);
                setComponentAddress(componentAddress);
                comboBox.addItem(XmppStringUtils.parseLocalpart(workgroup));
            }
        }
        catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        }
        catch (XMPPException | SmackException ee) {
            // If the user does not belong to a workgroup, then don't initialize the rest of the plugin.
            return;
        }

        try {
            agentSession.setOnline(false);
        }
        catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        }
        catch (XMPPException | SmackException e1) {
            Log.error(e1);
        }
        litWorkspace.unload();
        wgroup = null;
        // UnRegister tab handler
        SparkManager.getChatManager().removeSparkTabHandler(fastpathTabHandler);
    }

    private void resetWorkgroups() {
        litWorkspace.unload();
        workgroupLabel.setText(FpRes.getString("workgroup") + ":");
        logoutButton.setVisible(false);
        joinButton.setVisible(true);
        joinButton.setEnabled(true);
        comboBox.setVisible(true);
        wgroup = null;
    }
}

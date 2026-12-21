/**
 * Copyright (C) 2004-2011 Jive Software, 2026 Ignite Realtime Foundation. All rights reserved.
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
package org.jivesoftware.spark.ui.themes;

import org.jivesoftware.resource.SparkRes;
import org.jivesoftware.resource.Res;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.preference.Preference;
import org.jivesoftware.spark.ui.ChatRoom;
import org.jivesoftware.spark.ui.transctipt.TranscriptStyle;
import org.jivesoftware.sparkimpl.settings.local.LocalPreferences;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;

import javax.swing.*;

public class ThemePreference implements Preference {
    private MainThemePanel panel;

    public static final String NAMESPACE = "themes";

    @Override
	public String getTitle() {
        return Res.getString("title.appearance.preferences");
    }

    @Override
	public Icon getIcon() {
        return SparkRes.getImageIcon(SparkRes.Icon.PALETTE_24x24_IMAGE);
    }

    @Override
	public String getBriefDescription() {
        return Res.getString("tooltip.appearance");
    }

    @Override
	public String getListName() {
        return Res.getString("title.appearance");
    }

    @Override
	public String getNamespace() {
        return NAMESPACE;
    }

    @Override
	public JComponent getGUI() {
        panel = new MainThemePanel();
        return panel;
    }

    @Override
	public void load() {}

    @Override
	public void commit() {
        final String pack = panel.getThemePanel().getSelectedEmoticonPack();
        boolean emotEnabled = panel.getThemePanel().areEmoticonsEnabled();
        boolean grayingOutEnabled = panel.getThemePanel().isGrayingOutEnabled();
        LocalPreferences pref = SettingsManager.getLocalPreferences();
        pref.setEmoticonPack(pack);
        pref.setEmoticonsEnabled(emotEnabled);
        pref.setLookAndFeel(panel.getThemePanel().getSelectedLookAndFeelClassName());
        pref.setAvatarVisible(panel.getThemePanel().areAvatarsVisible());
        pref.setContactListIconSize(panel.getThemePanel().getContactListIconSize());
        pref.setVCardsVisible(panel.getThemePanel().areVCardsVisible());
        pref.setGrayingOutEnabled(grayingOutEnabled);
        pref.setShowTransportTab(panel.getThemePanel().isShowTransportTab());
        pref.setShowConferenceTab(panel.getThemePanel().isShowConferenceTab());
        pref.setDockingEnabled(panel.getThemePanel().isDockingEnabled());
        pref.setHideInTaskbar(panel.getThemePanel().getHideInTaskbar());
        pref.setReconnectPanelType(panel.getThemePanel().getReconnectPanelType());

        pref.setChatRoomFontSize(panel.getThemePanel().getChatRoomFontSize());
        pref.setContactListFontSize(panel.getThemePanel().getContactListFontSize());
        pref.setMaxCurrentHistorySize(panel.getThemePanel().getMaxCurrentHistorySize());
        TranscriptStyle transcriptStyle = panel.getThemePanel().getTranscriptStyle();
        if (transcriptStyle != pref.getTranscriptStyle()) {
            pref.setTranscriptStyle(transcriptStyle);
            applyTranscriptStyle(transcriptStyle);
        }
        ColorSettingManager.saveColorSettings();
    }

    /**
     * Lays out the conversations in all open chat rooms again, in the given style.
     */
    private static void applyTranscriptStyle(TranscriptStyle style) {
        for (ChatRoom room : SparkManager.getChatManager().getChatContainer().getChatRooms()) {
            room.getTranscriptWindow().setTranscriptStyle(style);
            room.scrollToBottom();
        }
    }
}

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
package org.jivesoftware.spark;

import org.jivesoftware.resource.Res;
import org.jivesoftware.resource.Default;
import org.jivesoftware.resource.SparkRes;
import org.jivesoftware.smack.packet.StanzaBuilder;
import org.jivesoftware.smack.packet.XmlElement;
import org.jivesoftware.smack.roster.Roster;
import org.jivesoftware.smack.packet.Presence;
import org.jivesoftware.smackx.muc.packet.MUCUser;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.plugin.manager.Enterprise;
import org.jivesoftware.sparkimpl.plugin.privacy.PrivacyManager;
import org.jxmpp.jid.BareJid;
import org.jxmpp.jid.EntityFullJid;
import org.jxmpp.jid.Jid;

import javax.swing.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.jivesoftware.smack.util.StringUtils.isNullOrEmpty;

/**
 * Handles the most common presence checks.
 *
 * @author Derek DeMoro
 */
public class PresenceManager {
    private static final List<Presence> PRESENCES = new ArrayList<>();

    static {
        // Add Available Presence
        final Presence availablePresence = StanzaBuilder.buildPresence()
            .ofType(Presence.Type.available)
            .setStatus(Res.getString("status.online"))
            .setPriority(1)
            .setMode(Presence.Mode.available)
            .build();

        final Presence freeToChatPresence = StanzaBuilder.buildPresence()
            .ofType(Presence.Type.available)
            .setStatus(Res.getString("status.free.to.chat"))
            .setPriority(1)
            .setMode(Presence.Mode.chat)
            .build();

        final Presence awayPresence = StanzaBuilder.buildPresence()
            .ofType(Presence.Type.available)
            .setStatus(Res.getString("status.away"))
            .setPriority(0)
            .setMode(Presence.Mode.away)
            .build();

        final Presence phonePresence = StanzaBuilder.buildPresence()
            .ofType(Presence.Type.available)
            .setStatus(Res.getString("status.on.phone"))
            .setPriority(0)
            .setMode(Presence.Mode.away)
            .build();

        final Presence dndPresence = StanzaBuilder.buildPresence()
            .ofType(Presence.Type.available)
            .setStatus(Res.getString("status.do.not.disturb"))
            .setPriority(0)
            .setMode(Presence.Mode.dnd)
            .build();

        final Presence extendedAway = StanzaBuilder.buildPresence()
            .ofType(Presence.Type.available)
            .setStatus(Res.getString("status.extended.away"))
            .setPriority(0)
            .setMode(Presence.Mode.xa)
            .build();

        final Presence invisible = StanzaBuilder.buildPresence()
            .ofType(Presence.Type.unavailable)
            .setStatus(Res.getString("status.invisible"))
            .setPriority(0)
            .setMode(Presence.Mode.available)
            .build();

        PRESENCES.add(freeToChatPresence);
        PRESENCES.add(availablePresence);
        PRESENCES.add(awayPresence);
        PRESENCES.add(phonePresence);
        PRESENCES.add(extendedAway);
        PRESENCES.add(dndPresence);

        if (!Default.getBoolean(Default.HIDE_LOGIN_AS_INVISIBLE) && Enterprise.containsFeature(Enterprise.INVISIBLE_LOGIN_FEATURE)) PRESENCES.add(invisible);
    }

    private PresenceManager() {
    }

    /**
     * Returns true if the user is online.
     *
     * @param jid the JID of the user.
     * @return true if online.
     */
    public static boolean isOnline(BareJid jid) {
        Roster roster = SparkManager.getRoster();
        Presence presence = roster.getPresence(jid);
        return presence.isAvailable();
    }

    /**
     * Returns true if the user is online and their status is available or free to chat.
     *
     * @param jid the jid of the user.
     * @return true if the user is online and available.
     */
    public static boolean isAvailable(BareJid jid) {
        Roster roster = SparkManager.getRoster();
        Presence presence = roster.getPresence(jid);
        return presence.isAvailable() && !presence.isAway();
    }

    /**
     * Returns true if the user is online and their mode is available or free to chat.
     *
     * @param presence the users presence.
     * @return true if the user is online and their mode is available or free to chat.
     */
    public static boolean isAvailable(Presence presence) {
        return presence.isAvailable() && !presence.isAway();
    }

    /**
     * Returns the presence of a user.
     */
    public static Presence getPresence(BareJid jid) {
        if (jid.equals(SparkManager.getSessionManager().getUserBareAddress())) {
            return SparkManager.getWorkspace().getStatusBar().getPresence();
        } else {
            Roster roster = SparkManager.getRoster();
            return roster.getPresence(jid);
        }
    }

    /**
     * Returns the fully qualified jid of a user. May return {@code null}.
     *
     * @param jid the users bare JID (ex. derek@jivesoftware.com)
     * @return the fully qualified JID of a user (ex. derek@jivesoftware.com --> derek@jivesoftware.com/spark) or {@code null}.
     */
    public static EntityFullJid getFullyQualifiedJID(BareJid jid) {
        Roster roster = SparkManager.getRoster();
        Presence presence = roster.getPresence(jid);
        Jid result = presence.getFrom();
        return result.asEntityFullJidIfPossible();
    }

	public static String getJidFromMUCPresence(Presence presence) {		
		Collection<XmlElement> extensions = presence.getExtensions();
		for (XmlElement extension : extensions) {
			if (extension instanceof MUCUser) {
				final MUCUser mucUser = (MUCUser) extension;
				Jid fullJid = mucUser.getItem().getJid();
                if ( fullJid == null) {
                    return null;
                }
				return fullJid.asBareJid().toString();
			}
		}
		return null;
	}    

    /**
     * Returns the icon associated with a users presence.
     */
    public static Icon getIconFromPresence(Presence presence) {
        if (isInvisible(presence)) {
            return SparkRes.getImageIcon(SparkRes.Icon.CLEAR_BALL_ICON);
        }
        // Handle offline presence
        if (!presence.isAvailable()) {
            return SparkRes.getImageIcon(SparkRes.Icon.CLEAR_BALL_ICON);
        }
        // Check For ContactItem handlers
        Icon handlerIcon = SparkManager.getChatManager().getTabIconForContactHandler(presence);
        if (handlerIcon != null) {
            return handlerIcon;
        }
        if (isOnPhone(presence)) {
            return SparkRes.getImageIcon(SparkRes.Icon.ON_PHONE_IMAGE);
        }

        Presence.Mode presenceMode = presence.getMode();
        switch (presenceMode) {
            case available:
                return SparkRes.getImageIcon(SparkRes.Icon.GREEN_BALL);
            case chat:
                return SparkRes.getImageIcon(SparkRes.Icon.FREE_TO_CHAT_IMAGE);
            case away:
                return SparkRes.getImageIcon(SparkRes.Icon.IM_AWAY);
            case dnd:
                return SparkRes.getImageIcon(SparkRes.Icon.IM_DND);
            case xa:
                return SparkRes.getImageIcon(SparkRes.Icon.IM_XA);
            default:
                // never happens
                throw new IllegalStateException("Unexpected value: " + presenceMode);
        }
    }

    /**
     * Returns the Presence Map.
     */
    public static List<Presence> getPresences() {
        return PRESENCES;
    }
    
    public static boolean isOnPhone(Presence presence) {
    	Presence.Mode presenceMode = presence.getMode();
        return presence.getStatus() != null &&
            presence.getStatus().contains(Res.getString("status.on.phone")) &&
            presenceMode == Presence.Mode.away;
    }

    public static boolean isInvisible(Presence presence) {
        return presence != null && presence.getType() == Presence.Type.unavailable 
                && (Res.getString("status.invisible").equalsIgnoreCase(presence.getStatus())
                		|| isNullOrEmpty(presence.getStatus()))
                && Presence.Mode.available == presence.getMode();
    }

    /**
     * Whether the user may let a contact know that they are active; see {@link #findActivityVisibility(Jid)}.
     */
    public enum ActivityVisibility {
        /**
         * The user may let the contact know that they are active.
         */
        VISIBLE,
        /**
         * The user may not let the contact know that they are active.
         */
        HIDDEN,
        /**
         * Not known yet, as the privacy lists are not known: they are loading or being updated, or that failed.
         */
        UNKNOWN
    }

    /**
     * Checks whether the user may let a contact know that they are active, for example by telling the contact that a
     * message was read, that a message arrived, or that the user is typing. That is not the case while the user is
     * invisible, when the contact is not subscribed to the user's presence, or when the privacy list that the server
     * applies hides the user's presence from them. Until the privacy lists are known, the answer is
     * {@link ActivityVisibility#UNKNOWN}, so that the outcome does not depend on timing. Messages that reveal activity
     * without being written by the user should only be sent when this returns {@link ActivityVisibility#VISIBLE}.
     */
    public static ActivityVisibility findActivityVisibility(Jid contact) {
        BareJid bare = contact.asBareJid();
        PrivacyManager privacy = PrivacyManager.findLoaded();
        String reason;
        ActivityVisibility result = ActivityVisibility.HIDDEN;
        if (isInvisible(SparkManager.getWorkspace().getStatusBar().getPresence())) {
            reason = "the user is invisible";
        } else if (!SparkManager.getRoster().isSubscribedToMyPresence(bare)) {
            reason = "they are not subscribed to the user's presence";
        } else if (privacy == null) {
            reason = "the privacy lists are not known yet";
            result = ActivityVisibility.UNKNOWN;
        } else if (privacy.isPresenceHiddenFrom(bare)) {
            reason = "the privacy list hides the user's presence from them";
        } else {
            return ActivityVisibility.VISIBLE;
        }
        Log.debug("Not showing activity to " + bare + ", as " + reason + ".");
        return result;
    }

    /**
     * Checks whether the user may let a contact know that they are active: true only when
     * {@link #findActivityVisibility(Jid)} is {@link ActivityVisibility#VISIBLE}.
     */
    public static boolean isActivityVisibleTo(Jid contact) {
        return findActivityVisibility(contact) == ActivityVisibility.VISIBLE;
    }

    public static Presence getAvailablePresence() {
        return PRESENCES.get(1);
    }

    public static Presence getUnavailablePresence() {
        return PRESENCES.get(6);
    }

    public static boolean areEqual(Presence p1, Presence p2) {
        if (p1 == p2)
           return true;
        
        if (p1 == null || p2 == null)
            return false;
        
       return p1.getType() == p2.getType() && p1.getMode() == p2.getMode()
               && p1.getStatus().equals(p2.getStatus());
    }

}

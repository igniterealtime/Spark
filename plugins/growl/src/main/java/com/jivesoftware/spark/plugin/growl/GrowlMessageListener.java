/**
 * Copyright (C) 2004-2011 Jive Software, 2026 Ignite Realtime Foundation. All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.jivesoftware.spark.plugin.growl;

import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.ui.ChatFrame;
import org.jivesoftware.spark.ui.ChatRoom;
import org.jivesoftware.spark.ui.GlobalMessageListener;
import org.jivesoftware.spark.util.log.Log;
import org.jxmpp.jid.BareJid;

import javax.swing.*;
import java.util.Objects;

/**
 * {@link GrowlMessageListener} implements the {@link GlobalMessageListener} and
 * creates Growl Notifications on Message received
 *
 * @author Wolf Posdorfer
 */
public class GrowlMessageListener implements GlobalMessageListener
{
    private final GrowlTalker talker;

    public GrowlMessageListener( GrowlTalker talker )
    {
        this.talker = Objects.requireNonNull(talker);
    }

    @Override
    public void messageReceived(final ChatRoom chatRoom, final Message message )
    {
        if (chatRoom.isOwnMessage(message)) {
            Log.debug("Suppressing Growl notification: sender of message " + message.getStanzaId() + " is the local user.");
            return;
        }
        SwingUtilities.invokeLater(() -> {
                                        final ChatFrame chatFrame = SparkManager.getChatManager().getChatContainer().getChatFrame();
                                        if ( !chatFrame.isInFocus() )
                                        {
                                            showGrowlNotification( message );
                                        }
        });
    }

    /**
     * Show a global Growl Notification
     */
    private void showGrowlNotification( Message message )
    {
        try
        {
            BareJid jid = message.getFrom().asBareJid();
            String displayName = SparkManager.getUserManager().getDisplayName(jid);
            talker.sendNotificationWithCallback( displayName, message.getBody(), jid.toString() );
        }
        catch ( Exception e )
        {
            Log.error( e.getMessage(), e );
        }
    }

    @Override
    public void messageSent(ChatRoom room, Message message )
    {}
}

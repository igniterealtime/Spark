package org.jivesoftware.spark.roar.displaytype;

import org.jivesoftware.resource.Res;
import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smackx.jiveproperties.packet.JivePropertiesExtension;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.ui.ChatRoom;

/**
 * Utility methods for popups
 * 
 * @author w.posdorfer
 */
public final class RoarPopupHelper {

    /**
     * Returns the Nickname of the person sending the message
     */
    public static String getNickname(ChatRoom room, Message message) {
        String displayName;
        if (room.getChatType() == Message.Type.groupchat) {
            displayName = message.getFrom().getResourceOrEmpty().toString();
        } else {
            displayName = SparkManager.getUserManager().getDisplayName(message.getFrom().asBareJid());
        }

        final JivePropertiesExtension extension = message.getExtension(JivePropertiesExtension.class);
        final boolean broadcast = extension != null && extension.getProperty( "broadcast" ) != null;
        if ((broadcast || message.getType() == Message.Type.normal || message.getType() == Message.Type.headline)
                && message.getBody() != null) {
            displayName = Res.getString("broadcast") + " - " + displayName;
        }
        return displayName;
    }
}

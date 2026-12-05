package org.jivesoftware.spark.util;

import org.apache.commons.lang3.Strings;
import org.jivesoftware.spark.SparkManager;
import org.jxmpp.jid.EntityBareJid;
import org.jxmpp.jid.EntityJid;
import org.jxmpp.jid.impl.JidCreate;
import org.jxmpp.stringprep.XmppStringprepException;
import org.jxmpp.util.XmppStringUtils;

import java.io.File;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.substringBefore;

public class JidUtils {
    public static File jidAsFileName(EntityJid jid, String suffix) {
        // contact: tybalt@capulet.lit
        //  chat: room@chat.capulet.lit
        // 1-1 PM in chat: room@chat.capulet.lit%2fTybalt
        String fileJid = jid.asUrlEncodedString().replace("%40", "@");
        return new File(SparkManager.getTranscriptDir(), fileJid + suffix);
    }

    /**
     * Cleanup bare JID from user typed or copied string: trimmed, without protocol, resource:
     * tybalt@capulet.lit/Spark => tybalt@capulet.lit
     * xmpp:tybalt@capulet.lit?message => tybalt@capulet.lit
     * https://xmpp.link/#tybalt@capulet.lit => tybalt@capulet.lit
     * @return cleaned JID that still may be not valid.
     */
    public static String escapeBareJid(String jidStr) {
        if (isBlank(jidStr)) {
            return "";
        }
        jidStr = jidStr.trim();
        jidStr = substringBefore(jidStr, '?');
        jidStr = Strings.CS.removeStart(jidStr, "xmpp:");
        jidStr = Strings.CS.removeStart(jidStr, "https://xmpp.link/#");
        return XmppStringUtils.parseBareJid(jidStr);
    }

    public static EntityBareJid escapeToEntityBareJid(String jidStr) {
        jidStr = escapeBareJid(jidStr);
        if (isBlank(jidStr)) {
            return null;
        }
        if (!jidStr.contains("@")) {
            // Append own server address
            jidStr = jidStr + "@" + SparkManager.getConnection().getXMPPServiceDomain();
        }
        try {
            return JidCreate.entityBareFromUnescaped(jidStr);
        } catch (XmppStringprepException ignored) {
            return null;
        }
    }
}

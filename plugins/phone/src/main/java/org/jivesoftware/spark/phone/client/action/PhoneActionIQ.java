package org.jivesoftware.spark.phone.client.action;

import org.jivesoftware.smack.packet.IQ;

import javax.xml.namespace.QName;

/**
 * The <tt>phone-action</tt> IQ understood by the Asterisk-IM Openfire plugin.
 * <p>
 * Dialling is a 'set' carrying either an extension or a JID:
 * <pre>
 * &lt;iq type="set"&gt;
 *     &lt;phone-action xmlns="http://jivesoftware.com/xmlns/phone" type="DIAL"&gt;
 *         &lt;extension&gt;601&lt;/extension&gt;
 *     &lt;/phone-action&gt;
 * &lt;/iq&gt;
 * </pre>
 */
public class PhoneActionIQ extends IQ {
    public static final String ELEMENT = "phone-action";
    public static final String NAMESPACE = "http://jivesoftware.com/xmlns/phone";
    public static final QName QNAME = new QName(NAMESPACE, ELEMENT);

    public enum ActionType {DIAL, FORWARD}

    private final ActionType actionType;
    private String extension;
    private String jid;

    public PhoneActionIQ(ActionType actionType) {
        super(ELEMENT, NAMESPACE);
        this.actionType = actionType;
    }

    public ActionType getActionType() {
        return actionType;
    }

    public void setExtension(String extension) {
        this.extension = extension;
    }

    public void setJid(String jid) {
        this.jid = jid;
    }

    @Override
    protected IQChildElementXmlStringBuilder getIQChildElementBuilder(IQChildElementXmlStringBuilder xml) {
        xml.attribute("type", actionType);
        xml.rightAngleBracket();
        xml.optElement("extension", extension);
        xml.optElement("jid", jid);
        return xml;
    }
}

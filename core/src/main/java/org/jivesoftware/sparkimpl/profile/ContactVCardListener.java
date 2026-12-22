/**
 * Copyright (C) 2026 Ignite Realtime Foundation. All rights reserved.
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
package org.jivesoftware.sparkimpl.profile;

import org.jivesoftware.smackx.vcardtemp.packet.VCard;
import org.jxmpp.jid.EntityBareJid;

/**
 * Listens for vCards of other entities (contacts, chat rooms) that {@link VCardManager} has loaded from the server.
 *
 * {@link VCardManager#getVCard(org.jxmpp.jid.BareJid)} returns an empty vCard straight away when it has none cached yet,
 * and loads the real one in the background. UI that shows vCard information for longer than a moment should register
 * this listener to redraw once the real vCard arrives. For changes to the user's own vCard, use {@link VCardListener}.
 *
 * @see VCardManager#addContactVCardListener(ContactVCardListener)
 */
@FunctionalInterface
public interface ContactVCardListener {

    /**
     * Invoked on the Swing event dispatch thread after a vCard was loaded from the server, both when it was not known
     * before and when a cached copy was refreshed.
     *
     * @param jid   the bare JID that the vCard belongs to.
     * @param vcard the vCard that was loaded.
     */
    void vcardLoaded(EntityBareJid jid, VCard vcard);
}

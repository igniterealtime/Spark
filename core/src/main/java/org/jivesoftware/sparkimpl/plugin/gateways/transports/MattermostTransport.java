/**
 * Copyright (C) 2026 Ignite Realtime. All rights reserved.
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
package org.jivesoftware.sparkimpl.plugin.gateways.transports;

import org.jivesoftware.resource.Res;
import org.jivesoftware.resource.SparkRes;
import org.jxmpp.jid.DomainBareJid;

import javax.swing.Icon;

public class MattermostTransport extends Transport {
    public MattermostTransport(DomainBareJid xmppServiceDomain, String xmppServiceName) {
        super(xmppServiceDomain, xmppServiceName);
    }

    @Override
    public String getTitle() {
        return Res.getString("message.register.transports");
    }

    @Override
    public String getInstructions() {
        return Res.getString("message.enter.mattermost");
    }

    @Override
    public Icon getIcon() {
        return SparkRes.getImageIcon(SparkRes.Icon.MATTERMOST_TRANSPORT_ACTIVE_IMAGE);
    }

    @Override
    public Icon getInactiveIcon() {
        return SparkRes.getImageIcon(SparkRes.Icon.MATTERMOST_TRANSPORT_INACTIVE_IMAGE);
    }

    @Override
    public String getName() {
        return "Mattermost";
    }

    @Override
    public boolean requiresUsername() {
        return true;
    }

    @Override
    public boolean requiresPassword() {
        return true;
    }

    @Override
    public boolean requiresNickname() {
        return false;
    }
}

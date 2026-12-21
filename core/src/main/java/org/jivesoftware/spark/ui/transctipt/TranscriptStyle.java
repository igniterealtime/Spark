/*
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
package org.jivesoftware.spark.ui.transctipt;

import org.jivesoftware.resource.Res;

/**
 * The ways in which a {@link TranscriptWindow} can lay out the messages of a conversation.
 */
public enum TranscriptStyle {

    /**
     * Every message on its own line, as <tt>(10:03) Guus: Hello everyone!</tt>
     */
    CLASSIC("transcript.style.classic"),

    /**
     * Consecutive messages of one sender are grouped under a header that holds the sender's name and the time.
     * Quotes, code blocks and notifications are each set apart visually.
     */
    GROUPED("transcript.style.grouped");

    private final String i18nKey;

    TranscriptStyle(String i18nKey) {
        this.i18nKey = i18nKey;
    }

    /**
     * Get the localized name of this style, for display to the end user.
     */
    public String getDisplayName() {
        return Res.getString(i18nKey);
    }

    /**
     * Get the renderer that lays out transcript entries in this style.
     */
    TranscriptRenderer getRenderer() {
        switch (this) {
            case GROUPED:
                return GroupedTranscriptRenderer.INSTANCE;
            default:
                return ClassicTranscriptRenderer.INSTANCE;
        }
    }

    /**
     * Find the style by its name, falling back to {@link #CLASSIC} when the name is null or not recognized.
     */
    public static TranscriptStyle find(String name) {
        if (name == null) {
            return CLASSIC;
        }
        for (TranscriptStyle style : values()) {
            if (style.name().equalsIgnoreCase(name.trim())) {
                return style;
            }
        }
        return CLASSIC;
    }
}

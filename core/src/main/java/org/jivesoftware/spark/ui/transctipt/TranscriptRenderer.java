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

import javax.swing.text.BadLocationException;

/**
 * A layout for conversations: it adds the entries of a {@link TranscriptWindow} to the window's document.
 *
 * Spark offers a classic and a grouped layout. Plugins can offer more by registering an implementation with
 * {@link TranscriptRenderers#register(TranscriptRenderer)}; the user then finds it among the message styles in the
 * appearance preferences. Implementations are shared by all windows, so they should not keep state of their own.
 *
 * A renderer is free in how it shows the entries that it knows, such as {@link MessageEntry},
 * {@link CustomTextEntry} and {@link StartOfDayEntry}. It must add every other entry, including those that plugins
 * define, with {@link TranscriptWindowEntry#addInOwnLayout(org.jivesoftware.spark.ui.ChatArea)}, and it must end what
 * it adds with a line break, so that the next entry starts on a new line. Subclasses of the built-in entries count as
 * other entries: plugins use them to change how an entry looks, by overriding its {@code addTo} method.
 */
public interface TranscriptRenderer {

    /**
     * Get the identifier of this layout, which is stored in the user's preferences. It must be unique and must not
     * change between versions, or the user's choice is lost.
     */
    String getId();

    /**
     * Get the localized name of this layout, for display to the user.
     */
    String getDisplayName();

    /**
     * Adds an entry to the end of the window's document. Called on the event dispatch thread.
     *
     * @param window the window to add the entry to.
     * @param entry the entry to add.
     * @param previous the entry that was added to the window just before this one, or null if there is none. Useful
     *                 to relate entries, for example to group consecutive messages of one sender.
     */
    void render(TranscriptWindow window, TranscriptWindowEntry entry, TranscriptWindowEntry previous) throws BadLocationException;
}

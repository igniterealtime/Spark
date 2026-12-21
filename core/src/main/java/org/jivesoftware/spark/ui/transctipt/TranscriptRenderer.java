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
 * Lays out the entries of a {@link TranscriptWindow} in its document. Each {@link TranscriptStyle} has its own
 * implementation. Entry types that a renderer does not know lay themselves out, through
 * {@link TranscriptWindowEntry#addTo(org.jivesoftware.spark.ui.ChatArea)}.
 */
interface TranscriptRenderer {

    /**
     * Adds an entry to the end of the window's document.
     *
     * @param window the window to add the entry to.
     * @param entry the entry to add.
     * @param previous the entry that was added to the window just before this one, or null if there is none.
     */
    void render(TranscriptWindow window, TranscriptWindowEntry entry, TranscriptWindowEntry previous) throws BadLocationException;
}

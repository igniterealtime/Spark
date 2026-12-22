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

import org.junit.Test;

import java.awt.Color;
import java.time.ZonedDateTime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for recognising actions (<tt>/me waves</tt>, XEP-0245) with {@link MessageEntry#isAction()}.
 */
public class MessageEntryActionTest {

    /**
     * Creates a message with the given text.
     */
    private static MessageEntry message(String text) {
        return new MessageEntry(ZonedDateTime.now(), false, "Guus", Color.BLUE, text, Color.BLACK, null);
    }

    /**
     * A body that starts with "/me " is an action, and its action text is what follows.
     */
    @Test
    public void meCommandIsAction() {
        // Setup test fixture.
        MessageEntry entry = message("/me waves");

        // Execute system under test.
        boolean result = entry.isAction();

        // Verify result.
        assertTrue("A body starting with '/me ' should be an action.", result);
        assertEquals("The action text should be the body without '/me '.", "waves", entry.getActionText());
    }

    /**
     * Bodies that merely resemble the command are not actions, following the examples of XEP-0245.
     */
    @Test
    public void lookAlikesAreNoAction() {
        // Setup test fixture.
        MessageEntry noSpace = message("/meshrugs in disgust");
        MessageEntry leadingSpace = message(" /me shrugs in disgust");
        MessageEntry quoted = message("\"/me shrugs in disgust\"");

        // Execute system under test.
        boolean noSpaceResult = noSpace.isAction();
        boolean leadingSpaceResult = leadingSpace.isAction();
        boolean quotedResult = quoted.isAction();

        // Verify result.
        assertFalse("'/me' without a following space should not be an action.", noSpaceResult);
        assertFalse("'/me ' after a leading space should not be an action.", leadingSpaceResult);
        assertFalse("A quoted '/me ' should not be an action.", quotedResult);
    }
}

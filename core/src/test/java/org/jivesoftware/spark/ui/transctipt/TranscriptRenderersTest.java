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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * Tests for finding, registering and unregistering layouts with {@link TranscriptRenderers}.
 */
public class TranscriptRenderersTest {

    /**
     * A layout that adds nothing, standing in for one that a plugin offers.
     */
    private static final class PluginRenderer implements TranscriptRenderer {
        private final String id;

        /**
         * Creates a layout with the given identifier.
         */
        PluginRenderer(String id) {
            this.id = id;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public String getDisplayName() {
            return "Bubbles";
        }

        @Override
        public void render(TranscriptWindow window, TranscriptWindowEntry entry, TranscriptWindowEntry previous) {
        }
    }

    /**
     * A stored identifier is found regardless of case and surrounding whitespace, which also keeps values that were
     * stored in upper case readable.
     */
    @Test
    public void findIgnoresCaseAndWhitespace() {
        // Setup test fixture.
        String stored = " GROUPED ";

        // Execute system under test.
        TranscriptRenderer result = TranscriptRenderers.find(stored);

        // Verify result.
        assertEquals("A stored ' GROUPED ' should be read as the grouped layout.", "grouped", result.getId());
    }

    /**
     * A missing value falls back to the default layout.
     */
    @Test
    public void findFallsBackToDefaultForNull() {
        // Setup test fixture.
        String stored = null;

        // Execute system under test.
        TranscriptRenderer result = TranscriptRenderers.find(stored);

        // Verify result.
        assertSame("Without a stored value, the default layout should be used.", TranscriptRenderers.getDefault(), result);
    }

    /**
     * An identifier of a layout that is not available, for example of a removed plugin, falls back to the default.
     */
    @Test
    public void findFallsBackToDefaultForUnknownId() {
        // Setup test fixture.
        String stored = "bubbles";

        // Execute system under test.
        TranscriptRenderer result = TranscriptRenderers.find(stored);

        // Verify result.
        assertSame("An unknown stored value should fall back to the default layout.", TranscriptRenderers.getDefault(), result);
    }

    /**
     * A registered layout can be found and is listed after Spark's own, and is no longer found once unregistered.
     */
    @Test
    public void registeredLayoutIsAvailableUntilUnregistered() {
        // Setup test fixture.
        TranscriptRenderer bubbles = new PluginRenderer("test-bubbles");

        // Execute system under test.
        TranscriptRenderers.register(bubbles);
        TranscriptRenderer found;
        int index;
        boolean removed;
        try {
            found = TranscriptRenderers.find("test-bubbles");
            index = TranscriptRenderers.getAll().indexOf(bubbles);
        } finally {
            removed = TranscriptRenderers.unregister(bubbles);
        }

        // Verify result.
        assertSame("A registered layout should be found by its identifier.", bubbles, found);
        assertEquals("A registered layout should be listed after Spark's own two layouts.", 2, index);
        assertTrue("Unregistering an available layout should report that it was removed.", removed);
        assertSame("An unregistered layout should no longer be found.", TranscriptRenderers.getDefault(), TranscriptRenderers.find("test-bubbles"));
    }

    /**
     * A layout cannot be registered with an identifier that is already taken, as the stored choice would be ambiguous.
     */
    @Test
    public void registerRejectsDuplicateId() {
        // Setup test fixture.
        TranscriptRenderer impostor = new PluginRenderer("Classic");

        // Execute system under test.
        IllegalArgumentException result = assertThrows("Registering a second layout with the identifier 'classic' should be refused.", IllegalArgumentException.class, () -> TranscriptRenderers.register(impostor));

        // Verify result.
        assertFalse("A refused layout should not be listed.", TranscriptRenderers.getAll().contains(impostor));
        assertTrue("The refusal should name the identifier.", result.getMessage().contains("Classic"));
    }

    /**
     * The default layout cannot be unregistered, so that there is always a layout to fall back to.
     */
    @Test
    public void unregisterRejectsDefault() {
        // Setup test fixture.
        TranscriptRenderer fallback = TranscriptRenderers.getDefault();

        // Execute system under test.
        assertThrows("Unregistering the default layout should be refused.", IllegalArgumentException.class, () -> TranscriptRenderers.unregister(fallback));

        // Verify result.
        assertSame("The default layout should still be found.", fallback, TranscriptRenderers.find("classic"));
    }

    /**
     * An identifier with surrounding whitespace is refused, as the stored choice is compared without it and would
     * never find the layout again.
     */
    @Test
    public void registerRejectsIdWithSurroundingWhitespace() {
        // Setup test fixture.
        TranscriptRenderer padded = new PluginRenderer("bubbles ");

        // Execute system under test.
        assertThrows("Registering a layout with identifier 'bubbles ' should be refused.", IllegalArgumentException.class, () -> TranscriptRenderers.register(padded));

        // Verify result.
        assertFalse("A refused layout should not be listed.", TranscriptRenderers.getAll().contains(padded));
    }
}

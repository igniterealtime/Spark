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

/**
 * Tests for reading a stored {@link TranscriptStyle} with {@link TranscriptStyle#find(String)}.
 */
public class TranscriptStyleTest {

    /**
     * A stored name is found regardless of case and surrounding whitespace.
     */
    @Test
    public void findIgnoresCaseAndWhitespace() {
        // Setup test fixture.
        String stored = " grouped ";

        // Execute system under test.
        TranscriptStyle result = TranscriptStyle.find(stored);

        // Verify result.
        assertEquals("A stored ' grouped ' should be read as the grouped style.", TranscriptStyle.GROUPED, result);
    }

    /**
     * A missing value falls back to the classic style.
     */
    @Test
    public void findFallsBackToClassicForNull() {
        // Setup test fixture.
        String stored = null;

        // Execute system under test.
        TranscriptStyle result = TranscriptStyle.find(stored);

        // Verify result.
        assertEquals("Without a stored value, the classic style should be used.", TranscriptStyle.CLASSIC, result);
    }

    /**
     * An unrecognized value, for example from a newer version of Spark, falls back to the classic style.
     */
    @Test
    public void findFallsBackToClassicForUnknownName() {
        // Setup test fixture.
        String stored = "BUBBLES";

        // Execute system under test.
        TranscriptStyle result = TranscriptStyle.find(stored);

        // Verify result.
        assertEquals("An unknown stored value should fall back to the classic style.", TranscriptStyle.CLASSIC, result);
    }
}

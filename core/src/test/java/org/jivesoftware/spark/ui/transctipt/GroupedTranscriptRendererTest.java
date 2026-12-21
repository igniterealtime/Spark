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
 * Tests for the helpers of {@link GroupedTranscriptRenderer}.
 */
public class GroupedTranscriptRendererTest {

    private static final ZonedDateTime NOON = ZonedDateTime.parse("2026-12-21T12:00:00+01:00[Europe/Amsterdam]");

    /**
     * A message sent shortly after the previous one is grouped with it.
     */
    @Test
    public void shortGapIsWithinGroupingPeriod() {
        // Setup test fixture.
        ZonedDateTime later = NOON.plusMinutes(2);

        // Execute system under test.
        boolean result = GroupedTranscriptRenderer.isWithinGroupingPeriod(NOON, later);

        // Verify result.
        assertTrue("A message two minutes after the previous one should be grouped with it.", result);
    }

    /**
     * A message sent exactly at the end of the grouping period is still grouped.
     */
    @Test
    public void gapOfExactlyGroupingPeriodIsWithin() {
        // Setup test fixture.
        ZonedDateTime later = NOON.plus(GroupedTranscriptRenderer.GROUPING_PERIOD);

        // Execute system under test.
        boolean result = GroupedTranscriptRenderer.isWithinGroupingPeriod(NOON, later);

        // Verify result.
        assertTrue("A message exactly one grouping period later should still be grouped.", result);
    }

    /**
     * A message sent after a long pause starts a new group.
     */
    @Test
    public void longGapIsOutsideGroupingPeriod() {
        // Setup test fixture.
        ZonedDateTime later = NOON.plus(GroupedTranscriptRenderer.GROUPING_PERIOD).plusSeconds(1);

        // Execute system under test.
        boolean result = GroupedTranscriptRenderer.isWithinGroupingPeriod(NOON, later);

        // Verify result.
        assertFalse("A message after the grouping period should start a new group.", result);
    }

    /**
     * A message that is older than the previous one (delivered out of order) starts a new group.
     */
    @Test
    public void earlierMessageIsOutsideGroupingPeriod() {
        // Setup test fixture.
        ZonedDateTime earlier = NOON.minusSeconds(1);

        // Execute system under test.
        boolean result = GroupedTranscriptRenderer.isWithinGroupingPeriod(NOON, earlier);

        // Verify result.
        assertFalse("A message older than the previous one should not be grouped with it.", result);
    }

    /**
     * Mixing two colors at the given weight blends each channel.
     */
    @Test
    public void mixBlendsChannels() {
        // Setup test fixture.
        Color black = Color.BLACK;
        Color white = Color.WHITE;

        // Execute system under test.
        Color result = GroupedTranscriptRenderer.mix(black, white, 0.25f);

        // Verify result.
        assertEquals("A quarter of the way from black to white should be a dark grey.", new Color(64, 64, 64), result);
    }

    /**
     * Weights outside the range 0 to 1 are clamped.
     */
    @Test
    public void mixClampsWeight() {
        // Setup test fixture.
        Color red = Color.RED;
        Color blue = Color.BLUE;

        // Execute system under test.
        Color result = GroupedTranscriptRenderer.mix(red, blue, 1.5f);

        // Verify result.
        assertEquals("A weight above 1 should give the second color.", blue, result);
    }
}

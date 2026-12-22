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
package org.jivesoftware.spark.ui;

import org.junit.Test;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.Point;
import java.lang.reflect.InvocationTargetException;

import static org.junit.Assert.assertEquals;

/**
 * Tests that {@link BottomPinner} keeps a scrolled view at its bottom when its size changes.
 */
public class BottomPinnerTest {

    /**
     * Runs a test on the event dispatch thread, as Swing requires, so that it does not race with the events that
     * Swing handles there. A failed assertion is passed on as it is, so that its message is reported.
     */
    private static void onEdt(Runnable test) throws Exception {
        try {
            SwingUtilities.invokeAndWait(test);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Error) {
                throw (Error) e.getCause();
            }
            throw e;
        }
    }

    /**
     * Creates a scroll pane of the given height around a view of 1000 pixels high, with a pinner installed.
     */
    private static JScrollPane scrollPane(int height) {
        JPanel view = new JPanel();
        view.setPreferredSize(new Dimension(100, 1000));
        JScrollPane pane = new JScrollPane(view);
        BottomPinner.install(pane.getViewport());
        resize(pane, height);
        return pane;
    }

    /**
     * Gives the scroll pane a new height and lays it out, as Swing does when its window changes.
     */
    private static void resize(JScrollPane pane, int height) {
        pane.setSize(120, height);
        pane.doLayout();
        pane.getViewport().doLayout();
    }

    /**
     * Get the lowest visible pixel of the view.
     */
    private static int visibleBottom(JScrollPane pane) {
        JViewport viewport = pane.getViewport();
        return viewport.getViewPosition().y + viewport.getExtentSize().height;
    }

    /**
     * A view that was scrolled to its bottom stays there when the viewport gets smaller.
     */
    @Test
    public void staysAtBottomWhenShrinking() throws Exception {
        onEdt(() -> {
            // Setup test fixture.
            JScrollPane pane = scrollPane(300);
            pane.getViewport().setViewPosition(new Point(0, 1000 - pane.getViewport().getExtentSize().height));

            // Execute system under test.
            resize(pane, 250);

            // Verify result.
            assertEquals("The bottom of the view should still be visible after the viewport got smaller.", 1000, visibleBottom(pane));
        });
    }

    /**
     * A view that the user scrolled away from its bottom keeps its position when the viewport gets smaller.
     */
    @Test
    public void keepsPositionAwayFromBottom() throws Exception {
        onEdt(() -> {
            // Setup test fixture.
            JScrollPane pane = scrollPane(300);
            pane.getViewport().setViewPosition(new Point(0, 100));

            // Execute system under test.
            resize(pane, 250);

            // Verify result.
            assertEquals("A view scrolled away from its bottom should keep its position.", 100, pane.getViewport().getViewPosition().y);
        });
    }

    /**
     * A view at its bottom stays there when the view itself grows, as when text wraps in a narrower window.
     */
    @Test
    public void staysAtBottomWhenViewGrows() throws Exception {
        onEdt(() -> {
            // Setup test fixture.
            JScrollPane pane = scrollPane(300);
            pane.getViewport().setViewPosition(new Point(0, 1000 - pane.getViewport().getExtentSize().height));
            JPanel view = (JPanel) pane.getViewport().getView();

            // Execute system under test.
            view.setPreferredSize(new Dimension(100, 1200));
            pane.getViewport().doLayout();

            // Verify result.
            assertEquals("The bottom of the view should still be visible after the view grew.", 1200, visibleBottom(pane));
        });
    }

    /**
     * A view at its bottom stays there when it first shrinks and then grows again, as when a redraw briefly makes a
     * transcript shorter.
     */
    @Test
    public void staysAtBottomWhenViewShrinksThenGrows() throws Exception {
        onEdt(() -> {
            // Setup test fixture.
            JScrollPane pane = scrollPane(300);
            pane.getViewport().setViewPosition(new Point(0, 1000 - pane.getViewport().getExtentSize().height));
            JPanel view = (JPanel) pane.getViewport().getView();
            view.setPreferredSize(new Dimension(100, 800));
            pane.getViewport().doLayout();
            assertEquals("The view should be at the bottom of its shorter size after it shrank.", 800, visibleBottom(pane));

            // Execute system under test.
            view.setPreferredSize(new Dimension(100, 1000));
            pane.getViewport().doLayout();

            // Verify result.
            assertEquals("The bottom of the view should still be visible after it shrank and grew again.", 1000, visibleBottom(pane));
        });
    }

    /**
     * A view a few pixels above its bottom, within the margin that still counts as the bottom, is moved to the bottom
     * when the viewport gets smaller.
     */
    @Test
    public void nearBottomCountsAsBottom() throws Exception {
        onEdt(() -> {
            // Setup test fixture.
            JScrollPane pane = scrollPane(300);
            pane.getViewport().setViewPosition(new Point(0, 1000 - pane.getViewport().getExtentSize().height - 4));

            // Execute system under test.
            resize(pane, 250);

            // Verify result.
            assertEquals("A view 4 pixels above its bottom should count as at the bottom, and be kept there.", 1000, visibleBottom(pane));
        });
    }

    /**
     * A view just beyond the margin that still counts as the bottom keeps its position when the viewport gets smaller.
     */
    @Test
    public void beyondMarginKeepsPosition() throws Exception {
        onEdt(() -> {
            // Setup test fixture.
            JScrollPane pane = scrollPane(300);
            int position = 1000 - pane.getViewport().getExtentSize().height - 5;
            pane.getViewport().setViewPosition(new Point(0, position));

            // Execute system under test.
            resize(pane, 250);

            // Verify result.
            assertEquals("A view 5 pixels above its bottom should keep its position.", position, pane.getViewport().getViewPosition().y);
        });
    }
}

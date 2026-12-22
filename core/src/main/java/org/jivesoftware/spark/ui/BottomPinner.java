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

import javax.swing.JViewport;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.Dimension;
import java.awt.Point;

/**
 * Keeps a scrolled view at its bottom when it was there and the viewport or the view changes size, for example when the
 * window shrinks or a row of tabs appears above it. Swing keeps the top of the visible part in place instead, which
 * hides the end of the view: in a chat transcript, the newest messages. A view that the user scrolled away from its
 * bottom keeps its position.
 */
public final class BottomPinner implements ChangeListener {

    /**
     * How close to the bottom, in pixels, still counts as being at the bottom.
     */
    private static final int SLACK = 4;

    private final JViewport viewport;
    private Dimension lastExtent;
    private Dimension lastView;
    private boolean atBottom = true;

    private BottomPinner(JViewport viewport) {
        this.viewport = viewport;
    }

    /**
     * Keeps the view of the given viewport at its bottom from now on, whenever it was there before a change of size.
     */
    public static BottomPinner install(JViewport viewport) {
        BottomPinner pinner = new BottomPinner(viewport);
        viewport.addChangeListener(pinner);
        return pinner;
    }

    @Override
    public void stateChanged(ChangeEvent e) {
        Dimension extent = viewport.getExtentSize();
        Dimension view = viewport.getViewSize();
        Point position = viewport.getViewPosition();
        boolean resized = !extent.equals(lastExtent) || !view.equals(lastView);
        lastExtent = extent;
        lastView = view;
        if (!resized) {
            // Only the position changed: the user scrolled, or the view was moved to show something.
            atBottom = isAtBottom(position, extent, view);
            return;
        }
        int bottom = Math.max(0, view.height - extent.height);
        if (atBottom && position.y != bottom) {
            viewport.setViewPosition(new Point(position.x, bottom));
            return;
        }
        // Swing may report an intermediate position before the new size, which made the view seem to have left its
        // bottom. Take the settled position, so that the next change of size is judged correctly.
        atBottom = isAtBottom(position, extent, view);
    }

    /**
     * Checks if the lowest visible pixel is at, or close to, the bottom of the view.
     */
    private static boolean isAtBottom(Point position, Dimension extent, Dimension view) {
        return position.y + extent.height >= view.height - SLACK;
    }
}

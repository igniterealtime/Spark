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

import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The layouts that conversations can be shown in, and the one that the user chose.
 *
 * Spark registers its classic and grouped layouts; plugins can add their own with {@link #register(TranscriptRenderer)}
 * and should remove them with {@link #unregister(TranscriptRenderer)} when they shut down. Open windows follow such
 * changes: when the layout that the user chose becomes available, or stops being available, they are laid out anew.
 * Until a chosen layout is registered, for example while Spark loads its plugins, the classic layout is used.
 */
public final class TranscriptRenderers {

    private static final List<TranscriptRenderer> renderers = new CopyOnWriteArrayList<>(List.of(ClassicTranscriptRenderer.INSTANCE, GroupedTranscriptRenderer.INSTANCE));

    private TranscriptRenderers() {
    }

    /**
     * Get the layout that is used when no other is chosen or available: the classic one.
     */
    public static TranscriptRenderer getDefault() {
        return ClassicTranscriptRenderer.INSTANCE;
    }

    /**
     * Get all available layouts, Spark's own first, then those of plugins in the order in which they were registered.
     */
    public static List<TranscriptRenderer> getAll() {
        return new ArrayList<>(renderers);
    }

    /**
     * Find a layout by its identifier, ignoring case and surrounding whitespace. Falls back to {@link #getDefault()}
     * when the identifier is null or no such layout is available.
     */
    public static TranscriptRenderer find(String id) {
        if (id == null) {
            return getDefault();
        }
        String wanted = id.trim();
        for (TranscriptRenderer renderer : renderers) {
            if (renderer.getId().equalsIgnoreCase(wanted)) {
                return renderer;
            }
        }
        return getDefault();
    }

    /**
     * Get the layout that the user chose, or {@link #getDefault()} if it is not available.
     */
    public static TranscriptRenderer getSelected() {
        String id = SettingsManager.getLocalPreferences().getTranscriptRendererId();
        TranscriptRenderer renderer = find(id);
        if (id != null && !renderer.getId().equalsIgnoreCase(id.trim())) {
            Log.debug("The chosen chat layout '" + id + "' is not available. Using '" + renderer.getId() + "' instead.");
        }
        return renderer;
    }

    /**
     * Makes a layout available. Open windows switch to it if it is the one that the user chose.
     *
     * @throws IllegalArgumentException if the identifier is blank or has surrounding whitespace, or if a layout with
     *                                  the same identifier is already available.
     */
    public static synchronized void register(TranscriptRenderer renderer) {
        Objects.requireNonNull(renderer);
        String id = Objects.requireNonNull(renderer.getId(), "A chat layout must have an identifier.");
        if (id.isBlank() || !id.equals(id.trim())) {
            throw new IllegalArgumentException("A chat layout identifier must not be blank or have surrounding whitespace: '" + id + "'.");
        }
        for (TranscriptRenderer existing : renderers) {
            if (existing.getId().equalsIgnoreCase(renderer.getId())) {
                throw new IllegalArgumentException("A chat layout with identifier '" + renderer.getId() + "' is already registered.");
            }
        }
        renderers.add(renderer);
        Log.debug("Registered chat layout '" + renderer.getId() + "'.");
        TranscriptWindow.applySelectedRenderer();
    }

    /**
     * Makes a layout unavailable. Open windows that use it switch to {@link #getDefault()}. The user's choice is kept,
     * so that it applies again when the layout is registered again. The default layout cannot be unregistered.
     *
     * @return true if the layout was available.
     */
    public static synchronized boolean unregister(TranscriptRenderer renderer) {
        if (renderer == getDefault()) {
            throw new IllegalArgumentException("The default chat layout cannot be unregistered.");
        }
        boolean removed = renderers.remove(renderer);
        if (removed) {
            Log.debug("Unregistered chat layout '" + renderer.getId() + "'.");
            TranscriptWindow.applySelectedRenderer();
        }
        return removed;
    }
}

/*
 * Copyright (C) 2017-2026 Ignite Realtime Foundation. All rights reserved.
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

import org.jivesoftware.sparkimpl.settings.local.SettingsManager;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * An entry that is prefixed with a time stamp.
 *
 * @author Guus der Kinderen, guus.der.kinderen@gmail.com
 */
public abstract class TimeStampedEntry extends TranscriptWindowEntry
{
    private final DateTimeFormatter format = DateTimeFormatter.ofPattern(SettingsManager.getLocalPreferences().getTimeFormat());

    protected TimeStampedEntry( ZonedDateTime timestamp, boolean isDelayed )
    {
        super( timestamp, isDelayed );
    }

    /**
     * Get the time of this entry, formatted as a prefix for the classic layout: <tt>(10:03) </tt>
     */
    protected String getFormattedTimestamp() {
        return "(" + getFormattedTime() + ") ";
    }

    /**
     * Get the time of this entry in the local time zone, formatted as configured by the user, without decoration.
     */
    protected String getFormattedTime() {
        return format.format(getTimestamp().toLocalTime());
    }
}

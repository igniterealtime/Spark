/**
 * Copyright (C) 2004-2011 Jive Software, 2026 Ignite Realtime Foundation. All rights reserved.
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
package org.jivesoftware.spark.plugin.jingle;

import org.jivesoftware.spark.util.TaskEngine;
import org.jivesoftware.spark.util.log.Log;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.net.URL;

import static org.jivesoftware.spark.plugin.jingle.JingleRes.RINGING;

public class Ringing {
    private static Clip ringing;

    static {
        URL soundFile = RINGING;
        try (AudioInputStream originalStream = AudioSystem.getAudioInputStream(soundFile)) {
            Clip clip = AudioSystem.getClip();
            clip.open(originalStream);
            ringing = clip;
        } catch (Exception e) {
            Log.warning("Unable to load sound: " + soundFile, e);
        }
    }

    public static void startRinging() {
        if (ringing == null) {
            return;
        }
        // Start the ringing.
        Runnable ringer = () -> {
            try {
                if (ringing.isRunning()) {
                    ringing.stop();
                }
                ringing.setFramePosition(0);
                ringing.loop(5);
            } catch (Exception e) {
                Log.error("Unable to play ring sound: " + e);
            }
        };
        TaskEngine.getInstance().submit(ringer);
    }

    public static void stopRinging() {
        if (ringing == null) {
            return;
        }

        if (ringing.isRunning()) {
            ringing.stop();
        }
    }

}

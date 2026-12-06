/**
 * Copyright (C) 2004-2011 Jive Software. All rights reserved.
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jivesoftware.sparkimpl.plugin.phone;

import com.sun.media.ExclusiveUse;
import com.sun.media.util.Registry;
import org.jivesoftware.spark.util.log.Log;

import javax.media.Format;
import javax.media.PlugInManager;
import javax.media.Renderer;
import javax.media.format.AudioFormat;

import java.awt.Frame;
import java.util.Vector;

public class JMFInit extends Frame implements Runnable {
    public JMFInit(String[] args, boolean visible) {
        super("Initializing JMF...");
        Registry.set("secure.allowCaptureFromApplets", true);
        Registry.set("secure.allowSaveFileFromApplets", true);

        updateTemp(args);
        try {
            Registry.commit();
        } catch (Exception e) {
            Log.warning("Failed to commit to JMFRegistry!");
        }

        Thread detectThread = new Thread(this);
        detectThread.run();
    }

    public static void start(boolean visible) {
        new JMFInit(null, visible);
    }

    @Override
    public void run() {
//        detectDirectAudio();
//        detectS8DirectAudio();
        detectCaptureDevices();
    }

    private void updateTemp(String[] args) {
        if (args == null || args.length == 0) {
            return;
        }
        String tempDir = args[0];
        Log.debug("Setting cache directory to " + tempDir);
        try {
            Registry.set("secure.cacheDir", tempDir);
            Registry.commit();
            Log.debug("Updated registry");
        } catch (Exception e) {
            Log.warning("Couldn't update registry!");
        }
    }

    private void detectCaptureDevices() {
        // check if JavaSound capture is available
        Log.warning("Looking for Audio capturer");
        try {
            Class<?> dsauto = Class.forName("DirectSoundAuto");
            dsauto.newInstance();
            Log.debug("Finished detecting DirectSound capturer");
        } catch (ThreadDeath td) {
            throw td;
        } catch (Exception ignored) {
            Log.warning("JavaSound capturer detection failed!");
        }

        try {
            Class<?> jsauto = Class.forName("JavaSoundAuto");
            jsauto.newInstance();
            Log.debug("Finished detecting JavaSound capturer");
        } catch (ThreadDeath td) {
            throw td;
        } catch (Exception ignored) {
            Log.warning("JavaSound capturer detection failed!");
        }

        /*
        // Check if VFWAuto or SunVideoAuto is available
        Log.debug("Looking for video capture devices");
        Class auto = null;
        Class autoPlus = null;
        try {
            auto = Class.forName("VFWAuto");
        }
        catch (Exception ignored) {
        }
        if (auto == null) {
            try {
                auto = Class.forName("SunVideoAuto");
            }
            catch (Exception ignored) {
            }
            try {
                autoPlus = Class.forName("SunVideoPlusAuto");
            }
            catch (Exception ignored) {
            }
        }
        if (auto == null) {
            try {
                auto = Class.forName("V4LAuto");
            }
            catch (Exception ignored) {
            }
        }
        try {
            Object instance = auto.newInstance();
            if (autoPlus != null) {
                Object instancePlus = autoPlus.newInstance();
            }
            Log.debug("Finished detecting video capture devices");
        }
        catch (ThreadDeath td) {
            throw td;
        }
        catch (Throwable ignored) {
            Log.warning("Capture device detection failed!");
        }
        */
    }

    private void detectDirectAudio() {
        Class<?> cls;
        int plType = PlugInManager.RENDERER;
        String dar = "com.sun.media.renderer.audio.DirectAudioRenderer";
        try {
            // Check if this is the Windows Performance Pack - hack
            Class.forName("VFWAuto");
            // Check if DS capture is supported, otherwise fail DS renderer
            // since NT doesn't have capture
            Class.forName("com.sun.media.protocol.dsound.DSound");
            // Find the renderer class and instantiate it.
            cls = Class.forName(dar);

            Renderer rend = (Renderer) cls.newInstance();
            try {
                // Set the format and open the device
                AudioFormat af = new AudioFormat(AudioFormat.LINEAR, 44100, 16, 2);
                rend.setInputFormat(af);
                rend.open();
                Format[] inputFormats = rend.getSupportedInputFormats();
                // Register the device
                PlugInManager.addPlugIn(dar, inputFormats, new Format[0], plType);
                // Move it to the top of the list
                Vector<String> rendList = PlugInManager.getPlugInList(null, null, plType);
                if (rendList.get(rendList.size() - 1).equals(dar)) {
                    rendList.remove(rendList.size() - 1);
                    rendList.add(0, dar);
                    PlugInManager.setPlugInList(rendList, plType);
                    PlugInManager.commit();
                    Log.debug("registered");
                }
                rend.close();
            } catch (Throwable t) {
                Log.error("Error ", t);
            }
        } catch (Throwable tt) {
            Log.error(tt);
        }
    }

    private void detectS8DirectAudio() {
        int plType = PlugInManager.RENDERER;
        String dar = "com.sun.media.renderer.audio.DirectAudioRenderer";
        try {
            // Check if this is the solaris Performance Pack - hack
            Class.forName("SunVideoAuto");
            // Find the renderer class and instantiate it.
            Class<?> cls = Class.forName(dar);
            Renderer rend = (Renderer) cls.newInstance();
            if (rend instanceof ExclusiveUse
                && !((ExclusiveUse) rend).isExclusive()) {
                // sol8+, DAR supports mixing
                Vector<String> rendList = PlugInManager.getPlugInList(null, null, plType);
                boolean found = false;
                for (int i = 0; i < rendList.size(); i++) {
                    String rname = rendList.get(i);
                    if (rname.equals(dar)) { // DAR is in the registry
                        found = true;
                        rendList.remove(i);
                        break;
                    }
                }

                if (found) {
                    rendList.add(0, dar);
                    PlugInManager.setPlugInList(rendList, plType);
                    PlugInManager.commit();
                }
            }
        } catch (Throwable tt) {
            // Nothing to do
            Log.error(tt);
        }
    }

}

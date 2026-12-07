/**
 * Copyright (C) 2004-2011 Jive Software. All rights reserved.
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
package org.jivesoftware.spark.roar;

import org.jivesoftware.Spark;
import org.jivesoftware.spark.roar.displaytype.*;
import org.jivesoftware.spark.util.log.Log;

import java.awt.*;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * RoarProperties file stuff
 *
 * @author Wolf Posdorfer
 */
public class RoarProperties {
    public static final String ACTIVE = "active";
    public static final String AMOUNT = "amount";
    public static final String ROARDISPLAYTYPE = "roardisplaytype";
    public static final String BACKGROUNDCOLOR = "backgroundcolor";
    public static final String HEADERCOLOR = "headercolor";
    public static final String TEXTCOLOR = "textcolor";
    public static final String DURATION = "duration";
    public static final String BACKGROUNDCOLOR_GROUP = "backgroundcolor.group";
    public static final String HEADERCOLOR_GROUP = "headercolor.group";
    public static final String TEXTCOLOR_GROUP = "textcolor.group";
    public static final String DURATION_GROUP = "duration.group";
    private static final Object LOCK = new Object();
    private static RoarProperties instance = null;
    private final Properties props;
    private final RoarDisplayType[] displayTypes = new RoarDisplayType[]{new TopRight(), new BottomRight(), new SparkToasterHandler(), new SystemNotification()};
    private File configFile;

    private RoarProperties() {
        props = new Properties();
        try {
            props.load(new FileInputStream(getConfigFile()));
        } catch (IOException ignored) {
            // Can't load ConfigFile
        }
    }

    public static RoarProperties getInstance() {
        synchronized (LOCK) {
            if (instance == null) {
                instance = new RoarProperties();
            }
            return instance;
        }
    }

    /**
     * Converts a {@link String} matching xxx,xxx,xxx to a {@link Color}<br>
     * where xxx is a number from 0 to 255
     */
    public static Color convertString(String s) {
        String[] arr = s.split(",");
        return new Color(Integer.parseInt(arr[0]), Integer.parseInt(arr[1]), Integer.parseInt(arr[2]));
    }

    /**
     * Converts a {@link Color} to a {@link String} in this format:<br>
     * <b>xxx,xxx,xxx</b> <br>
     * where xxx is a number from 0 to 255
     */
    public static String convertColor(Color color) {
        return color.getRed() + "," + color.getGreen() + "," + color.getBlue();
    }

    private File getConfigFile() {
        if (configFile == null) {
            configFile = new File(Spark.getSparkUserHome(), "roar.properties");
        }
        return configFile;
    }

    public void save() {
        try {
            props.store(new FileOutputStream(getConfigFile()), "Storing ROAR properties");
        } catch (Exception e) {
            Log.error(e);
        }
    }

    public List<RoarDisplayType> getDisplayTypes() {
        return Arrays.stream(displayTypes).filter(RoarDisplayType::isSupported).collect(Collectors.toList());
    }

    public boolean getShowingPopups() {
        return getBoolean(ACTIVE, false);
    }

    public void setShowingPopups(boolean popups) {
        setBoolean(ACTIVE, popups);
    }

    public Color getBackgroundColor() {
        return getColor(BACKGROUNDCOLOR, Color.WHITE);
    }

    public void setBackgroundColor(Color c) {
        setColor(BACKGROUNDCOLOR, c);
    }

    public Color getHeaderColor() {
        return getColor(HEADERCOLOR, new Color(255, 85, 0));
    }

    public void setHeaderColor(Color c) {
        setColor(HEADERCOLOR, c);
    }

    public Color getTextColor() {
        return getColor(TEXTCOLOR, Color.BLACK);
    }

    public void setTextColor(Color c) {
        setColor(TEXTCOLOR, c);
    }

    public int getDuration() {
        int dur = getDuration(DURATION);
        return dur < 0 ? 3000 : getDuration(DURATION);
    }

    public void setDuration(int dur) {
        setDuration(DURATION, dur);
    }

    public int getMaximumPopups() {
        return getAmount(AMOUNT);
    }

    public void setMaximumPopups(int amount) {
        setAmount(AMOUNT, amount);
    }

    public String getDisplayType() {
        return props.getProperty(ROARDISPLAYTYPE, displayTypes[0].getName()); // TopRight is default
    }

    public void setDisplayType(String classstring) {
        props.setProperty(ROARDISPLAYTYPE, classstring);
    }

    public RoarDisplayType getDisplayTypeClass() {
        String stringInProperty = getDisplayType();
        for (RoarDisplayType type : displayTypes) {
            if (type.getName().equals(stringInProperty)) {
                return type;
            }
        }
        return displayTypes[0]; // TopRight is default
    }

    public boolean getBoolean(String property, boolean defaultValue) {
        return Boolean.parseBoolean(props.getProperty(property, Boolean.toString(defaultValue)));
    }

    public void setBoolean(String property, boolean value) {
        props.setProperty(property, Boolean.toString(value));
    }

    public int getDuration(String property) {
        return Integer.parseInt(props.getProperty(property, "3000"));
    }

    public void setDuration(String property, int integer) {
        props.setProperty(property, "" + integer);
    }

    public int getAmount(String property) {
        return Integer.parseInt(props.getProperty(property, "4"));
    }

    public void setAmount(String property, int integer) {
        props.setProperty(property, "" + integer);
    }

    public void setColor(String property, Color color) {
        props.setProperty(property, convertColor(color));
    }

    public Color getColor(String property, Color defaultcolor) {
        try {
            return convertString(props.getProperty(property));
        } catch (Exception e) {
            return defaultcolor;
        }
    }

}

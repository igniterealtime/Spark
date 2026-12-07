package org.jivesoftware.spark.roar;

import org.jivesoftware.spark.util.log.Log;

import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

public class RoarResources {
    private static final PropertyResourceBundle prb = (PropertyResourceBundle) ResourceBundle.getBundle("i18n/roar_i18n");

    public static String getString(String propertyName) {
        try {
            return prb.getString(propertyName);
        } catch (Exception e) {
            Log.error(e);
            return propertyName;
        }
    }

}

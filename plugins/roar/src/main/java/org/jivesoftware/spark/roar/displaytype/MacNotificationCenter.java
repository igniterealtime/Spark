package org.jivesoftware.spark.roar.displaytype;

import com.sun.jna.Library;
import com.sun.jna.Native;
import org.jivesoftware.Spark;

import java.io.File;

/**
 * Provides Notification-Center integration for OSX 10.8+<br>
 * NSUserNotificationsBridge is based on https://github.com/petesh/OSxNotificationCenter
 *
 * @author Wolf Posdorfer
 */
public class MacNotificationCenter {

    public static void sendNotification(String title, String bodyText) {
        NSUserNotificationsBridge.instance.sendNotification(title, "", bodyText, 0, "Ping");
    }

    interface NSUserNotificationsBridge extends Library {
        File dylib = new File(Spark.getPluginDirectory().getAbsolutePath() + "/roar/native/NSUserNotificationsBridge.dylib");

        NSUserNotificationsBridge instance = Native.load(dylib.getAbsolutePath(), NSUserNotificationsBridge.class);

        int sendNotification(String title, String subtitle, String text, int timeoffset, String sound);
    }

}

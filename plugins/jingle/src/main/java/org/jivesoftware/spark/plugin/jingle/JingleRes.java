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

import org.jivesoftware.spark.util.log.Log;

import javax.swing.*;
import java.net.URL;
import java.text.MessageFormat;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/**
 * Resource paths for the Jingle phone plugin.
 *
 * @author Derek DeMoro
 */
public class JingleRes {
    private static final ClassLoader cl = JingleRes.class.getClassLoader();
    private static final PropertyResourceBundle prb = (PropertyResourceBundle) ResourceBundle.getBundle("i18n/jingle_i18n");

    static final URL RINGING = cl.getResource("sounds/ringing.wav");
    static final ImageIcon CHAT_ROOM_DIAL_BUTTON = new ImageIcon(cl.getResource("images/phone_call.png"));
    static final ImageIcon AT_SYMBOL_IMAGE = new ImageIcon(cl.getResource("images/at.gif"));
    static final ImageIcon CARD_IMAGE = new ImageIcon(cl.getResource("images/card.gif"));
    static final ImageIcon COMP_IMAGE = new ImageIcon(cl.getResource("images/comp.gif"));
    static final ImageIcon ERROR_IMAGE = new ImageIcon(cl.getResource("images/error.gif"));
    static final ImageIcon INFORM_IMAGE = new ImageIcon(cl.getResource("images/inform.gif"));
    static final ImageIcon LOGO_IMAGE = new ImageIcon(cl.getResource("images/logo.gif"));
    static final ImageIcon OFF_IMAGE = new ImageIcon(cl.getResource("images/off.gif"));
    static final ImageIcon ON_PHONE_IMAGE = new ImageIcon(cl.getResource("images/on-phone.png"));
    static final ImageIcon ON_IMAGE = new ImageIcon(cl.getResource("images/on.gif"));
    static final ImageIcon ANSWER_PHONE_IMAGE = new ImageIcon(cl.getResource("images/phone_pick_up.png"));
    static final ImageIcon HANG_UP_PHONE_IMAGE = new ImageIcon(cl.getResource("images/btn_phone-hangup_24x24.png"));
    static final ImageIcon HANG_UP_PHONE_77x24_IMAGE = new ImageIcon(cl.getResource("images/btn_phone-hangup.png"));
    static final ImageIcon HANG_UP_PHONE_16x16_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-hangup_16x16.png"));
    static final ImageIcon HANG_UP_PHONE_24x24_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-hangup_24x24.png"));
    static final ImageIcon CLEAR_IMAGE = new ImageIcon(cl.getResource("images/close_dark.png"));
    static final ImageIcon RECEIVER_IMAGE = new ImageIcon(cl.getResource("images/receiver.png"));
    static final ImageIcon HISTORY_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-history_16x16.png"));
    static final ImageIcon ON_HOLD_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-hold_16x16.png"));
    static final ImageIcon RECEIVER2_IMAGE = new ImageIcon(cl.getResource("images/receiver2.png"));
    static final ImageIcon MUTE_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-mute_16x16.png"));
    static final ImageIcon MICROPHONE_IMAGE = new ImageIcon(cl.getResource("images/microphone.png"));
    static final ImageIcon VOICEMAIL_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-voicemail_16x16.png"));
    static final ImageIcon VOLUME_IMAGE = new ImageIcon(cl.getResource("images/volume.png"));
    static final ImageIcon TRANSFER_IMAGE = new ImageIcon(cl.getResource("images/transfer.png"));
    static final ImageIcon CHAT_IMAGE = new ImageIcon(cl.getResource("images/message.png"));
    static final ImageIcon TELEPHONE_IMAGE = new ImageIcon(cl.getResource("images/telephone.png"));
    static final ImageIcon DIAL_PAD_16x16_IMAGE = new ImageIcon(cl.getResource("images/dialpad_16x16.png"));
    static final ImageIcon CONTACT_48x48_IMAGE = new ImageIcon(cl.getResource("images/contact_48x48.png"));
    static final ImageIcon CALL_OUT_32x32_IMAGE = new ImageIcon(cl.getResource("images/callOut_32x32.png"));
    static final ImageIcon HOLD_32x32_IMAGE = new ImageIcon(cl.getResource("images/hold_32x32.png"));
    static final ImageIcon MUTE_32x32_IMAGE = new ImageIcon(cl.getResource("images/mute_32x32.png"));
    static final ImageIcon NO_MUTE_32x32_IMAGE = new ImageIcon(cl.getResource("images/noMute_32x32.png"));
    static final ImageIcon RESUME_CALL_32x32_IMAGE = new ImageIcon(cl.getResource("images/resumeCall_32x32.png"));
    static final ImageIcon REJECT_32x32_IMAGE = new ImageIcon(cl.getResource("images/reject_32x32.png"));
    static final ImageIcon VOICEMAIL_16x16_IMAGE = new ImageIcon(cl.getResource("images/voicemail_16x16.png"));
    static final ImageIcon CALLLIST_16x16_IMAGE = new ImageIcon(cl.getResource("images/callList_16x16.png"));
    static final ImageIcon CALLIN_16x16_IMAGE = new ImageIcon(cl.getResource("images/callIn_16x16.png"));
    static final ImageIcon DIAL_24x24_IMAGE = new ImageIcon(cl.getResource("images/CallStart_24x24.png"));
    static final ImageIcon DIAL_16x16_IMAGE = new ImageIcon(cl.getResource("images/CallStart_16x16.png"));
    static final ImageIcon DELETE_32x32_IMAGE = new ImageIcon(cl.getResource("images/delete_32x32.png"));
    static final ImageIcon TITLE_PANE = new ImageIcon(cl.getResource("images/titlePane.png"));
    static final ImageIcon ICON_NUMBERPAD_IMAGE = new ImageIcon(cl.getResource("images/icon_numberpad_12x15.png"));
    static final ImageIcon DIAL_BUTTON_IMAGE = new ImageIcon(cl.getResource("images/btn_phone-dial_24x24.png"));
    static final ImageIcon DIAL_BUTTON_HOVER_IMAGE = new ImageIcon(cl.getResource("images/btn_phone-dial-hover_24x24.png"));
    static final ImageIcon DIAL_BUTTON_DOWN_IMAGE = new ImageIcon(cl.getResource("images/btn_phone-dial-down_24x24.png"));
    static final ImageIcon DIAL_BUTTON_DISABLED_IMAGE = new ImageIcon(cl.getResource("images/btn_phone-dial-disabled_24x24.png"));
    static final ImageIcon DIVIDER_IMAGE = new ImageIcon(cl.getResource("images/divider.png"));
    static final ImageIcon INCOMING_CALL_IMAGE = new ImageIcon(cl.getResource("images/icon_call-incoming_42x22.png"));
    static final ImageIcon TOASTER_ACCEPT_BUTTON = new ImageIcon(cl.getResource("images/toaster_btn-accept.png"));
    static final ImageIcon TOASTER_REJECT_BUTTON = new ImageIcon(cl.getResource("images/toaster_btn-reject.png"));
    static final ImageIcon CALL_PICKUP_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-pickup_24x24.png"));
    static final ImageIcon CALL_REJECT_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-reject_24x24.png"));
    static final ImageIcon SPEAKER_IMAGE = new ImageIcon(cl.getResource("images/icon_speaker_16x16.png"));
    static final ImageIcon PHONE_CALL_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-call_16x16.png"));
    static final ImageIcon PHONE_CALL_24x24_IMAGE = new ImageIcon(cl.getResource("images/phone_call.png"));
    static final ImageIcon DELETE_24x24_IMAGE = new ImageIcon(cl.getResource("images/delete_24x24.png"));
    static final ImageIcon MUTE_128x128_IMAGE = new ImageIcon(cl.getResource("images/mute_128x128.png"));
    static final ImageIcon ON_PHONE_128x128_IMAGE = new ImageIcon(cl.getResource("images/on_phone_128x128.png"));
    static final ImageIcon HOLD_128x128_IMAGE = new ImageIcon(cl.getResource("images/hold_128x128.png"));
    static final ImageIcon PHONE_HANG_UP_128x128_IMAGE = new ImageIcon(cl.getResource("images/phone_hang_up_128x128.png"));
    static final ImageIcon MICROPHONE_24x24_IMAGE = new ImageIcon(cl.getResource("images/icon_microphone_24x24.png"));
    static final ImageIcon ON_HOLD_24x24_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-hold_24x24.png"));
    static final ImageIcon MUTED_24x24_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-mute_24x24.png"));
    static final ImageIcon TRANSFER_24x24_IMAGE = new ImageIcon(cl.getResource("images/icon_phone-transfer_24x24.png"));
    static final ImageIcon BRIEFCASE_IMAGE = new ImageIcon(cl.getResource("images/briefcase.png"));
    static final ImageIcon CLOSE_BUTTON = new ImageIcon(cl.getResource("images/btn_phone-reg_close.png"));
    static final ImageIcon CLOSE_BUTTON_DOWN = new ImageIcon(cl.getResource("images/btn_phone-reg_close-down.png"));
    static final ImageIcon CLOSE_BUTTON_HOVER = new ImageIcon(cl.getResource("images/btn_phone-reg_close-hover.png"));
    static final ImageIcon NORMAL_PHONE_ICON = new ImageIcon(cl.getResource("images/icon_reciever_22x22.png"));
    static final ImageIcon RECTANGLE_BUTTON = new ImageIcon(cl.getResource("images/btn_phone-reg_retry.png"));
    static final ImageIcon RECTANGLE_BUTTON_DOWN = new ImageIcon(cl.getResource("images/btn_phone-reg_retry-down.png"));
    static final ImageIcon RECTANGLE_BUTTON_HOVER = new ImageIcon(cl.getResource("images/btn_phone-reg_retry-hover.png"));
    static final ImageIcon WORK_IMAGE = new ImageIcon(cl.getResource("images/icon_work_16x16.png"));
    static final ImageIcon MOBILE_IMAGE = new ImageIcon(cl.getResource("images/icon_mobile_16x16.png"));
    static final ImageIcon HOME_IMAGE = new ImageIcon(cl.getResource("images/home.png"));
    static final ImageIcon HANGUP_BIG_BUTTON = new ImageIcon(cl.getResource("images/btn_phone-hangup-big.png"));
    static final ImageIcon HANGUP_BIG_BUTTON_DOWN = new ImageIcon(cl.getResource("images/btn_phone-hangup-big-down.png"));
    static final ImageIcon HANGUP_BIG_BUTTON_HOVER = new ImageIcon(cl.getResource("images/btn_phone-hangup-big-hover.png"));
    static final ImageIcon CALLPANEL_BIG_BUTTON = new ImageIcon(cl.getResource("images/btn_phone-big.png"));
    static final ImageIcon CALLPANEL_BIG_BUTTON_HOVER = new ImageIcon(cl.getResource("images/btn_phone-big-hover.png"));
    static final ImageIcon CALLPANEL_BIG_BUTTON_DOWN = new ImageIcon(cl.getResource("images/btn_phone-big-down.png"));
    static final ImageIcon ROSTERPANEL_BUTTON = new ImageIcon(cl.getResource("images/btn_phone-sm.png"));
    static final ImageIcon ROSTERPANEL_BUTTON_DOWN = new ImageIcon(cl.getResource("images/btn_phone-sm-down.png"));
    static final ImageIcon ROSTERPANEL_BUTTON_HOVER = new ImageIcon(cl.getResource("images/btn_phone-sm-hover.png"));
    static final ImageIcon LARGE_PHONE_ICON = new ImageIcon(cl.getResource("images/receiver2_48x48.png"));
    static final ImageIcon DIALPAD_BUTTON = new ImageIcon(cl.getResource("images/btn_dialpad.png"));
    static final ImageIcon DIALPAD_BUTTON_DOWN = new ImageIcon(cl.getResource("images/btn_dialpad-down.png"));
    static final ImageIcon DIALPAD_BUTTON_HOVER = new ImageIcon(cl.getResource("images/btn_dialpad-hover.png"));
    static final ImageIcon REDIAL_BUTTON = new ImageIcon(cl.getResource("images/btn_phone-redial-big.png"));
    static final ImageIcon REDIAL_BUTTON_DOWN = new ImageIcon(cl.getResource("images/btn_phone-redial-big-down.png"));
    static final ImageIcon REDIAL_BUTTON_HOVER = new ImageIcon(cl.getResource("images/btn_phone-redial-big-hover.png"));
    static final ImageIcon REDIAL_IMAGE = new ImageIcon(cl.getResource("images/phone_recall.png"));

    public static String getString(String propertyName) {
        try {
            return prb.getString(propertyName);
        } catch (Exception e) {
            Log.error(e);
            return propertyName;
        }
    }

    public static String getString(String propertyName, Object... obj) {
        String str = prb.getString(propertyName);
        return MessageFormat.format(str, obj);
    }
}

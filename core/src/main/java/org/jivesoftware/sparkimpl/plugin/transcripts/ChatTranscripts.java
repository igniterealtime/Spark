/**
 * Copyright (C) 2004-2011 Jive Software, 2026 Ignite Realtime Foundation. All rights reserved.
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
package org.jivesoftware.sparkimpl.plugin.transcripts;

import org.jivesoftware.resource.Default;
import org.jivesoftware.smack.xml.SmackXmlParser;
import org.jivesoftware.smack.xml.XmlPullParser;
import org.jivesoftware.spark.util.StringUtils;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.plugin.manager.Enterprise;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;
import org.jxmpp.jid.EntityJid;
import org.jxmpp.jid.Jid;
import org.jxmpp.jid.impl.JidCreate;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;

import static org.jivesoftware.spark.util.JidUtils.jidAsFileName;

/**
 * A Utility class that manages the Chat Transcripts within Spark.
 *
 * @author Derek DeMoro
 */
public final class ChatTranscripts {
    private static final DateFormat FORMATTER = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.S z");

    private ChatTranscripts() {
    }

    /**
     * Appends the given ChatTranscript to the transcript file associated with a JID.
     */
    public static void appendToTranscript(EntityJid jid, ChatTranscript transcript) {
    	final File transcriptFile = getTranscriptFile(jid);
        if (Default.getBoolean(Default.HISTORY_DISABLED) || !Enterprise.containsFeature(Enterprise.HISTORY_TRANSCRIPTS_FEATURE)) {
            return;
        }
    		// Write Full Transcript, appending the messages.
    		writeToFile(transcriptFile, transcript.getMessages(), true);
    		// Write to current history File
    		final File currentHistoryFile = getCurrentHistoryFile(jid);
    		ChatTranscript tempTranscript = getCurrentChatTranscript(jid);
    		for (HistoryMessage message : transcript.getMessages()) {
    			tempTranscript.addHistoryMessage(message);
    		}
            int max = SettingsManager.getLocalPreferences().getMaxCurrentHistorySize();
            writeToFile(currentHistoryFile, tempTranscript.getNumberOfEntries(max), false);
    }

    /**
     * Writes messages to a history file: appended to it, or as its whole content when {@code append} is false or the
     * file cannot be appended to.
     */
    static void writeToFile(File transcriptFile, Collection<HistoryMessage> messages, boolean append) {
        final StringBuilder builder = new StringBuilder();

        final String one = " ";
        final String two = "  ";
        final String three = "   ";
        final String endTag = " </messages>\n</transcript>";
        // A file too short to end with the end tag, such as an empty one left by a failed write, is written anew.
        final boolean newFile = !append || !transcriptFile.exists() || transcriptFile.length() < endTag.length();
        if (append && transcriptFile.exists() && newFile) {
            Log.debug("Writing history file " + transcriptFile.getName() + " anew, as it is too short to append to.");
        }

        // Handle new transcript file.
        if (newFile) {
            builder.append("<transcript>\n");
            builder.append(one+"<messages>\n");
        }

        for (HistoryMessage m : messages) {
            builder.append(two+"<message>\n");
            builder.append(three+"<to>").append(m.getTo()).append("</to>\n");
            builder.append(three+"<from>").append(m.getFrom()).append("</from>\n");
            builder.append(three+"<body>").append(StringUtils.escapeForXML(m.getBody())).append("</body>\n");

            String dateString = FORMATTER.format(m.getDate());
            builder.append(three+"<date>").append(dateString).append("</date>\n");
            builder.append(two+"</message>\n");
        }

        if (newFile) {
            builder.append(one+"</messages>\n");
            builder.append("</transcript>");
        }

        if (newFile) {
            // Write out new File
            try {
                //noinspection ResultOfMethodCallIgnored
                transcriptFile.getParentFile().mkdirs();
                Files.write(transcriptFile.toPath(), builder.toString().getBytes(StandardCharsets.UTF_8));
            }
            catch (IOException e) {
                Log.error(e);
            }
            return;
        }
        // Append to File
        try {
            final RandomAccessFile raf = new RandomAccessFile(transcriptFile, "rw");
            // We want to append near the end of the document as the last
            // child in the transcript.

          String line =  raf.readLine();
          if(line.contains("</messages></transcript>"))
          {
              // replace the old one with the new one
              line = line.replace("</messages></transcript>",endTag);
              raf.write(line.getBytes(StandardCharsets.UTF_8));
          }

            builder.append(endTag);
            raf.seek(transcriptFile.length() - endTag.length());
            // Append to the end
            raf.write(builder.toString().getBytes(StandardCharsets.UTF_8));
            raf.close();
        }
        catch (IOException e) {
            Log.error(e);
        }
    }

    /**
     * Retrieve the current chat history (default = last 20 messages max).
     */
    public static ChatTranscript getCurrentChatTranscript(EntityJid jid) {
        return getTranscript(getCurrentHistoryFile(jid));
    }

    /**
     * Retrieve the full chat history.
     */
    public static ChatTranscript getChatTranscript(EntityJid jid) {
        return getTranscript(getTranscriptFile(jid));
    }

    /**
     * Reads in the transcript file using the Xml Pull Parser.
     */
    public static ChatTranscript getTranscript(File transcriptFile) {
        final ChatTranscript transcript = new ChatTranscript();
        if (!transcriptFile.exists()) {
            return transcript;
        }

        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(transcriptFile), StandardCharsets.UTF_8));
            final XmlPullParser parser = SmackXmlParser.newXmlParser(in);
            boolean done = false;
            while (!done) {
                XmlPullParser.Event eventType = parser.next();
                if (eventType == XmlPullParser.Event.START_ELEMENT && "message".equals(parser.getName())) {
                    transcript.addHistoryMessage(getHistoryMessage(parser));
                }
                else if (eventType == XmlPullParser.Event.END_ELEMENT && "transcript".equals(parser.getName())) {
                    done = true;
                }
            }
            in.close();
        }
        catch (Exception e) {
            Log.error("Unable to parse the transcript file", e);
        }
        return transcript;
    }

    /**
     * Returns the settings file.
     *
     * @param jid the
     * @return the settings file.
     */
    public static File getTranscriptFile(EntityJid jid) {
        return jidAsFileName(jid, ".xml");
    }

    /**
     * Returns the current transcript (default = 20 messages) for a particular jid.
     *
     * @param jid the jid of the user.
     * @return the current transcript file.
     */
    public static File getCurrentHistoryFile(EntityJid jid) {
        return jidAsFileName(jid, "_current.xml");
    }

    private static HistoryMessage getHistoryMessage(XmlPullParser parser) throws Exception {
        HistoryMessage message = new HistoryMessage();
        // Check for nickname
        boolean done = false;
        while (!done) {
            XmlPullParser.Event eventType = parser.next();
            if (eventType == XmlPullParser.Event.START_ELEMENT && "to".equals(parser.getName())) {
                String jidString = parser.nextText();
                Jid jid = JidCreate.fromOrNull(jidString);
                message.setTo(jid);
            }
            else if (eventType == XmlPullParser.Event.START_ELEMENT && "from".equals(parser.getName())) {
                String jidString = parser.nextText();
                Jid jid = JidCreate.fromOrNull(jidString);
                message.setFrom(jid);
            }
            else if (eventType == XmlPullParser.Event.START_ELEMENT && "body".equals(parser.getName())) {
                message.setBody(StringUtils.unescapeFromXML(parser.nextText()));
            }
            else if (eventType == XmlPullParser.Event.START_ELEMENT && "date".equals(parser.getName())) {
                Date d;
                try {
                    d = FORMATTER.parse(parser.nextText());
                }
                catch (ParseException e) {
                    d = new Date();
                }
                message.setDate(d);
            }
            else if (eventType == XmlPullParser.Event.END_ELEMENT && "message".equals(parser.getName())) {
                done = true;
            }
        }
        return message;
    }
}

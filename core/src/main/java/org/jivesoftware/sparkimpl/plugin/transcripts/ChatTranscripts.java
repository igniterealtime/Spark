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
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.util.StringUtils;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.plugin.manager.Enterprise;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;
import org.jxmpp.jid.EntityJid;
import org.jxmpp.jid.Jid;
import org.jxmpp.jid.impl.JidCreate;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static org.jivesoftware.spark.util.JidUtils.jidAsFileName;

/**
 * A Utility class that manages the Chat Transcripts within Spark.
 *
 * @author Derek DeMoro
 */
public final class ChatTranscripts {
    /**
     * The format of dates in history files, one per thread, as a date format is not safe to share between threads.
     */
    private static final ThreadLocal<DateFormat> FORMATTER = ThreadLocal.withInitial(() -> new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.S z"));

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
    		// Only the file under the current name: the recent history under the 3.0.2 name stays where it is.
    		ChatTranscript tempTranscript = getTranscript(currentHistoryFile);
    		for (HistoryMessage message : transcript.getMessages()) {
    			tempTranscript.addHistoryMessage(message);
    		}
            int max = SettingsManager.getLocalPreferences().getMaxCurrentHistorySize();
            writeToFile(currentHistoryFile, tempTranscript.getNumberOfEntries(max), false);
    }

    /**
     * Appends messages to a builder, as the message elements of a history file.
     */
    private static void appendMessages(StringBuilder builder, Collection<HistoryMessage> messages) {
        final String two = "  ";
        final String three = "   ";
        for (HistoryMessage m : messages) {
            builder.append(two+"<message>\n");
            builder.append(three+"<to>").append(m.getTo()).append("</to>\n");
            builder.append(three+"<from>").append(m.getFrom()).append("</from>\n");
            builder.append(three+"<body>").append(StringUtils.escapeForXML(m.getBody())).append("</body>\n");

            // A message read from a file may have no date.
            if (m.getDate() != null) {
                builder.append(three+"<date>").append(FORMATTER.get().format(m.getDate())).append("</date>\n");
            }
            builder.append(two+"</message>\n");
        }
    }

    /**
     * Get the full chat history of an address, as {@link #getChatTranscript(EntityJid)} gives it, in the format of a
     * history file, for views that read that format.
     */
    public static InputStream openChatTranscript(EntityJid jid) {
        // A damaged or hand-edited history file may hold a message without these, which cannot be shown.
        List<HistoryMessage> messages = new ArrayList<>();
        for (HistoryMessage message : getChatTranscript(jid).getMessages()) {
            if (message.getDate() != null && message.getFrom() != null) {
                messages.add(message);
            }
        }
        StringBuilder builder = new StringBuilder("<transcript>\n <messages>\n");
        appendMessages(builder, messages);
        builder.append(" </messages>\n</transcript>");
        return new ByteArrayInputStream(builder.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Deletes the chat history of an address: its full and its recent history, under the current file names and under
     * those of Spark 3.0.2; see {@link #getLegacyFile(EntityJid, String)}.
     */
    public static void deleteChatTranscript(EntityJid jid) {
        File[] files = {getTranscriptFile(jid), getCurrentHistoryFile(jid), getLegacyFile(jid, ".xml"), getLegacyFile(jid, "_current.xml")};
        int deleted = 0;
        int failed = 0;
        for (File file : files) {
            if (file.delete()) {
                deleted++;
            } else if (file.exists()) {
                failed++;
            }
        }
        Log.debug("Deleted the chat history of " + jid + ": " + deleted + " file(s); " + failed + " could not be deleted.");
    }

    /**
     * Writes messages to a history file: appended to it, or as its whole content when {@code append} is false or the
     * file cannot be appended to.
     */
    static void writeToFile(File transcriptFile, Collection<HistoryMessage> messages, boolean append) {
        final StringBuilder builder = new StringBuilder();

        final String one = " ";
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

        appendMessages(builder, messages);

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
        try (final RandomAccessFile raf = new RandomAccessFile(transcriptFile, "rw")) {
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
        }
        catch (IOException e) {
            Log.error(e);
        }
    }

    /**
     * Retrieve the current chat history (default = last 20 messages max), including that in the file under its
     * 3.0.2 name; see {@link #getLegacyFile(EntityJid, String)}.
     */
    public static ChatTranscript getCurrentChatTranscript(EntityJid jid) {
        File legacy = findRecentLegacyFile(SparkManager.getTranscriptDir(), jid);
        ChatTranscript transcript = merge(getCurrentHistoryFile(jid), legacy != null ? legacy : getCurrentHistoryFile(jid));
        int max = SettingsManager.getLocalPreferences().getMaxCurrentHistorySize();
        if (transcript.getMessages().size() <= max) {
            return transcript;
        }
        ChatTranscript recent = new ChatTranscript();
        for (HistoryMessage message : transcript.getNumberOfEntries(max)) {
            recent.addHistoryMessage(message);
        }
        return recent;
    }

    /**
     * Retrieve the full chat history, including that in the file under its 3.0.2 name; see
     * {@link #getLegacyFile(EntityJid, String)}.
     */
    public static ChatTranscript getChatTranscript(EntityJid jid) {
        return merge(getTranscriptFile(jid), getLegacyFile(jid, ".xml"));
    }

    /**
     * Checks if there is any chat history for an address, under its current file name or its 3.0.2 one.
     */
    public static boolean hasChatTranscript(EntityJid jid) {
        return getTranscriptFile(jid).exists() || getLegacyFile(jid, ".xml").exists();
    }

    /**
     * Get the history file of an address as Spark 3.0.2 and earlier named it. Since then, characters such as accented
     * letters, '+' and the '/' before a resource are encoded in the name, so for such addresses the history that those
     * versions saved is in a file with another name, which is read too. For other addresses it is the same file.
     */
    /**
     * Get the file in a directory that holds the recent history of an address as Spark 3.0.2 saved it, or null if there
     * is none that can be used. For a private chat in a group chat room, that is its full history, as its recent
     * history name could be the full history of another participant; see
     * {@link #findLegacyFile(File, EntityJid, String)}. The recent history is trimmed when it is read.
     */
    static File findRecentLegacyFile(File directory, EntityJid jid) {
        return findLegacyFile(directory, jid, jid.hasNoResource() ? "_current.xml" : ".xml");
    }

    static File getLegacyFile(EntityJid jid, String suffix) {
        File legacyFile = findLegacyFile(SparkManager.getTranscriptDir(), jid, suffix);
        return legacyFile != null ? legacyFile : getFile(jid, suffix);
    }

    /**
     * Get the file under the current name for a suffix of a history file name.
     */
    private static File getFile(EntityJid jid, String suffix) {
        return "_current.xml".equals(suffix) ? getCurrentHistoryFile(jid) : getTranscriptFile(jid);
    }

    /**
     * Get the history file of an address in a directory as Spark 3.0.2 named it, or null if that name points elsewhere
     * than to the file's own folder: the directory itself for a bare address, and a folder per group chat room in it for
     * a private chat in that room. An address may contain '/' and "..", such as in a nickname in a group chat room, and
     * Spark 3.0.2 did not encode those, so such a name could point to the history of someone else, or outside the
     * directory.
     */
    static File findLegacyFile(File directory, EntityJid jid, String suffix) {
        String name = jid.asUnescapedString();
        String own = jid.hasNoResource() ? name : jid.getResourceOrThrow().toString();
        // A nickname with a path separator could point to the file of another participant in the same room. A full
        // history name ending as a recent history name could be the recent history of another chat, and the recent
        // history name of a private chat could be the full history of another participant ("Bob" and "Bob_current"),
        // also when the case differs, which names the same file where case is ignored.
        // A '%' could make the name equal, but for case, the current name of another contact, which is the same file
        // where case is ignored, as on Windows.
        if (!jid.hasNoResource() && (own.contains("/") || own.contains("\\") || suffix.equals("_current.xml"))
            || suffix.equals(".xml") && name.toLowerCase(Locale.ROOT).endsWith("_current")
            || name.contains("%")) {
            Log.debug("Not using the 3.0.2 history file name of " + jid + ", as it could name the history of another chat.");
            return null;
        }
        File legacyFile = new File(directory, name + suffix);
        File folder = jid.hasNoResource() ? directory : new File(directory, jid.asBareJid().asUnescapedString());
        try {
            File canonicalDirectory = directory.getCanonicalFile();
            File canonicalFolder = folder.getCanonicalFile();
            boolean folderInDirectory = canonicalFolder.equals(canonicalDirectory) || canonicalDirectory.equals(canonicalFolder.getParentFile());
            if (folderInDirectory && canonicalFolder.equals(legacyFile.getCanonicalFile().getParentFile())) {
                return legacyFile;
            }
        } catch (IOException e) {
            Log.debug("Unable to resolve the 3.0.2 history file name of " + jid + ": " + e);
            return null;
        }
        Log.debug("Not using the 3.0.2 history file name of " + jid + ", as it points elsewhere than to its own folder.");
        return null;
    }

    /**
     * Reads a history file and, when it is another file that exists, the file under the 3.0.2 name, and merges their
     * messages by date. Neither file is changed.
     */
    static ChatTranscript merge(File file, File legacyFile) {
        ChatTranscript transcript = getTranscript(file);
        if (legacyFile.equals(file) || !legacyFile.exists()) {
            return transcript;
        }
        List<HistoryMessage> messages = new ArrayList<>(getTranscript(legacyFile).getMessages());
        Log.debug("Also reading the history in " + legacyFile.getName() + ", as Spark 3.0.2 named " + file.getName() + ": " + messages.size() + " message(s).");
        messages.addAll(transcript.getMessages());
        messages.sort(Comparator.comparing(HistoryMessage::getDate, Comparator.nullsFirst(Comparator.naturalOrder())));
        ChatTranscript merged = new ChatTranscript();
        for (HistoryMessage message : messages) {
            merged.addHistoryMessage(message);
        }
        return merged;
    }

    /**
     * Reads in the transcript file using the Xml Pull Parser.
     */
    public static ChatTranscript getTranscript(File transcriptFile) {
        final ChatTranscript transcript = new ChatTranscript();
        if (!transcriptFile.exists()) {
            return transcript;
        }

        // Closed also when the file cannot be parsed, so that it can still be deleted where open files cannot be.
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(transcriptFile), StandardCharsets.UTF_8))) {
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
                // The parser decodes the text that the writer escaped; decoding it again would turn text such as
                // "&lt;b&gt;" into markup. Only "]]>", which the writer escapes once more, is restored.
                message.setBody(parser.nextText().replace("]]&gt;", "]]>"));
            }
            else if (eventType == XmlPullParser.Event.START_ELEMENT && "date".equals(parser.getName())) {
                Date d;
                try {
                    d = FORMATTER.get().parse(parser.nextText());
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

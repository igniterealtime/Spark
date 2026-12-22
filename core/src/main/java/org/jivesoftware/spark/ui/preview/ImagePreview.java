package org.jivesoftware.spark.ui.preview;

import org.jivesoftware.spark.filetransfer.HttpDownloader;
import org.jivesoftware.spark.ui.ChatArea;
import org.jivesoftware.spark.util.log.Log;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.text.BadLocationException;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.net.URLConnection;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.jivesoftware.spark.ui.preview.LinkPreview.addLink;

public class ImagePreview {

    /**
     * The most bytes of downloaded pictures to keep, and the largest picture that is kept.
     */
    private static final long MAX_CACHED_BYTES = 32L * 1024 * 1024;
    private static final long MAX_CACHED_PICTURE_BYTES = MAX_CACHED_BYTES / 4;

    /**
     * The most downloads to remember, and also the most failed downloads.
     */
    private static final int MAX_CACHED_ENTRIES = 256;

    /**
     * How long a failed download is not tried again. Failures are often temporary, such as a lost network connection.
     */
    private static final Duration FAILURE_RETRY = Duration.ofMinutes(5);

    /**
     * Downloaded pictures by address, least recently used first. A transcript can be laid out anew (when messages
     * arrive out of order, or when the user changes the layout), which happens on the event dispatch thread. Keeping
     * downloads avoids repeating slow requests then. Guarded by the class.
     */
    private static final LinkedHashMap<URI, byte[]> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static long cachedBytes;

    /**
     * When downloads failed, by address, oldest first. Guarded by the class.
     */
    private static final LinkedHashMap<URI, Instant> FAILURES = new LinkedHashMap<>();

    /**
     * Inserts a picture into the current document.
     *
     * @param url - the link to the content to insert e.g., https://example.org/hello.gif
     * @throws BadLocationException if the location is not available for insertion.
     */
    public static boolean insertPicture(ChatArea chatArea, String url, MutableAttributeSet messageStyle) {
        // TODO: instead of operating on message text content, operate on message stanza metadata.
        // TODO: make resized image clickable (open in unresized size).
        if (url.startsWith("https://") || url.startsWith("http://")) {
            // url with #anchor is definitely not an image
            if (url.contains("#")) {
                return false;
            }
            URI uri;
            try {
                uri = URI.create(url);
            } catch (IllegalArgumentException ignored) {
                Log.debug("Bad url " + url);
                return false;
            }
            // check if this is a file
            String path = uri.getPath();
            if (path == null || path.isEmpty()) {
                return false;
            }
            // Check if the file extension is a known image type
            String mimeType = URLConnection.getFileNameMap().getContentTypeFor(path);
            if (mimeType == null || !mimeType.startsWith("image/")) {
                return false;
            }

            byte[] content = download(uri);
            if (content == null) {
                return false;
            }
            BufferedImage img;
            try {
                img = ImageIO.read(new java.io.ByteArrayInputStream(content));
            } catch (Exception e) {
                Log.warning("Unable to load picture from " + url, e);
                return false;
            }
            try {
                if (img != null) {
                    SimpleAttributeSet center = new SimpleAttributeSet();
                    StyleConstants.setAlignment(center, StyleConstants.ALIGN_CENTER);
                    SimpleAttributeSet left = new SimpleAttributeSet();
                    StyleConstants.setAlignment(left, StyleConstants.ALIGN_LEFT);

                    final StyledDocument doc = (StyledDocument) chatArea.getDocument();

                    doc.insertString(doc.getLength(), "\n", messageStyle);

                    final int width = Math.max(60, Math.round(chatArea.getParent().getWidth() * 0.70f));
                    final int height = Math.max(60, Math.round(chatArea.getParent().getHeight() * 0.40f));
                    ImageIcon image = scaleImage(new ImageIcon(img), width, height);

                    int start = doc.getLength();

                    MutableAttributeSet inputAttributes = chatArea.getInputAttributes();
                    inputAttributes.removeAttributes(inputAttributes);
                    StyleConstants.setIcon(inputAttributes, image);
                    chatArea.getDocument().insertString(doc.getLength(), " ", chatArea.getInputAttributes());
                    inputAttributes.removeAttributes(inputAttributes);
                    doc.insertString(doc.getLength(), "\n", messageStyle);

                    final MutableAttributeSet linkStyle = new SimpleAttributeSet(messageStyle.copyAttributes());
                    addLink(doc, url, linkStyle);
                    int end = doc.getLength();
                    final int length = end - start + 1;
                    doc.setParagraphAttributes(start, length, center, false);

                    // No longer center.
                    //System.out.println("text: " + doc.getText(start, length));
                    doc.setParagraphAttributes(doc.getLength() + 2, 0, left, false);
                    return true;
                }
            } catch (Throwable e) {
                Log.warning("Unable to download content from " + url, e);
                return false;
            }
        }

        return false;
    }

    /**
     * Downloads the content at the address, or returns what an earlier download returned. A download that failed is
     * not tried again for a few minutes.
     *
     * @return the content, or null if the download failed.
     */
    private static byte[] download(URI uri) {
        synchronized (ImagePreview.class) {
            byte[] cached = CACHE.get(uri);
            if (cached != null) {
                return cached;
            }
            Instant failedAt = FAILURES.get(uri);
            if (failedAt != null && Instant.now().isBefore(failedAt.plus(FAILURE_RETRY))) {
                return null;
            }
        }
        byte[] content = HttpDownloader.downloadContent(uri);
        if (content == null) {
            recordFailure(uri);
        } else {
            cache(uri, content);
        }
        return content;
    }

    /**
     * Remembers that a download failed, so that it is not tried again for a while, forgetting the oldest failures when
     * there are too many.
     */
    private static synchronized void recordFailure(URI uri) {
        FAILURES.remove(uri);
        FAILURES.put(uri, Instant.now());
        Iterator<URI> iterator = FAILURES.keySet().iterator();
        while (FAILURES.size() > MAX_CACHED_ENTRIES && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    /**
     * Keeps the result of a download, removing the least recently used ones when the cache grows too large. Pictures
     * that are too large to keep are not kept.
     */
    private static synchronized void cache(URI uri, byte[] content) {
        FAILURES.remove(uri);
        if (content.length > MAX_CACHED_PICTURE_BYTES) {
            Log.debug("Not caching the picture at " + uri + ", as its " + content.length + " bytes exceed the limit of " + MAX_CACHED_PICTURE_BYTES + ".");
            return;
        }
        byte[] previous = CACHE.put(uri, content);
        cachedBytes += content.length - (previous == null ? 0 : previous.length);
        Iterator<Map.Entry<URI, byte[]>> iterator = CACHE.entrySet().iterator();
        while ((cachedBytes > MAX_CACHED_BYTES || CACHE.size() > MAX_CACHED_ENTRIES) && iterator.hasNext()) {
            cachedBytes -= iterator.next().getValue().length;
            iterator.remove();
        }
    }

    public static ImageIcon scaleImage(ImageIcon icon, int w, int h) {
        try {
            int nw = icon.getIconWidth();
            int nh = icon.getIconHeight();
            if (icon.getIconWidth() > w) {
                nw = w;
                nh = (nw * icon.getIconHeight()) / icon.getIconWidth();
            }
            if (nh > h) {
                nh = h;
                nw = (icon.getIconWidth() * nh) / icon.getIconHeight();
            }
            return new ImageIcon(icon.getImage().getScaledInstance(nw, nh, Image.SCALE_DEFAULT));
        } catch (Exception e) {
            Log.warning("Unable to scale an image", e);
            return null;
        }
    }

}

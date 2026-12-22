/**
 * Copyright (C) 2026 Ignite Realtime Foundation. All rights reserved.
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
package org.jivesoftware.sparkimpl.profile;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests which announced avatar hashes Spark uses, as such a hash names an image file.
 */
public class VCardManagerTest {

    /**
     * A hex SHA-1 digest, in either case, names an avatar.
     */
    @Test
    public void digestIsAvatarHash() {
        // Setup test fixture.
        String lower = "da39a3ee5e6b4b0d3255bfef95601890afd80709";
        String upper = "DA39A3EE5E6B4B0D3255BFEF95601890AFD80709";

        // Execute system under test.
        boolean lowerAccepted = VCardManager.isAvatarHash(lower);
        boolean upperAccepted = VCardManager.isAvatarHash(upper);

        // Verify result.
        assertTrue("A lower case hex SHA-1 digest should be accepted as an avatar hash.", lowerAccepted);
        assertTrue("An upper case hex SHA-1 digest should be accepted as an avatar hash.", upperAccepted);
    }

    /**
     * An empty hash, which announces no avatar, is accepted.
     */
    @Test
    public void emptyIsAvatarHash() {
        // Setup test fixture.
        String empty = "";

        // Execute system under test.
        boolean accepted = VCardManager.isAvatarHash(empty);

        // Verify result.
        assertTrue("An empty hash should be accepted, as it announces no avatar.", accepted);
    }

    /**
     * A hash that could name another file, or that is no digest, is not used.
     */
    @Test
    public void otherTextIsNoAvatarHash() {
        // Setup test fixture.
        String[] others = {null, "null", "../../secret", "../da39a3ee5e6b4b0d3255bfef95601890afd807", "da39a3ee5e6b4b0d3255bfef95601890afd8070", "da39a3ee5e6b4b0d3255bfef95601890afd807090", "ga39a3ee5e6b4b0d3255bfef95601890afd80709"};

        for (String other : others) {
            // Execute system under test.
            boolean accepted = VCardManager.isAvatarHash(other);

            // Verify result.
            assertFalse("'" + other + "' should not be accepted as an avatar hash.", accepted);
        }
    }
}

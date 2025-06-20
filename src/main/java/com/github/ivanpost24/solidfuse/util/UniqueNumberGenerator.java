/*
 * UniqueNumberGenerator
 *
 * Modified from an implementation of the CRC-64 algorithm.
 *
 * Original author: Lasse Collin <lasse.collin@tukaani.org>
 *
 * This file has been put into the public domain.
 * You can do whatever you want with this file.
 */

package com.github.ivanpost24.solidfuse.util;

/**
 * <p>A {@code UniqueRandomGenerator} generates {@code long}` values for strings of any length which are unique to a
 * very high probability.</p>
 *
 * <p>The underlying algorithm used is the CRC-64 checksum algorithm.</p>
 *
 * <p>This is a singleton class and cannot be constructed directly; instead, use the
 * {@link UniqueNumberGenerator#getInstance()} static method.</p>
 */
public final class UniqueNumberGenerator {

    private static final long polynomial = 0xC96C5795D7870F42L;
    private final long[] table = new long[256];

    private static final UniqueNumberGenerator instance = new UniqueNumberGenerator();

    /**
     * Gets the only instance of a {@link UniqueNumberGenerator}.
     *
     * @return singleton instance of {@link UniqueNumberGenerator}
     */
    public static UniqueNumberGenerator getInstance() {
        return instance;
    }

    /**
     * Gets an almost-certainly unique {@code long} value for the provided {@link String}.
     *
     * @param value a string
     * @return almost-certainly unique {@code long} value
     */
    public long getUniqueLong(String value) {
        long state = -1;
        for (byte b : value.getBytes()) {
            state = table[(b ^ (int) state) & 0xFF] ^ (state >>> 8);
        }
        return ~state;
    }

    private UniqueNumberGenerator() {
        for (int i = 0; i < table.length; i++) {
            long remaining = i;
            for (int j = 0; j < 8; j++) {
                if ((remaining & 1) == 1) {
                    remaining = (remaining >>> 1) ^ polynomial;
                } else {
                    remaining >>>= 1;
                }
            }
            table[i] = remaining;
        }
    }

}

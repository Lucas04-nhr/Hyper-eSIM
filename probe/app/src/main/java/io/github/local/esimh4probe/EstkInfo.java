// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import java.nio.charset.StandardCharsets;

/**
 * Product details that eSTK.me cards (2025 and later) report through an applet of their own. No
 * Android imports, so the JVM unit tests cover it.
 *
 * <p>The applet and its read commands are known from OpenEUICC (Vendors.kt) and NekokoLPA2
 * (estk_plugin.dart). Only these read commands may be sent to it.
 */
final class EstkInfo {
    /** The product applet, "eSTKme...mgt"; not an ISD-R. */
    static final String AID = "A06573746B6D65FFFFFFFFFFFF6D6774";

    private static final int SERIAL = 0;
    private static final int BOOTLOADER = 1;
    private static final int FIRMWARE = 2;
    private static final int SKU = 3;
    private static final int LANGUAGE = 4;

    /** Null when the card does not report the value. */
    String serial;
    String bootloader;
    String firmware;
    String sku;
    /** The text, or hex when the card answers with a code. */
    String language;

    /** Reads everything over an open channel to {@link #AID}; null when the card reports nothing. */
    static EstkInfo read(Apdu.Transceiver tx) {
        EstkInfo info = new EstkInfo();
        info.sku = value(tx, SKU);
        info.serial = value(tx, SERIAL);
        info.bootloader = value(tx, BOOTLOADER);
        info.firmware = value(tx, FIRMWARE);
        info.language = value(tx, LANGUAGE);
        return info.isEmpty() ? null : info;
    }

    boolean isEmpty() {
        return sku == null && serial == null && bootloader == null && firmware == null && language == null;
    }

    private static String value(Apdu.Transceiver tx, int item) {
        try {
            return decode(Apdu.transceive(tx, new byte[]{0x00, 0x00, (byte) item, 0x00, 0x00}));
        } catch (Exception e) {
            // Each value is optional: older cards do not have all of them.
            return null;
        }
    }

    /** The text of a successful answer without its NUL padding, as hex when it is not plain ASCII. */
    private static String decode(byte[] response) {
        int length = response.length - 2;
        if ((response[length] & 0xFF) != 0x90 || response[length + 1] != 0) return null;
        while (length > 0 && response[length - 1] == 0) length--;
        if (length == 0) return null;
        for (int i = 0; i < length; i++) {
            if (response[i] < 0x20 || response[i] > 0x7E) return Apdu.toHexUpper(response, 0, length);
        }
        String text = new String(response, 0, length, StandardCharsets.US_ASCII).trim();
        return text.isEmpty() ? null : text;
    }
}

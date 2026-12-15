// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only details of the eUICC: EUICCInfo2 (BF22), the configured addresses (BF3C) and the list
 * of pending notifications (BF28) of SGP.22. No Android imports, so the JVM unit tests cover it.
 *
 * <p>It never holds an ICCID: those of the notifications are not read out of the response. The EIDs
 * are only for the card details page; never log or store them.
 */
final class EuiccInfo {
    private static final byte[] GET_INFO2 = Apdu.fromHex("80E2910003BF220000");
    private static final byte[] GET_CONFIGURED_DATA = Apdu.fromHex("80E2910003BF3C0000");
    private static final byte[] LIST_NOTIFICATIONS = Apdu.fromHex("80E2910003BF280000");
    /** ES10c GetProfilesInfo whose tag list asks for the profile state only, not for the ICCID. */
    private static final byte[] GET_PROFILE_STATES = Apdu.fromHex("80E2910007BF2D045C029F7000");

    // NotificationEvent, the first bits of a BIT STRING
    static final int EVENT_INSTALL = 0x80;
    static final int EVENT_ENABLE = 0x40;
    static final int EVENT_DISABLE = 0x20;
    static final int EVENT_DELETE = 0x10;

    static final class Notification {
        final int event;
        final String address;

        Notification(int event, String address) {
            this.event = event;
            this.address = address;
        }
    }

    /** One of the two SEs of an eSTK.me card. */
    static final class Se {
        final String eid;
        /** -1 when the SE does not report the value. */
        final long freeNonVolatile;
        final long freeVolatile;

        Se(String eid, long freeNonVolatile, long freeVolatile) {
            this.eid = eid;
            this.freeNonVolatile = freeNonVolatile;
            this.freeVolatile = freeVolatile;
        }
    }

    /** Null or -1 when the card does not report the value. */
    String profileVersion;
    String svn;
    String firmware;
    long freeNonVolatile = -1;
    long freeVolatile = -1;
    String defaultSmdp;
    String rootSmds;
    /** Null when the list could not be read. */
    List<Notification> notifications;
    /** Null when the card is not an eSTK.me card or does not report its product details. */
    EstkInfo estk;
    /** The EID of the SE that the LPA uses; null when it could not be read. */
    String eid;
    /** The SEs of an eSTK.me card; null when the card does not have that SE. */
    Se se0;
    Se se1;

    /** Whether the card has two SEs, which have different EIDs. */
    boolean hasTwoSes() {
        return se0 != null && se1 != null && !se0.eid.equals(se1.eid);
    }

    /** An EID, AID or serial number without its middle part; at least half of it is hidden. */
    static String mask(String value) {
        int length = value.length();
        return value.substring(0, Math.min(8, length / 4)) + "••••"
                + value.substring(length - Math.min(4, length / 4));
    }

    /** Reads everything over an open ISD-R channel; only EUICCInfo2 is required to work. */
    static EuiccInfo read(Apdu.Transceiver tx) throws Exception {
        EuiccInfo info = new EuiccInfo();
        info.parseInfo2(Apdu.transceive(tx, GET_INFO2));
        try {
            info.parseConfiguredData(Apdu.transceive(tx, GET_CONFIGURED_DATA));
        } catch (Exception ignored) {
            // Optional: the page shows the addresses as unknown.
        }
        try {
            info.parseNotifications(Apdu.transceive(tx, LIST_NOTIFICATIONS));
        } catch (Exception ignored) {
            info.notifications = null;
        }
        return info;
    }

    /** Reads an SE whose EID is known already, over an open ISD-R channel. */
    static Se readSe(Apdu.Transceiver tx, String eid) {
        EuiccInfo info = new EuiccInfo();
        try {
            info.parseInfo2(Apdu.transceive(tx, GET_INFO2));
        } catch (Exception ignored) {
            // Optional: the page shows the free space as unknown.
        }
        return new Se(eid, info.freeNonVolatile, info.freeVolatile);
    }

    /** Whether a profile is enabled, over an open ISD-R channel. */
    static boolean hasEnabledProfile(Apdu.Transceiver tx) throws Exception {
        byte[] list = Tlv.find(Tlv.parse(body(Apdu.transceive(tx, GET_PROFILE_STATES), 0xBF2D)), 0xA0);
        if (list == null) throw new IllegalStateException("Profile list unavailable");
        for (Tlv profile : Tlv.parse(list)) {
            byte[] state = Tlv.find(Tlv.parse(profile.value), 0x9F70);
            if (state != null && state.length == 1 && state[0] == 1) return true;
        }
        return false;
    }

    void parseInfo2(byte[] response) {
        List<Tlv> fields = Tlv.parse(body(response, 0xBF22));
        profileVersion = version(Tlv.find(fields, 0x81));
        svn = version(Tlv.find(fields, 0x82));
        firmware = version(Tlv.find(fields, 0x83));
        // extCardResource: an OCTET STRING with the TLVs of ETSI TS 102 226
        byte[] resource = Tlv.find(fields, 0x84);
        if (resource != null) {
            List<Tlv> memory = Tlv.parse(resource);
            freeNonVolatile = number(Tlv.find(memory, 0x82));
            freeVolatile = number(Tlv.find(memory, 0x83));
        }
    }

    void parseConfiguredData(byte[] response) {
        List<Tlv> fields = Tlv.parse(body(response, 0xBF3C));
        defaultSmdp = text(Tlv.find(fields, 0x80));
        rootSmds = text(Tlv.find(fields, 0x81));
    }

    void parseNotifications(byte[] response) {
        List<Notification> out = new ArrayList<>();
        byte[] list = Tlv.find(Tlv.parse(body(response, 0xBF28)), 0xA0);
        if (list == null) throw new IllegalStateException("Notification list unavailable");
        for (Tlv item : Tlv.parse(list)) {
            List<Tlv> fields = Tlv.parse(item.value);
            byte[] event = Tlv.find(fields, 0x81);
            String address = text(Tlv.find(fields, 0x0C));
            out.add(new Notification(event != null && event.length >= 2 ? event[1] & 0xFF : 0,
                    address != null ? address : ""));
        }
        notifications = out;
    }

    /** The value of {@code tag} in a successful response. */
    private static byte[] body(byte[] response, int tag) {
        int length = response.length;
        if (length < 2 || (response[length - 2] & 0xFF) != 0x90 || response[length - 1] != 0) {
            throw new IllegalStateException("Card returned "
                    + (length < 2 ? "no status" : Apdu.toHexUpper(response, length - 2, 2)));
        }
        byte[] data = new byte[length - 2];
        System.arraycopy(response, 0, data, 0, data.length);
        byte[] value = Tlv.find(Tlv.parse(data), tag);
        if (value == null) throw new IllegalStateException("Missing tag " + Integer.toHexString(tag));
        return value;
    }

    /** A three-byte VersionType as "2.3.1". */
    private static String version(byte[] value) {
        if (value == null || value.length != 3) return null;
        return (value[0] & 0xFF) + "." + (value[1] & 0xFF) + "." + (value[2] & 0xFF);
    }

    private static long number(byte[] value) {
        if (value == null || value.length == 0 || value.length > 7) return -1;
        long out = 0;
        for (byte b : value) out = (out << 8) | (b & 0xFF);
        return out;
    }

    private static String text(byte[] value) {
        return value == null || value.length == 0 ? null : new String(value, StandardCharsets.UTF_8);
    }

    /** One BER-TLV element. */
    static final class Tlv {
        final int tag;
        final byte[] value;

        private Tlv(int tag, byte[] value) {
            this.tag = tag;
            this.value = value;
        }

        static byte[] find(List<Tlv> items, int tag) {
            for (Tlv item : items) {
                if (item.tag == tag) return item.value;
            }
            return null;
        }

        static List<Tlv> parse(byte[] data) {
            List<Tlv> out = new ArrayList<>();
            int i = 0;
            while (i < data.length) {
                int tag = data[i++] & 0xFF;
                if ((tag & 0x1F) == 0x1F) {
                    int next;
                    do {
                        next = byteAt(data, i++);
                        tag = (tag << 8) | next;
                    } while ((next & 0x80) != 0);
                }
                int length = byteAt(data, i++);
                if (length > 0x80) {
                    int count = length & 0x7F;
                    if (count > 3) throw new IllegalStateException("TLV length too large");
                    length = 0;
                    while (count-- > 0) length = (length << 8) | byteAt(data, i++);
                } else if (length == 0x80) {
                    throw new IllegalStateException("Indefinite TLV length");
                }
                if (length > data.length - i) throw new IllegalStateException("Truncated TLV");
                byte[] value = new byte[length];
                System.arraycopy(data, i, value, 0, length);
                i += length;
                out.add(new Tlv(tag, value));
            }
            return out;
        }

        private static int byteAt(byte[] data, int index) {
            if (index >= data.length) throw new IllegalStateException("Truncated TLV");
            return data[index] & 0xFF;
        }
    }
}

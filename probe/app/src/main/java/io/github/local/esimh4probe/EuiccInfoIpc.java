// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import java.util.ArrayList;

/** Carries {@link EuiccInfo} from the LPA process, which owns the ISD-R channel, to the app. */
final class EuiccInfoIpc {
    private static final Uri LPA_PROVIDER = Uri.parse("content://com.miui.euicc.provider");

    static final String KEY_ISDR_AID = "isdr_aid";
    private static final String KEY_PROFILE_VERSION = "profile_version";
    private static final String KEY_SVN = "svn";
    private static final String KEY_FIRMWARE = "firmware";
    private static final String KEY_FREE_NV = "free_nv";
    private static final String KEY_FREE_RAM = "free_ram";
    private static final String KEY_SMDP = "default_smdp";
    private static final String KEY_SMDS = "root_smds";
    private static final String KEY_EVENTS = "notification_events";
    private static final String KEY_ADDRESSES = "notification_addresses";

    private static final String KEY_EID = "eid";
    /** Prefixes of the keys of each SE, see {@link #writeSe}. */
    private static final String SE0 = "se0_";
    private static final String SE1 = "se1_";
    private static final String KEY_ESTK_SKU = "estk_sku";
    private static final String KEY_ESTK_SERIAL = "estk_serial";
    private static final String KEY_ESTK_BOOTLOADER = "estk_bootloader";
    private static final String KEY_ESTK_FIRMWARE = "estk_firmware";
    private static final String KEY_ESTK_LANGUAGE = "estk_language";

    private EuiccInfoIpc() {}

    /**
     * Sends a request of {@link LpaHooks} and returns its answer, or null when the LPA is not
     * installed or not hooked. Blocks, so call it on a worker thread.
     */
    static Bundle call(Context ctx, String arg) {
        try {
            Bundle out = ctx.getContentResolver().call(LPA_PROVIDER, EuiccCardReader.PROBE_METHOD, arg, null);
            return out != null && out.containsKey("status") ? out : null;
        } catch (Throwable t) {
            return null;
        }
    }

    static void write(EuiccInfo info, Bundle out) {
        out.putString(KEY_PROFILE_VERSION, info.profileVersion);
        out.putString(KEY_SVN, info.svn);
        out.putString(KEY_FIRMWARE, info.firmware);
        out.putLong(KEY_FREE_NV, info.freeNonVolatile);
        out.putLong(KEY_FREE_RAM, info.freeVolatile);
        out.putString(KEY_SMDP, info.defaultSmdp);
        out.putString(KEY_SMDS, info.rootSmds);
        out.putString(KEY_EID, info.eid);
        writeSe(info.se0, SE0, out);
        writeSe(info.se1, SE1, out);
        if (info.estk != null) {
            out.putString(KEY_ESTK_SKU, info.estk.sku);
            out.putString(KEY_ESTK_SERIAL, info.estk.serial);
            out.putString(KEY_ESTK_BOOTLOADER, info.estk.bootloader);
            out.putString(KEY_ESTK_FIRMWARE, info.estk.firmware);
            out.putString(KEY_ESTK_LANGUAGE, info.estk.language);
        }
        if (info.notifications != null) {
            int count = info.notifications.size();
            int[] events = new int[count];
            String[] addresses = new String[count];
            for (int i = 0; i < count; i++) {
                events[i] = info.notifications.get(i).event;
                addresses[i] = info.notifications.get(i).address;
            }
            out.putIntArray(KEY_EVENTS, events);
            out.putStringArray(KEY_ADDRESSES, addresses);
        }
    }

    private static void writeSe(EuiccInfo.Se se, String prefix, Bundle out) {
        if (se == null) return;
        out.putString(prefix + KEY_EID, se.eid);
        out.putLong(prefix + KEY_FREE_NV, se.freeNonVolatile);
        out.putLong(prefix + KEY_FREE_RAM, se.freeVolatile);
    }

    private static EuiccInfo.Se readSe(Bundle in, String prefix) {
        String eid = in.getString(prefix + KEY_EID);
        return eid == null ? null
                : new EuiccInfo.Se(eid, in.getLong(prefix + KEY_FREE_NV, -1), in.getLong(prefix + KEY_FREE_RAM, -1));
    }

    static EuiccInfo read(Bundle in) {
        EuiccInfo info = new EuiccInfo();
        info.profileVersion = in.getString(KEY_PROFILE_VERSION);
        info.svn = in.getString(KEY_SVN);
        info.firmware = in.getString(KEY_FIRMWARE);
        info.freeNonVolatile = in.getLong(KEY_FREE_NV, -1);
        info.freeVolatile = in.getLong(KEY_FREE_RAM, -1);
        info.defaultSmdp = in.getString(KEY_SMDP);
        info.rootSmds = in.getString(KEY_SMDS);
        info.eid = in.getString(KEY_EID);
        info.se0 = readSe(in, SE0);
        info.se1 = readSe(in, SE1);
        EstkInfo estk = new EstkInfo();
        estk.sku = in.getString(KEY_ESTK_SKU);
        estk.serial = in.getString(KEY_ESTK_SERIAL);
        estk.bootloader = in.getString(KEY_ESTK_BOOTLOADER);
        estk.firmware = in.getString(KEY_ESTK_FIRMWARE);
        estk.language = in.getString(KEY_ESTK_LANGUAGE);
        if (!estk.isEmpty()) info.estk = estk;
        int[] events = in.getIntArray(KEY_EVENTS);
        String[] addresses = in.getStringArray(KEY_ADDRESSES);
        if (events != null && addresses != null && events.length == addresses.length) {
            info.notifications = new ArrayList<>();
            for (int i = 0; i < events.length; i++) {
                info.notifications.add(new EuiccInfo.Notification(events[i], addresses[i]));
            }
        }
        return info;
    }
}

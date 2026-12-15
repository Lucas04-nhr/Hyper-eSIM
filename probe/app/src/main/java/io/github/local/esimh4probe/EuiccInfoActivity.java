// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import android.os.Bundle;
import android.text.format.Formatter;
import io.github.local.esimh4ui.UiKit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Details of the eUICC in SIM2 and its pending notifications, read through the LPA process
 * (see {@link LpaHooks}). For eSTK.me cards it adds the product details ({@link EstkInfo}). The EIDs,
 * the AID and the serial number are masked until the user taps them, and the page does not store or
 * log them. It never receives an ICCID.
 */
public final class EuiccInfoActivity extends InfoPageActivity {
    /** The last answer, to show or hide values without reading the card again. */
    private volatile Bundle lastAnswer;
    /** The EIDs, AIDs and serial numbers that the user tapped to see in full. */
    private final Set<String> shownValues = ConcurrentHashMap.newKeySet();

    @Override
    String pageTitle() {
        return getString(R.string.row_euicc_info);
    }

    @Override
    List<Section> load() {
        Bundle answer = EuiccInfoIpc.call(this, LpaHooks.ARG_EUICC_INFO);
        lastAnswer = answer;
        return sections(answer);
    }

    private List<Section> sections(Bundle answer) {
        List<Section> out = new ArrayList<>();
        Section card = new Section(getString(R.string.euicc_section_card));
        out.add(card);
        String status = answer != null ? answer.getString("status", "") : "";
        if (!"ok".equals(status)) {
            card.note(describeError(answer, status));
            return out;
        }

        EuiccInfo info = EuiccInfoIpc.read(answer);
        addText(card, R.string.euicc_svn, info.svn);
        addText(card, R.string.euicc_profile_version, info.profileVersion);
        addText(card, R.string.euicc_firmware, info.firmware);
        if (!info.hasTwoSes()) {
            addSize(card, R.string.euicc_free_storage, info.freeNonVolatile);
            addSize(card, R.string.euicc_free_ram, info.freeVolatile);
        }
        addMasked(card, R.string.euicc_isdr, answer.getString(EuiccInfoIpc.KEY_ISDR_AID));

        if (info.hasTwoSes()) {
            out.add(se(SeOptions.name(IsdrAid.PREF_SE0), info.se0, info.eid));
            out.add(se(SeOptions.name(IsdrAid.PREF_SE1), info.se1, info.eid));
        } else if (info.eid != null) {
            Section eid = new Section(getString(R.string.euicc_section_eid));
            addMasked(eid, R.string.euicc_section_eid, info.eid);
            out.add(eid);
        }
        if (info.estk != null) out.add(estk(info.estk));

        Section servers = new Section(getString(R.string.euicc_section_servers));
        servers.line(getString(R.string.euicc_smdp),
                info.defaultSmdp != null ? info.defaultSmdp : getString(R.string.euicc_not_set), null, false);
        servers.line(getString(R.string.euicc_smds),
                info.rootSmds != null ? info.rootSmds : getString(R.string.euicc_not_set), null, false);
        out.add(servers);
        out.add(notifications(info));
        return out;
    }

    /** One SE of an eSTK.me card that has two; {@code eidInUse} is that of the SE the LPA uses. */
    private Section se(String name, EuiccInfo.Se se, String eidInUse) {
        Section section = new Section(se.eid.equals(eidInUse) ? getString(R.string.euicc_se_in_use, name) : name);
        addSize(section, R.string.euicc_free_storage, se.freeNonVolatile);
        addSize(section, R.string.euicc_free_ram, se.freeVolatile);
        addMasked(section, R.string.euicc_section_eid, se.eid);
        return section;
    }

    /** Adds a value that identifies the card; tapping it shows or hides its middle part. */
    private void addMasked(Section section, int label, String value) {
        if (value == null) {
            addText(section, label, null);
            return;
        }
        boolean shown = shownValues.contains(value);
        section.tappableLine(getString(label), shown ? value : EuiccInfo.mask(value), true,
                getString(shown ? R.string.euicc_value_hide : R.string.euicc_value_show), () -> {
                    if (!shownValues.remove(value)) shownValues.add(value);
                    show(sections(lastAnswer));
                });
    }

    private Section estk(EstkInfo info) {
        Section section = new Section(getString(R.string.euicc_section_estk));
        addKnown(section, R.string.estk_sku, info.sku);
        if (info.serial != null) addMasked(section, R.string.estk_serial, info.serial);
        addKnown(section, R.string.estk_bootloader, info.bootloader);
        addKnown(section, R.string.euicc_firmware, info.firmware);
        addKnown(section, R.string.estk_language, info.language);
        return section;
    }

    private void addKnown(Section section, int label, String value) {
        if (value != null) addText(section, label, value);
    }

    private Section notifications(EuiccInfo info) {
        Section section = new Section(getString(R.string.euicc_section_notifications));
        if (info.notifications == null) return section.note(getString(R.string.notif_unreadable));
        if (info.notifications.isEmpty()) return section.note(getString(R.string.notif_none));
        section.note(getString(R.string.notif_note));
        for (EuiccInfo.Notification item : info.notifications) {
            section.line(getString(eventName(item.event)),
                    item.address.isEmpty() ? "—" : item.address, null, false);
        }
        return section.action(getString(R.string.notif_send), this::confirmSend);
    }

    private static int eventName(int event) {
        switch (event) {
            case EuiccInfo.EVENT_INSTALL:
                return R.string.notif_install;
            case EuiccInfo.EVENT_ENABLE:
                return R.string.notif_enable;
            case EuiccInfo.EVENT_DISABLE:
                return R.string.notif_disable;
            case EuiccInfo.EVENT_DELETE:
                return R.string.notif_delete;
            default:
                return R.string.notif_other;
        }
    }

    private void confirmSend() {
        UiKit.showDialog(this, palette, getString(R.string.notif_confirm_title),
                getString(R.string.notif_confirm_message), false,
                getString(R.string.notif_send), this::send,
                getString(io.github.local.esimh4ui.R.string.ui_cancel));
    }

    private void send() {
        toast(R.string.notif_sending);
        runInBackground(() -> {
            Bundle answer = EuiccInfoIpc.call(getApplicationContext(), LpaHooks.ARG_SEND_NOTIFICATIONS);
            String status = answer != null ? answer.getString("status", "") : "";
            runOnUiThread(() -> {
                switch (status) {
                    case "ok":
                        toast(R.string.notif_sent);
                        break;
                    case "busy":
                        toast(R.string.euicc_err_busy);
                        break;
                    case "timeout":
                        toast(R.string.notif_timeout);
                        break;
                    default:
                        toast(R.string.notif_failed);
                        break;
                }
                if (!isFinishing() && !isDestroyed()) refresh(false);
            });
        });
    }

    private String describeError(Bundle answer, String status) {
        if (answer == null) return getString(R.string.euicc_err_hook);
        switch (status) {
            case "disabled":
                return getString(R.string.euicc_err_disabled);
            case "busy":
                return getString(R.string.euicc_err_busy);
            case "normal":
                return getString(R.string.euicc_err_normal);
            case "denied":
                return getString(R.string.euicc_err_hook);
            default:
                return getString(R.string.euicc_err_read, answer.getString("error", "?"));
        }
    }

    private void addText(Section section, int label, String value) {
        section.line(getString(label), value != null ? value : "—", null, true);
    }

    private void addSize(Section section, int label, long bytes) {
        section.line(getString(label), bytes >= 0 ? Formatter.formatShortFileSize(this, bytes) : "—", null, false);
    }
}

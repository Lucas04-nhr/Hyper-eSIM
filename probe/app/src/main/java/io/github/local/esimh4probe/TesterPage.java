// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

package io.github.local.esimh4probe;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.telephony.euicc.DownloadableSubscription;
import android.telephony.euicc.EuiccManager;
import android.util.Log;
import android.widget.Toast;
import io.github.local.esimh4ui.BannerTag;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Test tab: acts as a mock carrier app to verify EuiccManager one-click eSIM installation,
 * LPA:// URI bridging and the authorization dialog safely. Codes on {@code test.esim.local} are
 * stopped by the compat module after the user confirms, so nothing is written to the card.
 *
 * <p>The logic and state live here; the page ({@code MainScreen.kt}) reads {@link #status()} and
 * {@link #log()} after {@link Listener#onChanged}. The host activity calls {@link #start} and
 * forwards {@link #onResume}, {@link #release} and {@link #onActivityResult} to this page.
 */
final class TesterPage {
    /** Shows or hides the Test tab; kept in the app's own preferences (no root needed). */
    static final String PREFS = "ui";
    static final String KEY_SHOW_TESTER = "show_tester_tab";

    private static final String TAG = "EsimH4Tester";
    private static final String KEY_CARD_TYPE = "xiaomi_esim_h4_card_type";
    private static final String ACTION_DOWNLOAD_CB = "io.github.local.esimh4probe.ACTION_TESTER_DOWNLOAD_CB";
    static final String DEFAULT_MOCK_CODE = "LPA:1$test.esim.local$MOCK-TEST-001";
    private static final int REQ_RESOLVE = 1001;
    private static final int REQ_ACTIVATE = 1002;

    static boolean isEnabled(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_TESTER, true);
    }

    static void setEnabled(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SHOW_TESTER, enabled).apply();
    }

    /** Called on the UI thread when {@link #status()} or {@link #log()} changed. */
    interface Listener {
        void onChanged();
    }

    /** The readiness banner. */
    static final class Status {
        /** Still checking: only {@link #title} is set. */
        final boolean checking;
        final boolean ready;
        final String title;
        /** Version line when ready, otherwise the reason it is not ready. */
        final String text;
        final List<BannerTag> tags;

        Status(boolean checking, boolean ready, String title, String text, List<BannerTag> tags) {
            this.checking = checking;
            this.ready = ready;
            this.title = title;
            this.text = text;
            this.tags = tags;
        }
    }

    private final Activity activity;
    private Listener listener;
    private Status status;
    private boolean started;
    private boolean logVisible;
    private final HiddenEntryGesture logGesture = new HiddenEntryGesture();

    boolean isLogVisible() {
        return logVisible;
    }

    void onStatusTap() {
        if (logVisible) {
            Toast.makeText(activity, R.string.log_already_shown, Toast.LENGTH_SHORT).show();
            return;
        }
        if (logGesture.tap(activity, R.string.log_taps_remaining, R.string.log_shown)) {
            logVisible = true;
            notifyChanged();
        }
    }
    private final StringBuilder logBuffer = new StringBuilder();
    private int requestSeq = 1;
    private boolean receiverRegistered;

    private final BroadcastReceiver downloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !ACTION_DOWNLOAD_CB.equals(intent.getAction())) return;
            int resultCode = getResultCode();
            String phase = intent.getStringExtra("phase");
            int detailed = intent.getIntExtra(EuiccManager.EXTRA_EMBEDDED_SUBSCRIPTION_DETAILED_CODE, 0);
            boolean mockIntercepted = intent.getBooleanExtra("io.github.local.esimh4.MOCK_INTERCEPTED", false);
            Log.i(TAG, "Callback received: phase=" + phase + ", resultCode=" + resultCode
                    + ", detailed=" + detailed + ", mock=" + mockIntercepted);

            if ("initial".equals(phase)) {
                if (resultCode == EuiccManager.EMBEDDED_SUBSCRIPTION_RESULT_RESOLVABLE_ERROR) {
                    appendLog(str(R.string.log_resolvable));
                    appendLog(str(R.string.log_resolvable_note));
                    try {
                        EuiccManager em = activity.getSystemService(EuiccManager.class);
                        Intent cb = new Intent(ACTION_DOWNLOAD_CB)
                                .setPackage(activity.getPackageName())
                                .putExtra("phase", "resolved");
                        PendingIntent pi = PendingIntent.getBroadcast(
                                activity,
                                ++requestSeq,
                                cb,
                                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE
                        );
                        em.startResolutionActivity(activity, REQ_RESOLVE, intent, pi);
                    } catch (Throwable t) {
                        appendLog(activity.getString(R.string.log_resolution_failed,
                                t.getClass().getSimpleName() + ": " + t.getMessage()));
                    }
                } else if (resultCode == EuiccManager.EMBEDDED_SUBSCRIPTION_RESULT_OK) {
                    appendLog(str(R.string.log_direct_ok));
                } else {
                    appendLog(activity.getString(R.string.log_request_error, resultCode, detailed));
                }
            } else {
                if (resultCode == EuiccManager.EMBEDDED_SUBSCRIPTION_RESULT_OK) {
                    if (mockIntercepted) {
                        appendLog(str(R.string.log_after_auth_ok));
                        appendLog(str(R.string.log_mock_intercepted));
                    } else {
                        appendLog(str(R.string.log_real_ok));
                    }
                } else {
                    appendLog(activity.getString(R.string.log_after_auth_end, resultCode));
                }
            }
        }
    };

    TesterPage(Activity activity) {
        this.activity = activity;
        this.status = new Status(true, false, activity.getString(R.string.tester_state_checking), null,
                new ArrayList<>());
    }

    void setListener(Listener l) {
        this.listener = l;
    }

    Status status() {
        return status;
    }

    String log() {
        return logBuffer.toString();
    }

    /** Starts listening for download callbacks and reads the status; safe to call twice. */
    void start() {
        if (started) return;
        started = true;
        activity.registerReceiver(downloadReceiver, new IntentFilter(ACTION_DOWNLOAD_CB), Context.RECEIVER_EXPORTED);
        receiverRegistered = true;
        refreshStatus();
        appendLog(activity.getString(R.string.log_ready, ProbeInspector.MODULE_LABEL));
    }

    void hideLog() {
        logVisible = false;
        notifyChanged();
    }

    void clearLog() {
        logBuffer.setLength(0);
        logBuffer.append(str(R.string.log_cleared)).append("\n");
        notifyChanged();
    }

    void logCodeReset() {
        appendLog(activity.getString(R.string.log_reset_code, DEFAULT_MOCK_CODE));
    }

    private void notifyChanged() {
        if (listener != null) listener.onChanged();
    }

    private String str(int res) {
        return activity.getString(res);
    }

    void onResume() {
        refreshStatus();
    }

    /** Call from the host's {@code onDestroy}. */
    void release() {
        if (!receiverRegistered) return;
        receiverRegistered = false;
        try {
            activity.unregisterReceiver(downloadReceiver);
        } catch (Throwable ignored) {
        }
    }

    /** Returns true when the result belongs to this page. */
    boolean onActivityResult(int requestCode, int resultCode) {
        if (requestCode == REQ_RESOLVE) {
            appendLog(str(resultCode == Activity.RESULT_OK
                    ? R.string.log_auth_result_ok
                    : R.string.log_auth_result_cancel));
            return true;
        } else if (requestCode == REQ_ACTIVATE) {
            appendLog(activity.getString(R.string.log_activate_result, resultCode));
            return true;
        }
        return false;
    }

    /** Reads the readiness status again (pull to refresh calls this). */
    void refreshStatus() {
        status = readStatus();
        notifyChanged();
    }

    private Status readStatus() {
        String notReady = str(R.string.tester_state_not_ready);
        List<BannerTag> none = new ArrayList<>();
        try {
            boolean lpaPrivMounted = ProbeInspector.isLpaPrivMounted(activity.getPackageManager());
            EuiccManager em = activity.getSystemService(EuiccManager.class);
            boolean enabled = em != null && em.isEnabled();
            int defaultCardId = ProbeInspector.defaultEuiccCardId(activity.getSystemService(TelephonyManager.class));
            int cardType = Settings.Secure.getInt(activity.getContentResolver(), KEY_CARD_TYPE, -1);
            String version = defaultCardId >= 0
                    ? ProbeInspector.MODULE_LABEL + " · cardId " + defaultCardId
                    : ProbeInspector.MODULE_LABEL;
            if (!lpaPrivMounted) {
                return new Status(false, false, notReady, str(R.string.tester_reason_mount), none);
            } else if (!enabled) {
                return new Status(false, false, notReady, str(R.string.tester_reason_euicc), none);
            } else if (cardType != 1) {
                return new Status(false, false, notReady, str(R.string.tester_reason_card), none);
            }
            List<BannerTag> tags = new ArrayList<>();
            tags.add(new BannerTag(str(R.string.tag_sim2_esim), true));
            tags.add(new BannerTag("LPA", false));
            tags.add(new BannerTag("eUICC", false));
            return new Status(false, true, str(R.string.tester_state_ready), version, tags);
        } catch (Throwable t) {
            return new Status(false, false, notReady,
                    activity.getString(R.string.st_error, String.valueOf(t.getMessage())), none);
        }
    }

    /** Test 1: the carrier install flow; an empty code uses {@link #DEFAULT_MOCK_CODE}. */
    void startMockDownload(String code) {
        try {
            if (!ProbeInspector.isLpaPrivMounted(activity.getPackageManager())) {
                appendLog(str(R.string.log_err_mount));
                return;
            }
            EuiccManager em = activity.getSystemService(EuiccManager.class);
            if (em == null || !em.isEnabled()) {
                appendLog(str(R.string.log_err_euicc));
                return;
            }
            String raw = code != null ? code.trim() : "";
            if (raw.isEmpty()) raw = DEFAULT_MOCK_CODE;
            appendLog("----------------------------------------");
            appendLog(str(R.string.log_start_download));
            appendLog(activity.getString(R.string.log_code, ActivationCode.redact(raw)));
            DownloadableSubscription sub = DownloadableSubscription.forActivationCode(raw);
            Intent cb = new Intent(ACTION_DOWNLOAD_CB).setPackage(activity.getPackageName()).putExtra("phase", "initial");
            PendingIntent pi = PendingIntent.getBroadcast(
                    activity,
                    ++requestSeq,
                    cb,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE
            );
            em.downloadSubscription(sub, true, pi);
        } catch (Throwable t) {
            appendLog(activity.getString(R.string.log_call_error, t.getClass().getSimpleName() + ": " + t.getMessage()));
        }
    }

    /** Test 2: opens the code as an LPA: link. */
    void startLpaUriTest(String code) {
        try {
            String raw = code != null ? code.trim() : DEFAULT_MOCK_CODE;
            if (!raw.regionMatches(true, 0, "LPA:", 0, 4)) {
                raw = "LPA:" + raw;
            }
            appendLog("----------------------------------------");
            appendLog(activity.getString(R.string.log_start_view, ActivationCode.redact(raw)));
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(raw));
            activity.startActivity(intent);
        } catch (Throwable t) {
            appendLog(activity.getString(R.string.log_view_failed, t.getClass().getSimpleName()));
        }
    }

    /** Test 3: the standard activation page. */
    @SuppressWarnings("deprecation")
    void startStandardActivationTest() {
        try {
            appendLog("----------------------------------------");
            appendLog(str(R.string.log_start_activation));
            Intent intent = new Intent(EuiccManager.ACTION_START_EUICC_ACTIVATION);
            activity.startActivityForResult(intent, REQ_ACTIVATE);
        } catch (Throwable t) {
            appendLog(activity.getString(R.string.log_activation_failed, t.getClass().getSimpleName()));
        }
    }

    private void appendLog(String msg) {
        String ts = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
        logBuffer.append("[").append(ts).append("] ").append(msg).append("\n");
        Log.i(TAG, msg);
        notifyChanged();
    }
}

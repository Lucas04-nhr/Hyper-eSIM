// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

package io.github.local.esimh4probe;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;
import io.github.local.esimh4ui.ThemedActivity;
import io.github.local.esimh4ui.UiKit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.json.JSONObject;

/**
 * Control panel for the Xiaomi HyperOS 4 removable eSIM (SIM2) bridge.
 * Home tab: status banner and live diagnostics. Test tab (optional, see {@link TesterPage}): mock
 * carrier install checks. Settings tab: feature switches, theme and about.
 *
 * <p>The pages are in {@code MainScreen.kt}; they read {@link DashboardModel} and change settings
 * through {@link #requestSwitch} and {@link #requestSe}.
 */
public final class MainActivity extends ThemedActivity {
    private static final String TAG = "EsimH4Probe";
    private static final String ACTION_SCRIPT = RootShell.MODULE_DIR + "/action.sh";
    /** Saves the selected page id (not its index), because the Test tab can be hidden. */
    private static final String STATE_PAGE = "page";
    static final int PAGE_HOME = 0;
    static final int PAGE_TESTER = 1;
    static final int PAGE_SETTINGS = 2;

    // Settings switches, see requestSwitch
    static final String SW_MASTER = "master";
    static final String SW_SYSTEM_ESIM = "system_esim";
    static final String SW_CARRIER_BRIDGE = "carrier_bridge";
    static final String SW_LPA_URI_BRIDGE = "lpa_uri_bridge";
    static final String SW_REWRITE_TEXT = "rewrite_text";
    static final String SW_UMOUNT_GUARD = "umount_guard";

    private static final ExecutorService IO_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "EsimH4-UIWorker");
        t.setDaemon(true);
        return t;
    });

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean refreshing = new AtomicBoolean(false);
    /** Callbacks waiting for the current dashboard refresh; touched on the UI thread only. */
    private final List<Runnable> refreshDone = new ArrayList<>();
    private JSONObject lastReport = null;
    /** Null until the card was looked at; touched on the UI thread only. */
    private SeOptions lastSe;

    /** The Compose screen's state; null until the user agreed to the statement. */
    private MainUiState composeUi;
    private Toast toast;

    /** Null while the Test tab is hidden. */
    private TesterPage testerPage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Onboarding.isAccepted(this)) {
            // Finishing here skips onResume, so nothing connects to the network before the user agreed
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }
        LaunchAnimation launchAnimation = LaunchAnimation.install(this);
        refreshDone.add(launchAnimation::markReady);
        boolean showTester = TesterPage.isEnabled(this);
        int savedPage = savedInstanceState != null ? savedInstanceState.getInt(STATE_PAGE, PAGE_HOME) : PAGE_HOME;
        boolean autoTest = showTester && savedInstanceState == null
                && getIntent() != null && getIntent().getBooleanExtra("auto_test", false);
        if (autoTest) savedPage = PAGE_TESTER;
        if (savedPage == PAGE_TESTER && !showTester) savedPage = PAGE_HOME;

        if (showTester) {
            testerPage = new TesterPage(this);
            testerPage.start();
        }
        composeUi = new MainUiState(showTester, savedPage);
        UiKit.applyEdgeToEdge(this, palette);
        MainScreen.setMainContent(this, composeUi);
        refreshDashboard();
        if (autoTest) {
            uiHandler.postDelayed(() -> {
                if (testerPage != null) testerPage.startMockDownload(TesterPage.DEFAULT_MOCK_CODE);
            }, 400);
        }
    }

    // --- for the Compose screen (MainScreen.kt) -------------------------------------------------

    /** The theme colors (the field is protected). */
    UiKit.Palette paletteColors() {
        return palette;
    }

    /** The Test tab's logic, or null while the tab is hidden. */
    TesterPage testerPage() {
        return testerPage;
    }

    void openMobileNetwork() {
        try {
            startActivity(new Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS));
        } catch (Throwable e) {
            showToast(getString(R.string.snack_mobile_network_failed));
        }
    }

    void openDeviceStatus() {
        startActivity(new Intent(this, DeviceStatusActivity.class));
    }

    void openEuiccInfo() {
        startActivity(new Intent(this, EuiccInfoActivity.class));
    }

    void openTroubleshoot() {
        startActivity(new Intent(this, TroubleshootActivity.class));
    }

    void openAbout() {
        startActivity(new Intent(this, AboutActivity.class));
    }

    void openTheme() {
        openThemeSettings(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        UpdateChecker.checkOnLaunch(this);
        if (isThemeRecreating()) return;
        refreshDashboard();
        if (testerPage != null) testerPage.onResume();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (composeUi != null) outState.putInt(STATE_PAGE, composeUi.getCurrentPage());
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (testerPage != null) testerPage.onActivityResult(requestCode, resultCode);
    }

    @Override
    protected void onDestroy() {
        if (testerPage != null) testerPage.release();
        uiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private final HiddenEntryGesture diagnosticsGesture = new HiddenEntryGesture();

    void onProbeStatusTap() {
        if (diagnosticsGesture.tap(this, R.string.diag_taps_remaining, R.string.diag_opened)) {
            showDiagnosticsDialog();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Actions
    // ---------------------------------------------------------------------------------------------

    void openNativeEsimManager() {
        if (lastReport != null) {
            if (!lastReport.optBoolean("moduleActive", true)) {
                showToast(getString(R.string.snack_enable_master_first));
                return;
            }
            if (!lastReport.optBoolean("lpaPrivMounted", true)) {
                showToast(getString(R.string.snack_lpa_not_mounted));
                return;
            }
            int cardType = lastReport.optInt("cardType", -1);
            if (cardType == 0) {
                showToast(getString(R.string.snack_no_esim_card));
                return;
            }
            int esimSwitch = lastReport.optInt("esimSwitch", 1);
            if (cardType == 1 && esimSwitch == 0) {
                UiKit.showDialog(
                        this,
                        palette,
                        getString(R.string.dialog_esim_off_title),
                        getString(R.string.dialog_esim_off_message),
                        false,
                        getString(R.string.dialog_esim_off_confirm),
                        () -> {
                            setBusy(true);
                            IO_EXEC.execute(() -> {
                                Bundle extras = new Bundle();
                                extras.putBoolean("enabled", true);
                                Bundle res = ProbeInspector.callPhoneCtrl(MainActivity.this, "set_esim_state", extras);
                                boolean ok = res != null && res.getBoolean("ok", false);
                                runOnUiThread(() -> {
                                    setBusy(false);
                                    if (ok) {
                                        refreshDashboard();
                                        launchMiuiEsimProfileList();
                                    } else {
                                        showToast(getString(R.string.snack_wake_failed));
                                    }
                                });
                            });
                        },
                        getString(io.github.local.esimh4ui.R.string.ui_cancel));
                return;
            }
        }
        launchMiuiEsimProfileList();
    }

    private void launchMiuiEsimProfileList() {
        // Primary: direct foreground launch of MIUIEsimLPA's exported ProfileListActivity
        // (exported=true with no MODIFY_PHONE_STATE / BIND_EUICC_SERVICE permission gate,
        // avoiding EuiccUiDispatcherActivity's SecurityException for normal app UIDs while
        // preserving foreground BAL_ALLOW_VISIBLE_WINDOW transition).
        try {
            Intent direct = new Intent();
            direct.setComponent(new ComponentName(
                    ProbeInspector.LPA_PKG,
                    "com.miui.euicc.ui.main.ProfileListActivity"));
            direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(direct);
            return;
        } catch (Throwable primaryErr) {
            Log.w(TAG, "Direct ProfileListActivity launch failed, trying phone dispatcher", primaryErr);
        }

        // Fallback: ask privileged com.android.phone (uid 1001, holds MODIFY_PHONE_STATE & BIND_EUICC_SERVICE)
        // to dispatch ACTION_MANAGE_EMBEDDED_SUBSCRIPTIONS.
        IO_EXEC.execute(() -> {
            Bundle res = ProbeInspector.callPhoneCtrl(MainActivity.this, "open_esim_manager", null);
            boolean ok = res != null && res.getBoolean("ok", false);
            if (!ok) {
                String err = res != null ? res.getString("error", "") : "";
                runOnUiThread(() -> showToast(err.isEmpty()
                        ? getString(R.string.snack_open_lpa_failed)
                        : getString(R.string.snack_open_lpa_failed_detail, err)));
            }
        });
    }

    void triggerReprobeSim2() {
        setBusy(true);
        IO_EXEC.execute(() -> {
            Bundle res = ProbeInspector.callPhoneCtrl(MainActivity.this, "reprobe", null);
            try {
                Thread.sleep(500);
            } catch (InterruptedException ignored) {
            }
            runOnUiThread(() -> {
                setBusy(false);
                boolean ok = res != null && res.getBoolean("ok", false);
                showToast(getString(ok ? R.string.snack_reprobe_ok : R.string.snack_reprobe_failed));
                refreshDashboard();
            });
        });
    }

    /**
     * Applies a settings switch ({@code SW_*}). {@code done} runs on the UI thread
     * with false when the change failed, so the caller can show the old state again; on success
     * the dashboard is refreshed and the next report shows the new state.
     */
    void requestSwitch(String key, boolean on, Consumer<Boolean> done) {
        switch (key) {
            case SW_MASTER:
                runRootAction(new String[]{on ? "on" : "off"}, done, output -> {
                    if (output.contains("RESULT=MISSING_METAMODULE")) {
                        showInfoDialog(getString(R.string.dialog_missing_metamodule_title),
                                getString(R.string.dialog_missing_metamodule_message));
                    } else if (output.contains("RESULT=NEED_REBOOT")) {
                        showInfoDialog(getString(R.string.dialog_need_reboot_title),
                                getString(R.string.dialog_need_reboot_message));
                    } else if (output.contains("RESULT=ACTIVE_NOW")) {
                        showToast(getString(R.string.snack_master_on));
                    } else if (output.contains("RESULT=OFF_APPLIED")) {
                        showInfoDialog(getString(R.string.dialog_master_off_title),
                                getString(R.string.dialog_master_off_message));
                    } else {
                        showToast(getString(on ? R.string.snack_master_on_sent : R.string.snack_master_off_sent));
                    }
                    refreshDashboard();
                });
                break;
            case SW_SYSTEM_ESIM:
                setBusy(true);
                IO_EXEC.execute(() -> {
                    Bundle extras = new Bundle();
                    extras.putBoolean("enabled", on);
                    Bundle res = ProbeInspector.callPhoneCtrl(MainActivity.this, "set_esim_state", extras);
                    boolean ok = res != null && res.getBoolean("ok", false);
                    runOnUiThread(() -> {
                        setBusy(false);
                        done.accept(ok);
                        if (!ok) {
                            showToast(getString(R.string.snack_esim_toggle_failed));
                        } else {
                            showToast(getString(on ? R.string.snack_esim_on : R.string.snack_esim_off));
                            refreshDashboard();
                        }
                    });
                });
                break;
            case SW_CARRIER_BRIDGE:
                updatePhonePref(CardTypeGuard.KEY_CARRIER_BRIDGE, on,
                        getString(on ? R.string.snack_carrier_on : R.string.snack_carrier_off), done);
                break;
            case SW_REWRITE_TEXT:
                updatePhonePref(CardTypeGuard.KEY_REWRITE_TEXT, on,
                        getString(on ? R.string.snack_rewrite_on : R.string.snack_rewrite_off), done);
                break;
            case SW_LPA_URI_BRIDGE:
                try {
                    ComponentName comp = new ComponentName(this, LpaBridgeActivity.class);
                    getPackageManager().setComponentEnabledSetting(
                            comp,
                            on
                                    ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                    : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP);
                } catch (Throwable e) {
                    done.accept(false);
                    showToast(getString(R.string.snack_component_failed, e.getClass().getSimpleName()));
                    return;
                }
                IO_EXEC.execute(() -> {
                    Bundle extras = new Bundle();
                    extras.putString("key", CardTypeGuard.KEY_LPA_URI_BRIDGE);
                    extras.putBoolean("enabled", on);
                    ProbeInspector.callPhoneCtrl(MainActivity.this, "set_pref", extras);
                    runOnUiThread(() -> {
                        done.accept(true);
                        showToast(getString(on ? R.string.snack_lpa_uri_on : R.string.snack_lpa_uri_off));
                        refreshDashboard();
                    });
                });
                break;
            case SW_UMOUNT_GUARD:
                runRootAction(new String[]{"umount_guard", on ? "on" : "off"}, done, output -> {
                    showToast(getString(on ? R.string.snack_umount_on : R.string.snack_umount_off));
                    refreshDashboard();
                });
                break;
            default:
                done.accept(false);
                break;
        }
    }

    /** Selects the SE of eSTK.me cards, a value of {@link SeOptions}; {@code done} as above. */
    void requestSe(String value, Consumer<Boolean> done) {
        runRootAction(new String[]{"isdr_se", value}, done, output -> {
            UiKit.showDialog(this, palette, getString(R.string.dialog_se_title), getString(R.string.dialog_se_message),
                    false, getString(R.string.soft_reboot), this::softReboot, null);
            refreshDashboard();
        });
    }

    private void softReboot() {
        showToast(getString(R.string.soft_reboot_running));
        IO_EXEC.execute(() -> {
            if (RootShell.softReboot().status == RootShell.Status.OK) return;
            runOnUiThread(() -> showToast(getString(R.string.soft_reboot_failed)));
        });
    }

    /** Shows or hides the Test tab. */
    void setTesterTabShown(boolean on) {
        TesterPage.setEnabled(this, on);
        showToast(getString(on ? R.string.snack_tester_on : R.string.snack_tester_off));
        if (on && testerPage == null) {
            testerPage = new TesterPage(this);
            testerPage.start();
        } else if (!on && testerPage != null) {
            testerPage.release();
            testerPage = null;
        }
        composeUi.setShowTester(on);
    }

    private void updatePhonePref(String key, boolean isChecked, String okMsg, Consumer<Boolean> done) {
        IO_EXEC.execute(() -> {
            Bundle extras = new Bundle();
            extras.putString("key", key);
            extras.putBoolean("enabled", isChecked);
            Bundle res = ProbeInspector.callPhoneCtrl(MainActivity.this, "set_pref", extras);
            boolean ok = res != null && res.getBoolean("ok", false);
            runOnUiThread(() -> {
                done.accept(ok);
                if (!ok) {
                    showToast(getString(R.string.snack_pref_failed));
                } else {
                    showToast(okMsg);
                    refreshDashboard();
                }
            });
        });
    }

    private interface ActionCallback {
        void onSuccess(String stdout);
    }

    /** Runs action.sh with root; {@code done} gets false (and the reason shows) when it fails. */
    private void runRootAction(String[] args, Consumer<Boolean> done, ActionCallback callback) {
        setBusy(true);
        IO_EXEC.execute(() -> {
            RootShell.Result result = RootShell.run("sh " + ACTION_SCRIPT + " " + String.join(" ", args));
            runOnUiThread(() -> {
                setBusy(false);
                done.accept(result.status == RootShell.Status.OK);
                switch (result.status) {
                    case OK:
                        callback.onSuccess(result.output);
                        break;
                    case SCRIPT_FAILED:
                        showInfoDialog(getString(R.string.dialog_script_failed_title),
                                result.output.replace("RESULT=ERROR", "").trim());
                        refreshDashboard();
                        break;
                    case TIMEOUT:
                        showInfoDialog(getString(R.string.dialog_root_timeout_title),
                                getString(R.string.dialog_root_timeout_message));
                        break;
                    default:
                        showRootPermissionDialog();
                        break;
                }
            });
        });
    }

    private void showRootPermissionDialog() {
        UiKit.showDialog(
                this,
                palette,
                getString(R.string.dialog_root_title),
                getString(R.string.dialog_root_message, getString(R.string.app_name)),
                false,
                null,
                null,
                getString(R.string.dialog_got_it));
    }

    private void showInfoDialog(String title, String message) {
        UiKit.showDialog(this, palette, title, message, false, null, null, null);
    }

    void showDiagnosticsDialog() {
        String pretty;
        try {
            JSONObject obj = lastReport != null
                    ? lastReport
                    : new JSONObject(ProbeInspector.inspect(this));
            pretty = obj.toString(2);
        } catch (Throwable e) {
            pretty = getString(R.string.diag_read_failed, String.valueOf(e.getMessage()));
        }
        final String reportText = pretty;
        UiKit.showDialog(
                this,
                palette,
                getString(R.string.diag_title),
                reportText,
                true,
                getString(R.string.diag_copy),
                () -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("EsimH4Diagnostics", reportText));
                        showToast(getString(R.string.snack_diag_copied));
                    }
                },
                getString(R.string.diag_close));
    }

    private void setBusy(boolean busy) {
        composeUi.setBusy(busy);
    }

    void showToast(String msg) {
        if (isFinishing() || isDestroyed()) return;
        if (toast != null) toast.cancel();
        toast = Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT);
        toast.show();
    }

    // ---------------------------------------------------------------------------------------------
    // Dashboard
    // ---------------------------------------------------------------------------------------------

    void refreshDashboard() {
        refreshDashboard(null);
    }

    /** {@code onDone} runs on the UI thread once the running (or a new) refresh has finished. */
    void refreshDashboard(Runnable onDone) {
        if (onDone != null) refreshDone.add(onDone);
        if (!refreshing.compareAndSet(false, true)) {
            return;
        }
        setBusy(true);
        IO_EXEC.execute(() -> {
            try {
                String result = ProbeInspector.inspect(MainActivity.this);
                Log.i(TAG, result);
                JSONObject report = new JSONObject(result);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    lastReport = report;
                    composeUi.setModel(new DashboardModel(this, report, lastSe));
                    refreshSe();
                });
            } catch (Throwable e) {
                Log.e(TAG, "inspect failed", e);
            } finally {
                refreshing.set(false);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        setBusy(false);
                    }
                    List<Runnable> done = new ArrayList<>(refreshDone);
                    refreshDone.clear();
                    for (Runnable r : done) r.run();
                });
            }
        });
    }

    /**
     * Asks the LPA process for the SEs of the card. Not part of the report, because looking at a
     * new card takes a moment and the dashboard should not wait for it.
     */
    private void refreshSe() {
        IO_EXEC.execute(() -> {
            Bundle answer = EuiccInfoIpc.call(getApplicationContext(), LpaHooks.ARG_SE_STATUS);
            String setting = EuiccCardReader.isdrSePref();
            SeOptions se = answer != null
                    ? new SeOptions(answer.getInt(LpaHooks.KEY_SE_COUNT, IsdrAid.SES_UNKNOWN),
                            answer.getString(LpaHooks.KEY_SE_IN_USE, setting), setting)
                    : new SeOptions(IsdrAid.SES_UNKNOWN, setting, setting);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                lastSe = se;
                composeUi.setModel(new DashboardModel(this, lastReport, se));
            });
        });
    }

    public static String inspect(Context ctx) {
        return ProbeInspector.inspect(ctx);
    }

    public static void main(String[] args) throws Exception {
        ProbeInspector.main(args);
    }
}

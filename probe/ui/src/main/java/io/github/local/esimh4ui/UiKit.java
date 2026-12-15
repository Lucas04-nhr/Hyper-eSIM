// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

package io.github.local.esimh4ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Colors, window setup and the message dialog shared by the Compose pages and the activities that
 * have no page of their own. The dialog is a View, drawn in the Miuix style.
 */
public final class UiKit {
    private UiKit() {}

    public static int dp(Context ctx, float value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static float dpf(Context ctx, float value) {
        return value * ctx.getResources().getDisplayMetrics().density;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static void applyEdgeToEdge(Activity activity, Palette palette) {
        Window window = activity.getWindow();
        if (window == null) return;
        window.setDecorFitsSystemWindows(false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.setNavigationBarContrastEnforced(false);
        View decor = window.getDecorView();
        WindowInsetsController ctrl = decor != null ? decor.getWindowInsetsController() : null;
        if (ctrl != null) {
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            ctrl.setSystemBarsAppearance(palette.isNight ? 0 : mask, mask);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Palette
    // ---------------------------------------------------------------------------------------------

    /**
     * Color tokens: the HyperOS scheme, optionally tinted with Monet when dynamic color is on.
     */
    public static final class Palette {
        public final boolean isNight;
        public final int tileBg;
        public final int surfaceHigh;
        public final int primary;
        public final int onPrimary;
        public final int primaryContainer;
        public final int secondaryContainer;
        public final int onSecondaryContainer;
        public final int error;
        public final int errorContainer;
        public final int onErrorContainer;
        public final int onSurface;
        public final int onSurfaceVariant;
        public final int ripple;
        /** Green "working" colors for status cards (SukiSU-style red / green states). */
        public final int success;

        private Palette(Context ctx) {
            int nightFlags = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            this.isNight = (nightFlags == Configuration.UI_MODE_NIGHT_YES);
            int tileBase;

            if (!isNight) {
                tileBase = 0xFFF7F7F7;
                surfaceHigh = 0xFFFFFFFF;
                primary = sysColor(ctx, "system_primary_light", 0xFF3482FF);
                onPrimary = 0xFFFFFFFF;
                primaryContainer = sysColor(ctx, "system_primary_container_light", 0xFFE6F0FF);
                secondaryContainer = 0xFFF0F0F0;
                onSecondaryContainer = 0xFF000000;
                error = 0xFFE94634;
                errorContainer = 0xFFFDEDEB;
                onErrorContainer = 0xFFC33A2B;
                onSurface = 0xFF000000;
                onSurfaceVariant = 0xFF999999;
                ripple = 0x14000000;
                success = 0xFF2FB35A;
            } else {
                tileBase = 0xFF2D2D2D;
                surfaceHigh = 0xFF242424;
                primary = sysColor(ctx, "system_primary_dark", 0xFF277AF7);
                onPrimary = sysColor(ctx, "system_on_primary_dark", 0xFFFFFFFF);
                primaryContainer = sysColor(ctx, "system_primary_container_dark", 0xFF15233B);
                secondaryContainer = 0xFF333333;
                onSecondaryContainer = 0xFFE6E6E6;
                error = 0xFFF2584A;
                errorContainer = 0xFF3A1A17;
                onErrorContainer = 0xFFFF8A80;
                onSurface = 0xFFF2F2F2;
                onSurfaceVariant = 0xFF8C8C8C;
                ripple = 0x1AFFFFFF;
                success = 0xFF2A9D52;
            }

            if (ThemeConfig.hasBackground(ctx)) {
                int a = Math.round(Math.max(0.4f, Math.min(1f, ThemeConfig.cardAlpha / 100f)) * 255f);
                tileBg = withAlpha(tileBase, a);
            } else {
                tileBg = tileBase;
            }
        }

        public static Palette resolve(Context ctx) {
            return new Palette(ctx);
        }

        private static int sysColor(Context ctx, String name, int fallback) {
            if (Build.VERSION.SDK_INT < 34 || !ThemeConfig.dynamicColor) {
                return fallback;
            }
            try {
                Resources res = ctx.getResources();
                int id = res.getIdentifier(name, "color", "android");
                if (id != 0) {
                    return ctx.getColor(id);
                }
            } catch (Throwable ignored) {
            }
            return fallback;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Drawables
    // ---------------------------------------------------------------------------------------------

    private static GradientDrawable roundedRect(Context ctx, int fillColor, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dpf(ctx, radiusDp));
        gd.setColor(fillColor);
        return gd;
    }

    // ---------------------------------------------------------------------------------------------
    // Basic components
    // ---------------------------------------------------------------------------------------------

    private enum ButtonStyle {
        FILLED,
        TONAL
    }

    private static LinearLayout createActionButton(
            Context ctx, Palette p, ButtonStyle buttonStyle, String text, Runnable onClick) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER);
        box.setMinimumHeight(dp(ctx, 48));
        int hPad = dp(ctx, 16);
        int vPad = dp(ctx, 10);
        box.setPadding(hPad, vPad, hPad, vPad);

        boolean filled = buttonStyle == ButtonStyle.FILLED;
        int bgColor = filled ? p.primary : p.secondaryContainer;
        int fgColor = filled ? p.onPrimary : p.onSurface;
        int ripple = filled ? withAlpha(p.onPrimary, 0x26) : p.ripple;
        box.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),
                roundedRect(ctx, bgColor, 16f), roundedRect(ctx, Color.WHITE, 16f)));

        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(fgColor);
        tv.setMaxLines(1);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        box.addView(tv);

        box.setClickable(true);
        box.setFocusable(true);
        box.setOnClickListener(v -> {
            if (box.isEnabled()) {
                onClick.run();
            }
        });
        return box;
    }

    // ---------------------------------------------------------------------------------------------
    // Dialogs
    // ---------------------------------------------------------------------------------------------

    /** Creates the dialog frame and returns the dialog with its content root. */
    private static Dialog createDialog(Activity activity, Palette p, String title, LinearLayout[] outRoot) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 24);
        root.setPadding(pad, dp(activity, 26), pad, pad);
        root.setBackground(roundedRect(activity, p.surfaceHigh, 32f));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setGravity(Gravity.CENTER_HORIZONTAL);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvTitle.setTextColor(p.onSurface);
        root.addView(tvTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            int maxW = Math.min(screenW - dp(activity, 24), dp(activity, 420));
            w.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
            // Miuix dialogs sit at the bottom of the screen on phones.
            w.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            WindowManager.LayoutParams attrs = w.getAttributes();
            attrs.y = dp(activity, 12);
            w.setAttributes(attrs);
        }
        outRoot[0] = root;
        return dialog;
    }

    private static ScrollView createDialogScroll(Activity activity) {
        final int maxScrollHeight = Math.round(activity.getResources().getDisplayMetrics().heightPixels * 0.56f);
        ScrollView scroll = new ScrollView(activity) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxScrollHeight, MeasureSpec.AT_MOST));
            }
        };
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(activity, 14);
        slp.bottomMargin = dp(activity, 24);
        scroll.setLayoutParams(slp);
        return scroll;
    }

    /**
     * Message dialog with an optional secondary action: bottom-anchored, 32dp corners, centered
     * text, equal-width buttons.
     *
     * @return the visible dialog, or null when the activity is already finishing
     */
    public static Dialog showDialog(
            Activity activity, Palette p, String title, String message, boolean monospaceBody,
            String neutralText, Runnable onNeutral, String positiveText) {
        if (activity.isFinishing() || activity.isDestroyed()) return null;
        LinearLayout[] holder = new LinearLayout[1];
        Dialog dialog = createDialog(activity, p, title, holder);
        LinearLayout root = holder[0];

        ScrollView scroll = createDialogScroll(activity);
        TextView tvMsg = new TextView(activity);
        tvMsg.setText(message);
        tvMsg.setTextIsSelectable(true);
        if (monospaceBody) {
            int codePad = dp(activity, 12);
            tvMsg.setPadding(codePad, codePad, codePad, codePad);
            tvMsg.setBackground(roundedRect(activity, p.tileBg, 16f));
            tvMsg.setTypeface(Typeface.MONOSPACE);
            tvMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            tvMsg.setTextColor(p.onSurface);
        } else {
            tvMsg.setGravity(Gravity.CENTER_HORIZONTAL);
            tvMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            tvMsg.setLineSpacing(dpf(activity, 3f), 1.0f);
            tvMsg.setTextColor(p.onSurfaceVariant);
        }
        scroll.addView(tvMsg);
        root.addView(scroll);

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);

        if (neutralText != null && onNeutral != null) {
            LinearLayout btnNeutral = createActionButton(
                    activity, p, ButtonStyle.TONAL, neutralText, () -> {
                        onNeutral.run();
                        dialog.dismiss();
                    });
            LinearLayout.LayoutParams nlp =
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nlp.rightMargin = dp(activity, 12);
            btnNeutral.setLayoutParams(nlp);
            actions.addView(btnNeutral);
        }

        String pos = positiveText != null ? positiveText : activity.getString(R.string.ui_ok);
        LinearLayout btnPos = createActionButton(activity, p, ButtonStyle.FILLED, pos, dialog::dismiss);
        btnPos.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        actions.addView(btnPos);
        root.addView(actions);
        dialog.show();
        return dialog;
    }
}

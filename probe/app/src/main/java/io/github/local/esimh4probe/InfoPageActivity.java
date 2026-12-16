// Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
// Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

package io.github.local.esimh4probe;

import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import io.github.local.esimh4ui.ThemedActivity;
import io.github.local.esimh4ui.UiKit;
import java.util.ArrayList;
import java.util.List;

/**
 * A secondary page made of titled cards with label / value lines, notes and buttons. A subclass
 * supplies {@link #load}; pull down, or come back to the page, to read again. The page
 * itself is in {@code InfoPageScreen.kt}.
 */
public abstract class InfoPageActivity extends ThemedActivity {
    /** Reading is often instant; keep the pull indicator visible this long so the pull registers. */
    private static final long MIN_REFRESH_MS = 400L;

    /** One label / value line. */
    public static final class Line {
        final String label;
        final String value;
        /** Null for plain values; otherwise green (true) or red (false). */
        final Boolean ok;
        /** Monospace value (versions, IDs). */
        final boolean mono;
        /** Runs on the UI thread when the line is tapped; null for most lines. */
        Runnable onTap;
        /** What the tap does, for screen readers. */
        String tapLabel;

        Line(String label, String value, Boolean ok, boolean mono) {
            this.label = label;
            this.value = value;
            this.ok = ok;
            this.mono = mono;
        }
    }

    /** A button at the end of a card; {@link #onClick} runs on the UI thread. */
    public static final class Action {
        final String label;
        final Runnable onClick;
        /** Filled with the accent color. */
        final boolean primary;

        Action(String label, Runnable onClick, boolean primary) {
            this.label = label;
            this.onClick = onClick;
            this.primary = primary;
        }
    }

    /** A titled card: an optional note, then lines, then buttons. */
    public static final class Section {
        final String title;
        String note;
        /** Hidden gesture on the note text; null for most sections. Runs on the UI thread. */
        Runnable onNoteTap;
        final List<Line> lines = new ArrayList<>();
        final List<Action> actions = new ArrayList<>();

        Section(String title) {
            this.title = title;
        }

        Section note(String text) {
            note = text;
            return this;
        }

        Section onNoteTap(Runnable onTap) {
            onNoteTap = onTap;
            return this;
        }

        Section line(String label, String value, Boolean ok, boolean mono) {
            lines.add(new Line(label, value, ok, mono));
            return this;
        }

        /** A line that can be tapped, to show or hide a part of its value. */
        Section tappableLine(String label, String value, boolean mono, String tapLabel, Runnable onTap) {
            Line line = new Line(label, value, null, mono);
            line.tapLabel = tapLabel;
            line.onTap = onTap;
            lines.add(line);
            return this;
        }

        Section action(String label, Runnable onClick) {
            actions.add(new Action(label, onClick, false));
            return this;
        }

        /** A button filled with the accent color. */
        Section primaryAction(String label, Runnable onClick) {
            actions.add(new Action(label, onClick, true));
            return this;
        }
    }

    /** What the Compose page shows. */
    private final InfoPageState composeState = new InfoPageState();
    private boolean loading;
    private boolean loadAgain;

    abstract String pageTitle();

    /** Reads the page. Runs on a worker thread. */
    abstract List<Section> load();

    /** The theme colors, for the Compose page (the field is protected). */
    UiKit.Palette paletteColors() {
        return palette;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiKit.applyEdgeToEdge(this, palette);
        InfoPageScreen.setInfoPageContent(this, composeState);
        // onResume reads the values.
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isThemeRecreating()) refresh(false);
    }

    /** Reads the page again; {@code pulled} shows the pull-to-refresh indicator meanwhile. */
    void refresh(boolean pulled) {
        if (pulled) composeState.setRefreshing(true);
        if (loading) {
            loadAgain = true;
            return;
        }
        loading = true;
        long started = SystemClock.elapsedRealtime();
        new Thread(() -> {
            List<Section> sections = null;
            try {
                sections = load();
            } catch (Throwable t) {
                Log.w("EsimH4Probe", "could not read the page", t);
            }
            List<Section> result = sections;
            runOnUiThread(() -> {
                loading = false;
                if (isFinishing() || isDestroyed()) return;
                if (result != null) composeState.setSections(result);
                if (loadAgain) {
                    loadAgain = false;
                    refresh(false);
                    return;
                }
                long left = MIN_REFRESH_MS - (SystemClock.elapsedRealtime() - started);
                getWindow().getDecorView().postDelayed(() -> {
                    if (!loading) composeState.setRefreshing(false);
                }, Math.max(0L, left));
            });
        }, "EsimH4-InfoPage").start();
    }

    /** Replaces the cards without reading again. Call it on the UI thread. */
    void show(List<Section> sections) {
        composeState.setSections(sections);
    }

    /** Runs {@code work} off the UI thread, for the actions of a page. */
    static void runInBackground(Runnable work) {
        new Thread(work, "EsimH4-InfoAction").start();
    }

    void toast(int text) {
        Toast.makeText(getApplicationContext(), text, Toast.LENGTH_LONG).show();
    }
}

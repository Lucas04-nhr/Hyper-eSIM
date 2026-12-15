// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import java.io.File;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;

/** Shared release update policy for both About layouts. */
public final class UpdateChecker {
    private static final String API = "https://api.github.com/repos/";
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    static final AtomicBoolean DOWNLOADING = new AtomicBoolean();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private UpdateChecker() {}

    public static boolean isNightly(Context context) {
        return context.getSharedPreferences("updates", Context.MODE_PRIVATE).getBoolean("nightly", false);
    }

    public static void setNightly(Context context, boolean nightly) {
        context.getSharedPreferences("updates", Context.MODE_PRIVATE).edit().putBoolean("nightly", nightly).apply();
    }

    public static boolean checkAtStartup(Context context) {
        return context.getSharedPreferences("updates", Context.MODE_PRIVATE).getBoolean("startup", true);
    }

    public static void setCheckAtStartup(Context context, boolean enabled) {
        context.getSharedPreferences("updates", Context.MODE_PRIVATE).edit().putBoolean("startup", enabled).apply();
    }

    public static boolean autoInstall(Context context) {
        return context.getSharedPreferences("updates", Context.MODE_PRIVATE).getBoolean("auto_install", false);
    }

    public static void setAutoInstall(Context context, boolean enabled) {
        context.getSharedPreferences("updates", Context.MODE_PRIVATE).edit().putBoolean("auto_install", enabled).apply();
    }

    public static final class Manager {
        public final String name;
        public final String packageName;

        private Manager(String name, String packageName) {
            this.name = name;
            this.packageName = packageName;
        }
    }

    private static final Manager[] MANAGERS = {
            new Manager("KernelSU", "me.weishu.kernelsu"),
            new Manager("KernelSU Next", "com.rifsxd.ksunext"),
            new Manager("SukiSU Ultra", "com.sukisu.ultra"),
            new Manager("SukiSU Nova", "com.sukisu.nova"),
            new Manager("APatch", "me.bmax.apatch")
    };

    public static java.util.List<Manager> installedManagers(Context context) {
        java.util.List<Manager> result = new java.util.ArrayList<>();
        for (Manager manager : MANAGERS) {
            try {
                context.getPackageManager().getPackageInfo(manager.packageName, 0);
                result.add(manager);
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
                // Only offer known managers installed for this user.
            }
        }
        return result;
    }

    public static String selectedManager(Context context) {
        return context.getSharedPreferences("updates", Context.MODE_PRIVATE).getString("manager", "");
    }

    public static void setSelectedManager(Context context, String packageName) {
        context.getSharedPreferences("updates", Context.MODE_PRIVATE).edit().putString("manager", packageName).apply();
    }

    public static String managerLabel(Context context) {
        for (Manager manager : installedManagers(context)) {
            if (manager.packageName.equals(selectedManager(context))) return manager.name;
        }
        return context.getString(R.string.update_manager_select);
    }

    private static final AtomicBoolean STARTED = new AtomicBoolean();

    public static void checkOnLaunch(Activity activity) {
        if (checkAtStartup(activity) && STARTED.compareAndSet(false, true)) check(activity, true);
    }

    public static void check(Activity context) {
        check(context, false);
    }

    private static void check(Activity context, boolean silent) {
        Context app = context.getApplicationContext();
        if (!BUSY.compareAndSet(false, true)) {
            if (!silent) toast(app, app.getString(R.string.update_checking));
            return;
        }
        if (!silent) toast(app, app.getString(R.string.update_checking));
        boolean nightly = isNightly(app);
        new Thread(() -> {
            try {
                if (silent) clearUpdateCache(app);
                AboutInfo installed = AboutInfo.load(app);
                Download update = nightly ? nightly(installed) : stable(installed);
                if (update == null) {
                    if (!silent) toast(app, app.getString(R.string.update_current));
                } else {
                    java.util.List<Changelog.Section> changelog = changelog(app, update, installed, nightly);
                    MAIN.post(() -> {
                        if (!context.isFinishing() && !context.isDestroyed()
                                && (!silent || checkAtStartup(app)) && isNightly(app) == nightly) {
                            UpdatePrompt.show(context, app.getString(R.string.update_available, update.version),
                                    update.details, changelog, () -> download(context, update));
                        }
                    });
                }
            } catch (Exception e) {
                if (!silent) toast(app, app.getString(R.string.update_failed, e.getMessage()));
            } finally {
                BUSY.set(false);
            }
        }, "EsimH4-Updates").start();
    }

    /**
     * The notes to show for {@code update}, in the app's language where translated: those of the
     * offered release, or for a nightly what it adds to the installed build.
     * Empty when they cannot be read, which must not keep the user from updating.
     */
    private static java.util.List<Changelog.Section> changelog(
            Context app, Download update, AboutInfo installed, boolean nightly) {
        try {
            String file = app.getString(R.string.changelog_file);
            boolean isTranslation = !file.equals("CHANGELOG.md");
            String english = changelogFile(update.repository, update.ref, "CHANGELOG.md");
            String translated = isTranslation ? optionalChangelogFile(update.repository, update.ref, file) : null;
            if (!nightly) return Changelog.forRelease(english, translated, update.ref);
            return Changelog.sinceBuild(english, translated,
                    optionalChangelogFile(installed.repo, installed.commit, "CHANGELOG.md"),
                    isTranslation ? optionalChangelogFile(installed.repo, installed.commit, file) : null,
                    installed.versionName);
        } catch (Exception e) {
            android.util.Log.w("EsimH4-Updates", "Could not read the changelog", e);
            return java.util.Collections.emptyList();
        }
    }

    /** The same, but null for an unknown {@code ref} and when the file cannot be read. */
    private static String optionalChangelogFile(String repository, String ref, String file) {
        if (ref == null || ref.isEmpty()) return null;
        try {
            return changelogFile(repository, ref, file);
        } catch (IOException e) {
            android.util.Log.w("EsimH4-Updates", "Could not read " + file, e);
            return null;
        }
    }

    /** A changelog file as of a commit or tag; null when it does not exist there. */
    private static String changelogFile(String repository, String ref, String file) throws IOException {
        return fetch(API + repository + "/contents/" + file + "?ref=" + Uri.encode(ref),
                "application/vnd.github.raw+json", 5000, 5000);
    }

    private static Download stable(AboutInfo installed) throws Exception {
        JSONObject release = get(API + AboutInfo.PROJECT_REPO + "/releases/latest");
        if (release == null || release.optBoolean("draft") || release.optBoolean("prerelease")) return null;
        String tag = release.getString("tag_name");
        Download update = asset(release.getJSONArray("assets"));
        // A nightly of the same version has the same version name, so its build number decides.
        // Build numbers of forks and local builds (no commit) are not comparable.
        boolean laterBuild = update != null && installed.commit != null
                && AboutInfo.PROJECT_REPO.equals(installed.repo)
                && Versions.isLaterBuild(update.name, installed.versionName, installed.versionCode);
        if (!laterBuild && !Versions.isNewer(tag, installed.versionName, installed.versionCode)) return null;
        if (update == null) throw new IOException("No compatible release asset in " + AboutInfo.PROJECT_REPO);
        update.version = Versions.label(tag);
        update.repository = AboutInfo.PROJECT_REPO;
        update.ref = tag;
        update.details = release.getString("html_url");
        return update;
    }

    static File updateCache(Context app) throws IOException {
        File cache = app.getExternalCacheDir();
        if (cache == null) throw new IOException("External cache unavailable");
        return new File(cache, "updates");
    }

    private static void clearUpdateCache(Context app) {
        // Share the download guard so startup cleanup cannot remove an active download.
        if (!DOWNLOADING.compareAndSet(false, true)) return;
        try {
            File[] files = updateCache(app).listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile() && !file.delete()) {
                        android.util.Log.w("EsimH4-Updates", "Could not delete cached update: " + file.getName());
                    }
                }
            }
        } catch (IOException e) {
            android.util.Log.w("EsimH4-Updates", "Could not clean update cache", e);
        } finally {
            DOWNLOADING.set(false);
        }
    }

    /** Starts the download and returns its progress, or null when it could not start; a message says why. */
    private static UpdateProgress download(Activity activity, Download update) {
        Context app = activity.getApplicationContext();
        if (autoInstall(app) && !app.getSystemService(android.app.NotificationManager.class).areNotificationsEnabled()) {
            activity.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 4101);
            toast(app, app.getString(R.string.update_notification_required));
            return null;
        }
        if (!autoInstall(app)) {
            try {
                android.app.DownloadManager manager = app.getSystemService(android.app.DownloadManager.class);
                if (manager == null) throw new IOException("Download Manager unavailable");
                long id = manager.enqueue(new android.app.DownloadManager.Request(Uri.parse(update.url))
                        .setTitle(update.name)
                        .setMimeType("application/zip")
                        .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, update.name));
                return new UpdateProgress(id);
            } catch (Exception e) {
                toast(app, app.getString(R.string.update_failed, e.getMessage()));
                return null;
            }
        }
        String managerPackage = selectedManager(app);
        if (installedManagers(app).stream()
                .noneMatch(manager -> manager.packageName.equals(managerPackage))) {
            toast(app, app.getString(R.string.update_manager_select));
            return null;
        }
        if (!DOWNLOADING.compareAndSet(false, true)) {
            UpdateProgress running = UpdateProgress.getCurrent();
            if (running == null) toast(app, app.getString(R.string.update_download_started));
            return running;
        }
        UpdateProgress progress = new UpdateProgress(-1);
        UpdateProgress.setCurrent(progress);
        try {
            app.startForegroundService(new Intent(app, UpdateDownloadService.class)
                    .putExtra("url", update.url).putExtra("name", update.name)
                    .putExtra("sha256", update.sha256).putExtra("manager", managerPackage));
            return progress;
        } catch (Exception e) {
            UpdateProgress.setCurrent(null);
            DOWNLOADING.set(false);
            toast(app, app.getString(R.string.update_failed, e.getMessage()));
            return null;
        }
    }

    /** Stops a running update download of {@link UpdateDownloadService}. Call while the app is visible. */
    static void cancelDownload(Context context) {
        if (!DOWNLOADING.get()) return;
        context.startService(new Intent(context, UpdateDownloadService.class).setAction("cancel"));
    }

    /** Stops the download that the update dialog shows. */
    static void cancel(Context context, UpdateProgress progress) {
        if (progress.getDownloadId() < 0) {
            cancelDownload(context);
            return;
        }
        context.getSystemService(android.app.DownloadManager.class).remove(progress.getDownloadId());
        toast(context.getApplicationContext(), context.getString(R.string.update_cancelled));
    }

    static Intent installIntent(Context app, File file, String managerPackage) {
        Uri uri = FileProvider.getUriForFile(app, app.getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/zip")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.setClipData(ClipData.newRawUri("Update", uri));
        intent.setPackage(managerPackage);
        return intent;
    }

    /** The newest build, nightly or stable: both take their numbers from the same sequence. */
    private static Download nightly(AboutInfo installed) throws Exception {
        // Build numbers are only comparable within the repository this build came from.
        String repository = installed.repo;
        for (int page = 1; page <= 5; page++) {
            JSONObject response = get(API + repository + "/actions/artifacts?per_page=100&page=" + page);
            if (response == null) throw new IOException("Nightly artifacts unavailable");
            JSONArray items = response.getJSONArray("artifacts");
            // Newest first, but a rebuild of an older commit keeps its lower number.
            JSONObject newest = null;
            Versions.Build newestBuild = null;
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                Versions.Build build = Versions.parseBuild(item.getString("name"));
                if (build == null || item.optBoolean("expired")) continue;
                if (newestBuild == null || build.code > newestBuild.code) {
                    newest = item;
                    newestBuild = build;
                }
            }
            if (newest != null) {
                if (newestBuild.code <= installed.versionCode) return null;
                Download update = new Download(newest.getString("name"), "https://nightly.link/"
                        + repository + "/actions/artifacts/" + newest.getLong("id") + ".zip");
                update.sha256 = newest.optString("digest", "");
                update.version = newestBuild.label();
                JSONObject run = newest.getJSONObject("workflow_run");
                update.details = "https://github.com/" + repository + "/actions/runs/" + run.getLong("id");
                update.repository = repository;
                update.ref = run.getString("head_sha");
                return update;
            }
            if (items.length() < 100) break;
        }
        // An empty search is not evidence that the installed build is current.
        throw new IOException("No downloadable nightly found in recent artifacts");
    }

    private static Download asset(JSONArray assets) throws Exception {
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            String name = asset.getString("name");
            String url = asset.getString("browser_download_url");
            if (name.startsWith("XiaomiEsimLPA-HyperOS4-") && name.endsWith(".zip")) {
                Download update = new Download(name, url);
                update.sha256 = asset.optString("digest", "");
                return update;
            }
        }
        return null;
    }

    private static JSONObject get(String url) throws Exception {
        String body = fetch(url, "application/vnd.github+json", 15000, 20000);
        return body == null ? null : new JSONObject(body);
    }

    /** The response body, or null for 404. */
    private static String fetch(String url, String accept, int connectTimeout, int readTimeout)
            throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(connectTimeout);
        connection.setReadTimeout(readTimeout);
        connection.setRequestProperty("Accept", accept);
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        connection.setRequestProperty("User-Agent", "Hyper-eSIM-UpdateChecker");
        try {
            int status = connection.getResponseCode();
            // GitHub returns 404 when a repository has no published stable release.
            if (status == 404) return null;
            if (status != 200) throw new IOException("GitHub HTTP " + status
                    + ((status == 403 || status == 429) ? " (rate limit or access denied)" : ""));
            try (InputStream in = connection.getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static void toast(Context context, String text) {
        MAIN.post(() -> Toast.makeText(context, text, Toast.LENGTH_LONG).show());
    }

    private static final class Download {
        final String name;
        final String url;
        String version;
        String details;
        /** Where to read the changelog: the repository, and the release tag or nightly commit. */
        String repository;
        String ref;
        String sha256;
        Download(String name, String url) throws IOException {
            if (!url.startsWith("https://") || !name.matches("[A-Za-z0-9._+() -]+")) {
                throw new IOException("Unsafe download URL or filename");
            }
            this.name = name;
            this.url = url;
        }
    }
}

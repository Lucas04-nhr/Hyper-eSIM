// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import android.content.Context;
import android.util.Log;
import com.mikepenz.aboutlibraries.Libs;
import com.mikepenz.aboutlibraries.entity.Library;
import com.mikepenz.aboutlibraries.entity.License;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * What the open source licenses page lists: this project, the project it is based on, source code
 * taken from other projects, and the libraries packed into the app. The license texts and the
 * notice are copied from the repository root into {@code assets/licenses} at build time.
 * The AboutLibraries Gradle plugin writes the library list with their licenses into
 * {@code res/raw/aboutlibraries.json} at build time.
 */
final class LicenseData {
    private static final String TAG = "EsimH4Licenses";
    private static final String ASSET_DIR = "licenses/";

    /** One row of the page. */
    static final class Entry {
        String title;
        /** "1.13.0, Apache-2.0": version (when known) and license names */
        String summary;
        /** License names, comma separated. */
        String licenses;
        /** This project and the original one: full license text, or null when the build has none. */
        String text;
        /** The project's or library's web page. */
        String url;
    }

    Entry project;
    /** The project this one is based on; its license asks for this notice. */
    Entry original;
    /** Projects whose source code was adapted, see NOTICE. */
    final List<Entry> sources = new ArrayList<>();
    final List<Entry> libraries = new ArrayList<>();

    /** Reads and parses the generated list; call it off the main thread. */
    static LicenseData load(Context ctx) {
        LicenseData data = new LicenseData();
        Libs libs = null;
        try (InputStream in = ctx.getResources().openRawResource(R.raw.aboutlibraries)) {
            libs = new Libs.Builder().withJson(new String(in.readAllBytes(), StandardCharsets.UTF_8)).build();
        } catch (Throwable e) {
            Log.w(TAG, "Could not read the library list", e);
        }

        String notice = readText(ctx, "NOTICE");
        String gpl = readText(ctx, "LICENSE");
        data.project = entry(ctx.getString(R.string.app_name), ctx.getString(R.string.about_license_value),
                "Copyright (C) 2026 Lucas04-nhr", "https://github.com/" + AboutInfo.PROJECT_REPO);
        if (notice != null && gpl != null) data.project.text = notice + "\n\n" + gpl;
        data.original = entry("HyperOS4-ESTKme-eSIM-LPA", "Apache-2.0",
                "Copyright 2026 jabe1122", "https://github.com/jabe1122/HyperOS4-ESTKme-eSIM-LPA");
        String apache = readText(ctx, "LICENSE-APACHE");
        if (apache != null) {
            data.original.text = data.original.title + "\nCopyright 2026 jabe1122\n"
                    + ctx.getString(R.string.licenses_original_note) + "\n\n" + apache;
        }
        data.sources.add(entry("InstallerX Revived", "GPL-3.0-only",
                "Copyright (C) 2025-2026 InstallerX Revived contributors",
                "https://github.com/wxxsfxyzm/InstallerX-Revived"));
        data.sources.add(entry("KernelSU", "GPL-3.0-only",
                "Copyright (C) KernelSU contributors", "https://github.com/tiann/KernelSU"));
        data.sources.add(entry("HyperIsland", "GPL-3.0-only",
                "Copyright (C) 2026 1812z and HyperIsland contributors", "https://github.com/1812z/HyperIsland"));
        data.sources.add(entry("Miuix", "Apache-2.0",
                "Copyright 2026 compose-miuix-ui contributors", "https://github.com/compose-miuix-ui/miuix"));
        data.sources.add(entry("AndroidLiquidGlass", "Apache-2.0",
                "Kyant0", "https://github.com/Kyant0/AndroidLiquidGlass"));
        if (libs == null) return data;

        for (Library lib : libs.getLibraries()) {
            Entry entry = new Entry();
            entry.title = lib.getName();
            StringBuilder names = new StringBuilder();
            String licenseUrl = null;
            for (License license : lib.getLicenses()) {
                if (names.length() > 0) names.append(", ");
                names.append(notEmpty(license.getSpdxId()) ? license.getSpdxId() : license.getName());
                if (licenseUrl == null && notEmpty(license.getUrl())) licenseUrl = license.getUrl();
            }
            entry.licenses = names.toString();
            String version = lib.getArtifactVersion();
            entry.summary = notEmpty(version)
                    ? (entry.licenses.isEmpty() ? version : version + ", " + entry.licenses)
                    : entry.licenses;
            // The library's page; its source repository or license page when it has none
            if (notEmpty(lib.getWebsite())) {
                entry.url = lib.getWebsite();
            } else if (lib.getScm() != null && notEmpty(lib.getScm().getUrl())) {
                entry.url = lib.getScm().getUrl();
            } else {
                entry.url = licenseUrl;
            }
            data.libraries.add(entry);
        }
        return data;
    }

    private static Entry entry(String title, String licenses, String copyright, String url) {
        Entry entry = new Entry();
        entry.title = title;
        entry.licenses = licenses;
        entry.summary = licenses + "\n" + copyright;
        entry.url = url;
        return entry;
    }

    /** A text from the repository root, or null when the build did not include it. */
    private static String readText(Context ctx, String name) {
        try (InputStream in = ctx.getAssets().open(ASSET_DIR + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Throwable e) {
            Log.w(TAG, "Could not read " + name, e);
            return null;
        }
    }

    private static boolean notEmpty(String s) {
        return s != null && !s.isBlank();
    }
}

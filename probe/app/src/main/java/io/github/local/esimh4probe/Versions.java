// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import java.math.BigInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Version rules of the update check. A nightly comes before the stable version of the same name:
 * 1.1.0-nightly < 1.1.0-stable < 1.2.0-nightly < 1.2.0-stable. Nightlies of one version differ in their build number.
 * Local builds end in "-debug" and count as nightlies here, but a published build with the same number replaces them.
 * A version without a suffix, such as a release tag, is a stable one.
 * No Android imports, so the JVM unit tests cover it.
 */
final class Versions {
    private static final Pattern VERSION =
            Pattern.compile("^[vV]?(\\d+(?:\\.\\d+)*)(-nightly|-stable|-debug)?(?:\\+[A-Za-z0-9.-]+)?$");
    /** Release tags of the form "601-v0.6.1", with the version code in front. */
    private static final Pattern CODED_TAG = Pattern.compile("^(\\d+)-[vV]?(\\d+(?:\\.\\d+)*)$");
    /** At most 7 digits: older builds used the date (20261127) instead of a build number. */
    private static final Pattern BUILD =
            Pattern.compile("^XiaomiEsimLPA-HyperOS4-v(.+-(?:nightly|stable))\\.(\\d{1,7})\\.zip$");

    /** A nightly or stable module file; the build number in its name is the APK's version code. */
    static final class Build {
        final String version;
        final long code;

        private Build(String version, long code) {
            this.version = version;
            this.code = code;
        }

        String label() {
            return version + "(" + code + ")";
        }
    }

    private Versions() {}

    /** Null for anything else, such as debug or APK artifacts. */
    static Build parseBuild(String fileName) {
        Matcher match = BUILD.matcher(fileName);
        if (!match.matches()) return null;
        return new Build(match.group(1), Long.parseLong(match.group(2)));
    }

    /** "0.6.1(601)" for a coded tag, otherwise the tag itself. */
    static String label(String tag) {
        Matcher coded = CODED_TAG.matcher(tag);
        return coded.matches() ? coded.group(2) + "(" + coded.group(1) + ")" : tag;
    }

    /** "0.6.1" for "v0.6.1", "0.6.1-nightly" or "601-v0.6.1"; null when the tag is not a version. */
    static String name(String tag) {
        Matcher coded = CODED_TAG.matcher(tag);
        if (coded.matches()) return coded.group(2);
        Matcher version = VERSION.matcher(tag);
        return version.matches() ? version.group(1) : null;
    }

    /** Whether the release {@code tag} is newer than the installed build. */
    static boolean isNewer(String tag, String installedName, long installedCode) {
        Matcher coded = CODED_TAG.matcher(tag);
        if (coded.matches()) {
            BigInteger code = new BigInteger(coded.group(1));
            int comparison = code.compareTo(BigInteger.valueOf(installedCode));
            return comparison > 0 || comparison == 0 && isLocal(installedName);
        }
        Matcher candidate = VERSION.matcher(tag);
        Matcher current = VERSION.matcher(installedName);
        if (!candidate.matches() || !current.matches()) {
            throw new IllegalArgumentException("Unrecognized release version: " + tag);
        }
        String[] next = candidate.group(1).split("\\.");
        String[] previous = current.group(1).split("\\.");
        for (int i = 0; i < Math.max(next.length, previous.length); i++) {
            BigInteger a = i < next.length ? new BigInteger(next[i]) : BigInteger.ZERO;
            BigInteger b = i < previous.length ? new BigInteger(previous[i]) : BigInteger.ZERO;
            int comparison = a.compareTo(b);
            if (comparison != 0) return comparison > 0;
        }
        // The same numbers: only a stable version is newer, and only than its nightlies
        return isStable(candidate.group(2)) && !isStable(current.group(2));
    }

    /**
     * Whether the published build number {@code code} is newer than the installed build. A local build takes
     * the number that CI would use next, so the published build with that number is newer than it.
     */
    static boolean isNewerBuild(long code, String installedName, long installedCode) {
        return code > installedCode || code == installedCode && isLocal(installedName);
    }

    private static boolean isLocal(String versionName) {
        Matcher version = VERSION.matcher(versionName);
        return version.matches() && "-debug".equals(version.group(2));
    }

    private static boolean isStable(String suffix) {
        return suffix == null || "-stable".equals(suffix);
    }
}

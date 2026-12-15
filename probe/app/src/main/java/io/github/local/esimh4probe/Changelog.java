// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Picks the notes for the update dialog out of CHANGELOG.md and its translation. The English file
 * decides which versions exist; a version without a translation is shown in English.
 * No Android imports, so the JVM unit tests cover it.
 */
public final class Changelog {
    private static final Pattern HEADING = Pattern.compile("^##\\s+(\\S+).*$");
    private static final Pattern BULLET = Pattern.compile("^(\\s*)[-*]\\s+");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\([^)]+\\)");

    /** The notes of one version, as plain text. */
    public static final class Section {
        public final String version;
        public final String text;

        private Section(String version, String text) {
            this.version = version;
            this.text = text;
        }
    }

    private Changelog() {}

    /** The section of the release {@code tag}; empty when the changelog has none. */
    static List<Section> forRelease(String english, String translated, String tag) {
        String wanted = Versions.name(tag);
        List<Section> result = new ArrayList<>();
        for (Section section : sections(english, translated)) {
            if (section.version.equals(wanted)) result.add(section);
        }
        return result;
    }

    /** The sections of all versions newer than the installed one, in the order of the file. */
    static List<Section> newerThan(String english, String translated, String installedName) {
        List<Section> result = new ArrayList<>();
        for (Section section : sections(english, translated)) {
            // Skips headings that are not versions
            if (Versions.name(section.version) != null
                    && Versions.isNewer(section.version, installedName, 0)) {
                result.add(section);
            }
        }
        return result;
    }

    private static List<Section> sections(String english, String translated) {
        Map<String, String> translations = parse(translated);
        List<Section> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : parse(english).entrySet()) {
            String text = translations.getOrDefault(entry.getKey(), "");
            if (text.isEmpty()) text = entry.getValue();
            if (!text.isEmpty()) result.add(new Section(entry.getKey(), text));
        }
        return result;
    }

    /** Version to plain text, in the order of the file. */
    private static Map<String, String> parse(String markdown) {
        Map<String, String> result = new LinkedHashMap<>();
        if (markdown == null) return result;
        String version = null;
        for (String line : markdown.split("\\r?\\n")) {
            Matcher heading = HEADING.matcher(line);
            if (heading.matches()) {
                version = heading.group(1);
                result.put(version, "");
            } else if (version != null && !line.trim().isEmpty()) {
                String before = result.get(version);
                result.put(version, before.isEmpty() ? plain(line) : before + "\n" + plain(line));
            }
        }
        return result;
    }

    /** Removes the Markdown that the changelog uses: list markers, subheadings, links, bold and code. */
    private static String plain(String line) {
        String text = BULLET.matcher(line).replaceFirst("$1• ");
        text = text.replaceFirst("^#{3,}\\s+", "");
        text = LINK.matcher(text).replaceAll("$1");
        return text.replace("**", "").replace("`", "");
    }
}

// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    /**
     * What a nightly adds to the installed build. Nightlies of one version share its section, which
     * grows with them, so the installed version counts too and the entries that the changelog of
     * the installed build ({@code installedEnglish} and its translation; null when unknown) has
     * already are left out. Whole sections when that leaves nothing.
     */
    static List<Section> sinceBuild(String english, String translated,
            String installedEnglish, String installedTranslated, String installedName) {
        Map<String, String> newEnglish = without(parse(english), installedEnglish);
        Map<String, String> newTranslated = without(parse(translated), installedTranslated);
        List<Section> added = sinceVersion(sections(newEnglish, newTranslated), installedName);
        return added.isEmpty() ? sinceVersion(sections(english, translated), installedName) : added;
    }

    /** The sections of the installed version and of newer ones, in the order of the file. */
    private static List<Section> sinceVersion(List<Section> sections, String installedName) {
        List<Section> result = new ArrayList<>();
        for (Section section : sections) {
            // Skips headings that are not versions
            if (Versions.name(section.version) != null
                    && !Versions.isNewer(installedName, section.version, 0)) {
                result.add(section);
            }
        }
        return result;
    }

    /** {@code changelog} without the lines that {@code oldMarkdown} has under any version. */
    private static Map<String, String> without(Map<String, String> changelog, String oldMarkdown) {
        Set<String> known = new HashSet<>();
        for (String text : parse(oldMarkdown).values()) known.addAll(Arrays.asList(text.split("\n")));
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : changelog.entrySet()) {
            List<String> lines = new ArrayList<>(Arrays.asList(entry.getValue().split("\n")));
            lines.removeAll(known);
            result.put(entry.getKey(), String.join("\n", lines));
        }
        return result;
    }

    private static List<Section> sections(String english, String translated) {
        return sections(parse(english), parse(translated));
    }

    private static List<Section> sections(Map<String, String> english, Map<String, String> translations) {
        List<Section> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : english.entrySet()) {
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

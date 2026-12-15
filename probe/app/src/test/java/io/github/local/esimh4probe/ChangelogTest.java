// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class ChangelogTest {
    private static final String ENGLISH = "# Changelog\n\nIntro.\n\n"
            + "## Unreleased\n\n- Not a version\n\n"
            + "## 1.0.10\n\n- Fixed `CODE` in [the docs](https://example.com)\n- **Second** entry\n\n"
            + "## 1.0.9\n\n- Nine\n\n"
            + "## 1.0.2\n\nFirst release.\n\n- Two\n";
    private static final String CHINESE = "# 更新日志\r\n\r\n## 1.0.10\r\n\r\n- 十\r\n\r\n## 1.0.9\r\n";

    @Test
    public void releaseShowsOnlyItsOwnSection() {
        List<Changelog.Section> sections = Changelog.forRelease(ENGLISH, null, "v1.0.2");
        assertEquals(1, sections.size());
        assertEquals("1.0.2", sections.get(0).version);
        assertEquals("First release.\n• Two", sections.get(0).text);
        assertEquals("1.0.9", Changelog.forRelease(ENGLISH, null, "1009-v1.0.9").get(0).version);
        assertTrue(Changelog.forRelease(ENGLISH, null, "v1.0.1").isEmpty());
    }

    @Test
    public void nightlyShowsAllNewerSections() {
        List<Changelog.Section> sections = Changelog.newerThan(ENGLISH, null, "1.0.2");
        assertEquals(2, sections.size());
        assertEquals("1.0.10", sections.get(0).version);
        assertEquals("1.0.9", sections.get(1).version);
        assertTrue(Changelog.newerThan(ENGLISH, null, "1.0.10").isEmpty());
    }

    @Test
    public void removesMarkdown() {
        assertEquals("• Fixed CODE in the docs\n• Second entry",
                Changelog.forRelease(ENGLISH, null, "v1.0.10").get(0).text);
    }

    @Test
    public void missingTranslationsFallBackToEnglish() {
        List<Changelog.Section> sections = Changelog.newerThan(ENGLISH, CHINESE, "1.0.1");
        assertEquals("• 十", sections.get(0).text);
        assertEquals("• Nine", sections.get(1).text);
        assertEquals("First release.\n• Two", sections.get(2).text);
    }

    @Test
    public void missingChangelogIsEmpty() {
        assertTrue(Changelog.forRelease(null, CHINESE, "v1.0.10").isEmpty());
    }
}

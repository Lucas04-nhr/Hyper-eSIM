// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AgreementCodeTest {
    @Test
    public void alwaysHasSixAsciiDigits() {
        for (int i = 0; i < 1000; i++) {
            String code = AgreementCode.random();
            assertTrue(code, code.matches("[0-9]{6}"));
        }
    }

    @Test
    public void acceptsOnlyTheExactCode() {
        assertTrue(AgreementCode.matches("012345", "012345"));
        assertFalse(AgreementCode.matches("012345", "12345"));
        assertFalse(AgreementCode.matches("012345", "012346"));
        assertFalse(AgreementCode.matches("012345", "0123456"));
    }

    @Test
    public void rejectsMissingValues() {
        assertFalse(AgreementCode.matches(null, "012345"));
        assertFalse(AgreementCode.matches("012345", null));
        assertFalse(AgreementCode.matches("", ""));
    }
}

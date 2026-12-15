// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class EstkInfoTest {
    /** Answers the read commands 0 to 4 and refuses any other command. */
    private static Apdu.Transceiver card(String... answers) {
        return command -> {
            String hex = Apdu.toHexUpper(command);
            if (!hex.matches("00000[0-4]0000")) throw new AssertionError("Unexpected command " + hex);
            return Apdu.fromHex(answers[command[2]]);
        };
    }

    @Test
    public void readsAllValues() {
        // "SN01", "T1.0", "F2.3" with NUL padding, "MAX" and a language code
        EstkInfo info = EstkInfo.read(card("534E30319000", "54312E309000", "46322E3300009000", "4D41589000", "01029000"));
        assertEquals("SN01", info.serial);
        assertEquals("T1.0", info.bootloader);
        assertEquals("F2.3", info.firmware);
        assertEquals("MAX", info.sku);
        assertEquals("0102", info.language);
    }

    @Test
    public void repeatsTheCommandWithTheLengthTheCardAsksFor() {
        EstkInfo info = EstkInfo.read(command -> {
            if (command[2] != 3) return Apdu.fromHex("6A86");
            return Apdu.fromHex(command[4] == 3 ? "4D41589000" : "6C03");
        });
        assertEquals("MAX", info.sku);
        assertNull(info.serial);
    }

    @Test
    public void valuesAreOptional() {
        EstkInfo info = EstkInfo.read(card("6A86", "9000", "00009000", "4D41589000", "6D00"));
        assertEquals("MAX", info.sku);
        assertNull(info.serial);
        assertNull(info.bootloader);
        assertNull(info.firmware);
        assertNull(info.language);
    }

    @Test
    public void nothingReportedIsNull() {
        assertNull(EstkInfo.read(card("6D00", "6D00", "6D00", "6D00", "6D00")));
        assertNull(EstkInfo.read(command -> {
            throw new IllegalStateException("closed");
        }));
    }
}

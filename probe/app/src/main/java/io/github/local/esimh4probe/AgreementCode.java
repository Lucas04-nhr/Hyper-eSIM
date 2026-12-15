// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4probe;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * The six-digit code shown inside the legal and privacy statement on first launch. Users type it
 * to agree, which shows that they went through the text.
 */
final class AgreementCode {
    static final int LENGTH = 6;

    private AgreementCode() {}

    static String random() {
        return String.format(Locale.ROOT, "%06d", new SecureRandom().nextInt(1_000_000));
    }

    static boolean matches(String code, CharSequence input) {
        return code != null && input != null && code.length() == LENGTH && code.contentEquals(input);
    }
}

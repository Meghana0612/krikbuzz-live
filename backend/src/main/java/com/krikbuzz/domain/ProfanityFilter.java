package com.krikbuzz.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/** First line of moderation. Works with no API key; the LLM check catches subtler abuse. */
public final class ProfanityFilter {
    private static final Pattern BLOCKED = Pattern.compile("\\b(f+u+c+k+\\w*|s+h+i+t+|b+i+t+c+h+\\w*|a+s+s+h+o+l+e+\\w*|"
            + "bastard\\w*|cunt\\w*|slut\\w*|whore\\w*|idiot\\w*|moron\\w*|chutiy\\w*|madarchod\\w*|behenchod\\w*|bhosdi\\w*|"
            + "gandu\\w*|harami\\w*|kill yourself|kys)\\b");

    private ProfanityFilter() {}

    public static boolean isAbusive(String text) {
        String t = text.toLowerCase(Locale.ROOT).replace('0', 'o').replace('1', 'i').replace('3', 'e')
                .replace('4', 'a').replace('5', 's').replace('@', 'a').replace('$', 's');
        return BLOCKED.matcher(t).find();
    }
}

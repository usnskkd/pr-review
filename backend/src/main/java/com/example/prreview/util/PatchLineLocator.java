package com.example.prreview.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PatchLineLocator {

    private static final Pattern HUNK_PATTERN = Pattern.compile("@@ -\\d+(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@.*");

    private PatchLineLocator() {
    }

    public static Integer findFirstAddedLine(String patch, String... keywords) {
        if (patch == null || patch.isBlank()) {
            return null;
        }
        int newLine = 0;
        for (String rawLine : patch.split("\\R")) {
            Matcher matcher = HUNK_PATTERN.matcher(rawLine);
            if (matcher.matches()) {
                newLine = Integer.parseInt(matcher.group(1));
                continue;
            }

            if (rawLine.startsWith("+") && !rawLine.startsWith("+++")) {
                String lower = rawLine.toLowerCase();
                for (String keyword : keywords) {
                    if (lower.contains(keyword.toLowerCase())) {
                        return newLine;
                    }
                }
                newLine++;
            } else if (!rawLine.startsWith("-")) {
                newLine++;
            }
        }
        return null;
    }
}

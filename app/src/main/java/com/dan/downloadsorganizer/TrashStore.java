package com.dan.downloadsorganizer;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Serializes deleted-file records for SharedPreferences. */
public final class TrashStore {

    private TrashStore() {
    }

    public static String serialize(List<TrashEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (TrashEntry entry : entries) {
            sb.append(enc(entry.originalPath)).append('\t')
                    .append(enc(entry.trashPath)).append('\t')
                    .append(entry.deletedAt).append('\n');
        }
        return sb.toString();
    }

    public static List<TrashEntry> parse(String data) {
        List<TrashEntry> entries = new ArrayList<>();
        if (data == null || data.isEmpty()) {
            return entries;
        }
        for (String line : data.split("\n")) {
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            if (parts.length != 3) {
                return new ArrayList<>();
            }
            try {
                entries.add(new TrashEntry(
                        dec(parts[0]),
                        dec(parts[1]),
                        Long.parseLong(parts[2])));
            } catch (IllegalArgumentException e) {
                return new ArrayList<>();
            }
        }
        return entries;
    }

    private static String enc(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String dec(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }
}

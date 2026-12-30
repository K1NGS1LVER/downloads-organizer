package com.dan.downloadsorganizer;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Serializes the last run's moves for Undo persistence. */
public final class RunStore {

    private RunStore() {
    }

    public static String serialize(List<OrganizerEngine.Move> moves) {
        if (moves == null || moves.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (OrganizerEngine.Move move : moves) {
            sb.append(enc(move.filename)).append('\t')
                    .append(enc(move.sourcePath)).append('\t')
                    .append(enc(move.destPath)).append('\t')
                    .append(enc(move.category)).append('\n');
        }
        return sb.toString();
    }

    public static List<OrganizerEngine.Move> parse(String data) {
        List<OrganizerEngine.Move> moves = new ArrayList<>();
        if (data == null || data.isEmpty()) {
            return moves;
        }
        String[] lines = data.split("\n");
        for (String line : lines) {
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            if (parts.length != 4) {
                return new ArrayList<>();
            }
            try {
                moves.add(new OrganizerEngine.Move(
                        dec(parts[0]), dec(parts[1]), dec(parts[2]), dec(parts[3])));
            } catch (IllegalArgumentException e) {
                return new ArrayList<>();
            }
        }
        return moves;
    }

    private static String enc(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String dec(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }
}

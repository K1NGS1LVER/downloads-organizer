package com.dan.downloadsorganizer;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pure Java port of Things/scripts/organize.sh so it can run inside the app.
 */
public final class OrganizerEngine {

    public static final String CAT_AUDIO = "Audio staging";
    public static final String CAT_VIDEO = "Video staging";
    public static final String CAT_WALLPAPERS = "Wallpapers";
    public static final String CAT_BOOKS = "Books";
    public static final String CAT_MANGAS = "Mangas";
    public static final String CAT_ROMS = "Gba ROMs";
    public static final String CAT_AUDIO_EQ = "Audio_EQ";
    public static final String CAT_CERTS = "Certificates";
    public static final String CAT_ENCFS = "EncFS_Staging";
    public static final String CAT_USEFUL = "Useful";

    public static final String[] CATEGORY_ORDER = {
            CAT_AUDIO, CAT_VIDEO, CAT_WALLPAPERS, CAT_BOOKS, CAT_MANGAS,
            CAT_ROMS, CAT_AUDIO_EQ, CAT_CERTS, CAT_ENCFS, CAT_USEFUL
    };

    private static final Map<String, String> FOLDER_BY_CATEGORY = new LinkedHashMap<>();

    static {
        FOLDER_BY_CATEGORY.put(CAT_AUDIO, "Audio staging ");
        FOLDER_BY_CATEGORY.put(CAT_VIDEO, "Video staging ");
        FOLDER_BY_CATEGORY.put(CAT_WALLPAPERS, "Wallpapers");
        FOLDER_BY_CATEGORY.put(CAT_BOOKS, "Books");
        FOLDER_BY_CATEGORY.put(CAT_MANGAS, "Mangas");
        FOLDER_BY_CATEGORY.put(CAT_ROMS, "Gba ROMs");
        FOLDER_BY_CATEGORY.put(CAT_AUDIO_EQ, "Audio_EQ");
        FOLDER_BY_CATEGORY.put(CAT_CERTS, "Certificates");
        FOLDER_BY_CATEGORY.put(CAT_ENCFS, "EncFS_Staging");
        FOLDER_BY_CATEGORY.put(CAT_USEFUL, "Useful");
    }

    private static final String[] IGNORED_SUFFIXES = {
            ".crdownload", ".tmp", ".temp", ".part", ".partial", ".aria2",
            ".download", ".incomplete", ".tempdragfile", ".opdownload",
            ".filepart", ".xltd", ".!qb", ".bc!", ".downloading"
    };

    private static final Pattern EXT_EQ = Pattern.compile("^(?:eq|eqf|feq|peq|geq|v4a|irs)$");
    private static final Pattern KEY_EQ = Pattern.compile(
            "(?:equalizer|equaliser|preset|viper|dolby|atmos|wavelet|graphiceq|autoeq|convolver|parametric)");
    private static final Pattern EXT_EQ_TEXT = Pattern.compile("^(?:txt|xml|json|csv|eq|eqf|feq|peq|geq|v4a|irs)$");

    private static final Pattern EXT_CERT = Pattern.compile(
            "^(?:pem|crt|cer|der|p12|pfx|p7b|p7c|p8|key|csr|pub|ovpn|jks|keystore|ppk|mobileconfig)$");
    private static final Pattern KEY_CERT = Pattern.compile(
            "(?:certificate|certification|diploma|degree|marksheet|transcript|licen[cs]e|invoice|receipt|statement|passbook|passport|visa|aadhaar|aadhar|pan[._-]?card|resume|curriculum[._-]?vitae|(?:^|[^a-z])cv(?:[^a-z]|$)|offer[._-]?letter|confirmation[._-]?letter|experience[._-]?letter|admit[._-]?card|hall[._-]?ticket|bonafide)");
    private static final Pattern EXT_CERT_DOC = Pattern.compile("^(?:pdf|txt|png|jpg|jpeg|webp|heic|heif)$");

    private static final Pattern EXT_ENCFS = Pattern.compile(
            "^(?:encfs|enc|gpg|pgp|asc|age|aes|encrypted|crypt|bc|cpt|kdbx)$");

    private static final Pattern EXT_MANGA = Pattern.compile("^(?:cbz|cbr|cbt|cb7|cba)$");
    private static final Pattern KEY_MANGA = Pattern.compile(
            "(?:manga|manhwa|manhua|comic|webtoon|doujin|tankobon|oneshot|one[._-]?shot|chapter|(?:^|[^a-z])(?:ch|chap|vol|volume)[._-]?[0-9]+|(?:^|[^a-z])raws?(?:[^a-z]|$))");
    private static final Pattern EXT_MANGA_DOC = Pattern.compile("^(?:pdf|epub|cbz|cbr|cbt|zip|rar|7z)$");

    private static final Pattern EXT_ROM = Pattern.compile(
            "^(?:gba|gbc|gb|gbx|nds|dsi|3ds|cia|cci|nes|fds|snes|smc|sfc|n64|z64|v64|ndd|cso|chd|pbp|gcm|rvz|wbfs|wad|ips|ups|bps|xdelta)$");
    private static final Pattern KEY_ROM = Pattern.compile(
            "(?:pokemon|romhack|rom[._-]?hack|emerald|firered|fire[._-]?red|leafgreen|seaglass|unbound|radical[._-]?red|gameboy|game[._-]?boy|(?:^|[^a-z])(?:rom|gba|gbc|snes|nes|nds|n64|3ds)(?:[^a-z]|$))");
    private static final Pattern EXT_ROM_ARCHIVE = Pattern.compile(
            "^(?:zip|7z|rar|gba|gbc|gb|nds|3ds|nes|snes|n64|ips|ups|bps|xdelta)$");

    private static final Pattern EXT_BOOK = Pattern.compile(
            "^(?:epub|mobi|azw|azw3|azw4|kfx|prc|pdb|lit|chm|djvu|djv|fb2|pdf|oxps|xps|ibooks|iba)$");

    private static final Pattern EXT_AUDIO = Pattern.compile(
            "^(?:mp3|flac|wav|wave|aac|ogg|oga|opus|wma|m4a|m4b|m4r|alac|aiff|aif|aifc|mid|midi|amr|ape|wv|mpc|tak|tta|dsf|dff|mka|ac3|dts|au|snd|caf|weba|3ga|m3u|pls|xspf|cue|lrc)$");

    private static final Pattern EXT_VIDEO = Pattern.compile(
            "^(?:mp4|m4v|mkv|avi|mov|webm|flv|wmv|3gp|3g2|ts|m2ts|mts|mpeg|mpg|mpe|vob|ogv|rm|rmvb|divx|asf|f4v|mxf|wtv|dvr-ms|m3u8|mpd|srt|vtt|ass|ssa|sub|idx|sup|smi|sbv)$");

    private static final Pattern EXT_IMAGE = Pattern.compile(
            "^(?:jpg|jpeg|jpe|jfif|png|apng|webp|gif|svg|avif|heic|heif|hif|bmp|tif|tiff|psd|psb|ico|cur|dng|cr2|cr3|nef|arw|orf|raf|rw2|srw|pef|x3f|jxl|qoi|tga)$");

    private OrganizerEngine() {
    }

    public static final class Move {
        public final String filename;
        public final String sourcePath;
        public final String destPath;
        public final String category;

        public Move(String filename, String sourcePath, String destPath, String category) {
            this.filename = filename;
            this.sourcePath = sourcePath;
            this.destPath = destPath;
            this.category = category;
        }
    }

    public static final class Result {
        public final boolean dryRun;
        public final int processed;
        public final int moved;
        public final int skipped;
        public final List<Move> moves;
        public final Map<String, Integer> categoryCounts;
        public final List<String> errors;
        public final File downloadsDir;
        public final File thingsDir;

        Result(boolean dryRun, int processed, int skipped, List<Move> moves,
               Map<String, Integer> categoryCounts, List<String> errors,
               File downloadsDir, File thingsDir) {
            this.dryRun = dryRun;
            this.processed = processed;
            this.moved = moves.size();
            this.skipped = skipped;
            this.moves = Collections.unmodifiableList(moves);
            this.categoryCounts = Collections.unmodifiableMap(categoryCounts);
            this.errors = Collections.unmodifiableList(errors);
            this.downloadsDir = downloadsDir;
            this.thingsDir = thingsDir;
        }
    }

    public static final class UndoResult {
        public final int restored;
        public final int failed;
        public final List<Move> remaining;
        public final List<String> errors;

        UndoResult(int restored, int failed, List<Move> remaining, List<String> errors) {
            this.restored = restored;
            this.failed = failed;
            this.remaining = Collections.unmodifiableList(remaining);
            this.errors = Collections.unmodifiableList(errors);
        }
    }

    public static Result organize(File downloadsDir, boolean dryRun) {
        return organize(downloadsDir, dryRun, UsefulClassifier.disabled());
    }

    public static Result organize(File downloadsDir, boolean dryRun, UsefulClassifier classifier) {
        UsefulClassifier effectiveClassifier =
                classifier != null ? classifier : UsefulClassifier.disabled();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String category : CATEGORY_ORDER) {
            counts.put(category, 0);
        }
        List<Move> moves = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        if (downloadsDir == null || !downloadsDir.isDirectory()) {
            errors.add("Downloads folder not found");
            return new Result(dryRun, 0, 0, moves, counts, errors, downloadsDir, null);
        }

        File thingsDir = new File(downloadsDir, "Things");
        if (!dryRun) {
            for (String category : CATEGORY_ORDER) {
                File dir = new File(thingsDir, FOLDER_BY_CATEGORY.get(category));
                if (!dir.exists() && !dir.mkdirs()) {
                    errors.add("Could not create folder: " + dir.getName());
                }
            }
        }

        File[] entries = downloadsDir.listFiles();
        if (entries == null) {
            errors.add("Could not read Downloads folder");
            return new Result(dryRun, 0, 0, moves, counts, errors, downloadsDir, thingsDir);
        }
        Arrays.sort(entries, Comparator.comparing(File::getName));

        int processed = 0;
        int skipped = 0;

        for (File file : entries) {
            String filename = file.getName();
            if (filename.startsWith(".")) {
                continue;
            }
            processed++;
            if (file.isDirectory()) {
                skipped++;
                continue;
            }

            String lower = filename.toLowerCase(Locale.ROOT);
            if (isIgnored(lower)) {
                skipped++;
                continue;
            }

            String category = classifyLower(lower);
            File destDir = new File(thingsDir, FOLDER_BY_CATEGORY.get(category));
            if (CAT_USEFUL.equals(category) && effectiveClassifier.isEnabled()) {
                UsefulClassifier.Prediction prediction = effectiveClassifier.classify(filename, file.length());
                if (prediction.label != null) {
                    destDir = new File(destDir, prediction.label);
                }
            }
            File dest = uniqueDestination(destDir, filename);

            if (dryRun) {
                moves.add(new Move(filename, file.getAbsolutePath(), dest.getAbsolutePath(), category));
                counts.put(category, counts.get(category) + 1);
                continue;
            }

            if (!destDir.exists() && !destDir.mkdirs()) {
                errors.add("Could not create folder: " + destDir.getName());
                continue;
            }

            if (file.renameTo(dest)) {
                moves.add(new Move(filename, file.getAbsolutePath(), dest.getAbsolutePath(), category));
                counts.put(category, counts.get(category) + 1);
            } else {
                errors.add("Failed to move: " + filename);
            }
        }

        return new Result(dryRun, processed, skipped, moves, counts, errors, downloadsDir, thingsDir);
    }

    public static UndoResult undo(List<Move> moves) {
        int restored = 0;
        List<Move> remaining = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        if (moves != null) {
            for (int i = moves.size() - 1; i >= 0; i--) {
                Move move = moves.get(i);
                File dest = new File(move.destPath);
                File src = new File(move.sourcePath);
                boolean ok = false;
                if (!dest.exists()) {
                    errors.add("Already missing: " + move.filename);
                } else if (src.exists()) {
                    errors.add("Original location occupied: " + move.filename);
                } else {
                    File parent = src.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) {
                        errors.add("Could not recreate folder for: " + move.filename);
                    } else if (dest.renameTo(src)) {
                        ok = true;
                    } else {
                        errors.add("Failed to restore: " + move.filename);
                    }
                }
                if (ok) {
                    restored++;
                } else {
                    remaining.add(0, move);
                }
            }
        }
        return new UndoResult(restored, remaining.size(), remaining, errors);
    }

    public static String classifyFileName(String filename) {
        return classifyLower(filename.toLowerCase(Locale.ROOT));
    }

    private static String classifyLower(String lower) {
        String ext = extension(lower);

        if (EXT_EQ.matcher(ext).matches()
                || (KEY_EQ.matcher(lower).find() && EXT_EQ_TEXT.matcher(ext).matches())) {
            return CAT_AUDIO_EQ;
        }
        if (EXT_CERT.matcher(ext).matches()
                || (KEY_CERT.matcher(lower).find() && EXT_CERT_DOC.matcher(ext).matches())) {
            return CAT_CERTS;
        }
        if (EXT_ENCFS.matcher(ext).matches()) {
            return CAT_ENCFS;
        }
        if (EXT_MANGA.matcher(ext).matches()
                || (KEY_MANGA.matcher(lower).find() && EXT_MANGA_DOC.matcher(ext).matches())) {
            return CAT_MANGAS;
        }
        if (EXT_ROM.matcher(ext).matches()
                || (KEY_ROM.matcher(lower).find() && EXT_ROM_ARCHIVE.matcher(ext).matches())) {
            return CAT_ROMS;
        }
        if (EXT_BOOK.matcher(ext).matches() || lower.endsWith(".fb2.zip")) {
            return CAT_BOOKS;
        }
        if (EXT_AUDIO.matcher(ext).matches()) {
            return CAT_AUDIO;
        }
        if (EXT_VIDEO.matcher(ext).matches()) {
            return CAT_VIDEO;
        }
        if (EXT_IMAGE.matcher(ext).matches()) {
            return CAT_WALLPAPERS;
        }
        return CAT_USEFUL;
    }

    private static String extension(String lower) {
        int dot = lower.lastIndexOf('.');
        if (dot < 0 || dot == lower.length() - 1) {
            return "";
        }
        return lower.substring(dot + 1);
    }

    public static boolean isIgnoredFile(String filename) {
        return filename != null && isIgnored(filename.toLowerCase(Locale.ROOT));
    }

    private static boolean isIgnored(String lower) {
        if (lower.equals("thumbs.db") || lower.equals("desktop.ini")) {
            return true;
        }
        for (String suffix : IGNORED_SUFFIXES) {
            if (lower.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    static File uniqueDestination(File destDir, String filename) {
        File dest = new File(destDir, filename);
        if (!dest.exists()) {
            return dest;
        }
        int dot = filename.lastIndexOf('.');
        String base;
        String suffix;
        if (dot < 0) {
            base = filename;
            suffix = "";
        } else {
            base = filename.substring(0, dot);
            String ext = filename.substring(dot + 1);
            suffix = (ext.isEmpty() || base.equals(ext)) ? "" : "." + ext;
        }
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        dest = new File(destDir, base + "_" + timestamp + suffix);
        int n = 1;
        while (dest.exists()) {
            dest = new File(destDir, base + "_" + timestamp + "_" + n + suffix);
            n++;
        }
        return dest;
    }
}

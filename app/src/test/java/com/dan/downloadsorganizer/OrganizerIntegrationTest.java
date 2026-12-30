package com.dan.downloadsorganizer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OrganizerIntegrationTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File downloads;
    private final List<String> skippedNames = Arrays.asList(
            ".hidden", ".nomedia", "movie.mp4.part", "download.crdownload", "foo.tmp",
            "thumbs.db", "desktop.ini", "x.aria2", "file.download");

    private File write(File dir, String name, String content) throws Exception {
        File file = new File(dir, name);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Could not create " + dir);
        }
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private void createFullFixture() throws Exception {
        downloads = tmp.newFolder("Download");
        new File(downloads, "Things/Audio staging ").mkdirs();
        new File(downloads, "Things/Video staging ").mkdirs();
        new File(downloads, "Things/Music").mkdirs();
        new File(downloads, "YTDLnis").mkdirs();

        String[] files = {
                "Wavelet_Equalizer.json", "foo.v4a",
                "Certificate for Daniel.pdf", "resume.pdf", "photo.png", "random.pdf",
                "backup.gpg",
                "One Piece Chapter 1050.pdf", "Comic.cbz", "Pokemon Manga.zip",
                "Pokemon Emerald.zip", "p1.gba", "Mario.snes", "patch.ips",
                "Dune.epub", "book.mobi", "book.azw3", "book.fb2.zip", "Paper.pdf",
                "song.opus", "track.flac", "playlist.m3u", "lyrics.lrc",
                "movie.mkv", "clip.mp4", "subs.srt", "stream.m3u8", "manifest.mpd",
                "wall.jpg", "pic.PNG", "shot.heic", "raw.dng", "anim.gif",
                "app.apk", "notes.apkg", "archive.7z", "script.sh", "data.bin",
                "weird.xyz", "noext", "code.py", "book.xlsx"
        };
        for (String name : files) {
            write(downloads, name, "content:" + name);
        }
        for (String name : skippedNames) {
            write(downloads, name, "skip");
        }
        write(new File(downloads, "Things/Audio staging "), "song.opus", "old");
    }

    private Map<String, String> expectedDestinations() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("Wavelet_Equalizer.json", "Audio_EQ/Wavelet_Equalizer.json");
        map.put("foo.v4a", "Audio_EQ/foo.v4a");
        map.put("Certificate for Daniel.pdf", "Certificates/Certificate for Daniel.pdf");
        map.put("resume.pdf", "Certificates/resume.pdf");
        map.put("photo.png", "Wallpapers/photo.png");
        map.put("random.pdf", "Books/random.pdf");
        map.put("backup.gpg", "EncFS_Staging/backup.gpg");
        map.put("One Piece Chapter 1050.pdf", "Mangas/One Piece Chapter 1050.pdf");
        map.put("Comic.cbz", "Mangas/Comic.cbz");
        map.put("Pokemon Manga.zip", "Mangas/Pokemon Manga.zip");
        map.put("Pokemon Emerald.zip", "Gba ROMs/Pokemon Emerald.zip");
        map.put("p1.gba", "Gba ROMs/p1.gba");
        map.put("Mario.snes", "Gba ROMs/Mario.snes");
        map.put("patch.ips", "Gba ROMs/patch.ips");
        map.put("Dune.epub", "Books/Dune.epub");
        map.put("book.mobi", "Books/book.mobi");
        map.put("book.azw3", "Books/book.azw3");
        map.put("book.fb2.zip", "Books/book.fb2.zip");
        map.put("Paper.pdf", "Books/Paper.pdf");
        map.put("song.opus", "Audio staging /song_");
        map.put("track.flac", "Audio staging /track.flac");
        map.put("playlist.m3u", "Audio staging /playlist.m3u");
        map.put("lyrics.lrc", "Audio staging /lyrics.lrc");
        map.put("movie.mkv", "Video staging /movie.mkv");
        map.put("clip.mp4", "Video staging /clip.mp4");
        map.put("subs.srt", "Video staging /subs.srt");
        map.put("stream.m3u8", "Video staging /stream.m3u8");
        map.put("manifest.mpd", "Video staging /manifest.mpd");
        map.put("wall.jpg", "Wallpapers/wall.jpg");
        map.put("pic.PNG", "Wallpapers/pic.PNG");
        map.put("shot.heic", "Wallpapers/shot.heic");
        map.put("raw.dng", "Wallpapers/raw.dng");
        map.put("anim.gif", "Wallpapers/anim.gif");
        map.put("app.apk", "Useful/app.apk");
        map.put("notes.apkg", "Useful/notes.apkg");
        map.put("archive.7z", "Useful/archive.7z");
        map.put("script.sh", "Useful/script.sh");
        map.put("data.bin", "Useful/data.bin");
        map.put("weird.xyz", "Useful/weird.xyz");
        map.put("noext", "Useful/noext");
        map.put("code.py", "Useful/code.py");
        map.put("book.xlsx", "Useful/book.xlsx");
        return map;
    }

    @Test
    public void fullFixtureOrganizesAndUndoRestoresEverything() throws Exception {
        createFullFixture();
        OrganizerEngine.Result result = OrganizerEngine.organize(downloads, false);

        assertEquals(42, result.moved);
        assertTrue(result.errors.isEmpty());
        // Hidden files are neither processed nor counted, matching the shell glob.
        assertEquals(51, result.processed);
        assertEquals(9, result.skipped);
        assertEquals(4, (int) result.categoryCounts.get(OrganizerEngine.CAT_AUDIO));
        assertEquals(5, (int) result.categoryCounts.get(OrganizerEngine.CAT_VIDEO));
        assertEquals(6, (int) result.categoryCounts.get(OrganizerEngine.CAT_WALLPAPERS));
        assertEquals(6, (int) result.categoryCounts.get(OrganizerEngine.CAT_BOOKS));
        assertEquals(3, (int) result.categoryCounts.get(OrganizerEngine.CAT_MANGAS));
        assertEquals(4, (int) result.categoryCounts.get(OrganizerEngine.CAT_ROMS));
        assertEquals(2, (int) result.categoryCounts.get(OrganizerEngine.CAT_AUDIO_EQ));
        assertEquals(2, (int) result.categoryCounts.get(OrganizerEngine.CAT_CERTS));
        assertEquals(1, (int) result.categoryCounts.get(OrganizerEngine.CAT_ENCFS));
        assertEquals(9, (int) result.categoryCounts.get(OrganizerEngine.CAT_USEFUL));

        File things = new File(downloads, "Things");
        for (Map.Entry<String, String> entry : expectedDestinations().entrySet()) {
            String dest = entry.getValue();
            if (dest.startsWith("Audio staging /song_")) {
                File[] matches = new File(things, "Audio staging ").listFiles(
                        (dir, name) -> name.matches("song_\\d{8}_\\d{6}\\.opus"));
                assertTrue("renamed collision missing", matches != null && matches.length == 1);
                assertEquals("content:song.opus",
                        new String(Files.readAllBytes(matches[0].toPath()), StandardCharsets.UTF_8));
            } else {
                File file = new File(things, dest);
                assertTrue("missing " + dest, file.isFile());
                String original = dest.startsWith("Audio staging /") && dest.endsWith("song.opus")
                        ? "content:song.opus" : "content:" + entry.getKey();
                if (!dest.contains("song_")) {
                    assertEquals(original + "", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
                }
            }
            assertFalse("old location still exists: " + entry.getKey(),
                    new File(downloads, entry.getKey()).exists());
        }
        assertEquals("old", new String(Files.readAllBytes(
                new File(things, "Audio staging /song.opus").toPath()), StandardCharsets.UTF_8));

        for (String name : skippedNames) {
            assertTrue("skipped file missing: " + name, new File(downloads, name).exists());
        }
        assertTrue(new File(downloads, "YTDLnis").isDirectory());
        assertTrue(new File(things, "Music").isDirectory());

        OrganizerEngine.UndoResult undo = OrganizerEngine.undo(result.moves);
        assertEquals(42, undo.restored);
        assertEquals(0, undo.failed);
        assertTrue(undo.remaining.isEmpty());
        assertTrue(undo.errors.isEmpty());
        for (String name : expectedDestinations().keySet()) {
            File restored = new File(downloads, name);
            assertTrue("not restored: " + name, restored.isFile());
            assertEquals("content:" + name,
                    new String(Files.readAllBytes(restored.toPath()), StandardCharsets.UTF_8));
        }
        // The pre-existing song.opus must still be in Audio staging, and only that one.
        File[] audioFiles = new File(things, "Audio staging ").listFiles();
        assertEquals(1, audioFiles == null ? 0 : audioFiles.length);
        assertEquals("song.opus", audioFiles[0].getName());
    }

    @Test
    public void previewDoesNotMoveOrCreateFolders() throws Exception {
        downloads = tmp.newFolder("previewDownload");
        write(downloads, "track.opus", "audio");
        write(downloads, "book.epub", "book");

        OrganizerEngine.Result result = OrganizerEngine.organize(downloads, true);
        assertEquals(2, result.moved);
        assertTrue(result.dryRun);
        assertTrue(new File(downloads, "track.opus").isFile());
        assertTrue(new File(downloads, "book.epub").isFile());
        assertFalse(new File(downloads, "Things").exists());
        assertEquals("Books", result.moves.get(0).category);
        assertEquals("Audio staging", result.moves.get(1).category);
    }

    @Test
    public void collisionPreservesExistingFileAndUsesUniqueName() throws Exception {
        downloads = tmp.newFolder("collisionDownload");
        File things = new File(downloads, "Things");
        write(new File(things, "Useful"), "thing.bin", "existing");
        write(downloads, "thing.bin", "new");

        OrganizerEngine.Result result = OrganizerEngine.organize(downloads, false);
        assertEquals(1, result.moved);
        assertEquals("existing", new String(Files.readAllBytes(
                new File(things, "Useful/thing.bin").toPath()), StandardCharsets.UTF_8));
        String movedName = result.moves.get(0).destPath;
        assertTrue(movedName, new File(movedName).getName().matches("thing_\\d{8}_\\d{6}\\.bin"));
        assertEquals("new", new String(Files.readAllBytes(
                new File(movedName).toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void classifierRoutesOnlyUsefulFallThroughAndPreviewMatches() throws Exception {
        downloads = tmp.newFolder("aiDownload");
        write(downloads, "app-release.apk", "apk");
        write(downloads, "notes.txt", "notes");
        write(downloads, "script.py", "code");
        write(downloads, "mystery.xyz", "unknown");
        write(downloads, "song.opus", "audio");

        UsefulClassifier model = UsefulClassifierTestSupport.realModel();
        OrganizerEngine.Result preview = OrganizerEngine.organize(downloads, true, model);
        assertEquals(5, preview.moved);
        assertTrue(new File(downloads, "Things").exists() == false);

        Map<String, String> destinations = new LinkedHashMap<>();
        for (OrganizerEngine.Move move : preview.moves) {
            destinations.put(move.filename, new File(move.destPath).getParentFile().getName());
        }
        assertEquals("Installers", destinations.get("app-release.apk"));
        assertEquals("Documents", destinations.get("notes.txt"));
        assertEquals("Code", destinations.get("script.py"));
        assertEquals("Useful", destinations.get("mystery.xyz"));
        assertEquals("Audio staging ", destinations.get("song.opus"));

        OrganizerEngine.Result result = OrganizerEngine.organize(downloads, false, model);
        assertEquals(5, result.moved);
        assertTrue(new File(downloads, "Things/Useful/Installers/app-release.apk").isFile());
        assertTrue(new File(downloads, "Things/Useful/Documents/notes.txt").isFile());
        assertTrue(new File(downloads, "Things/Useful/Code/script.py").isFile());
        assertTrue(new File(downloads, "Things/Useful/mystery.xyz").isFile());
        assertTrue(new File(downloads, "Things/Audio staging /song.opus").isFile());

        OrganizerEngine.UndoResult undo = OrganizerEngine.undo(result.moves);
        assertEquals(5, undo.restored);
        assertTrue(new File(downloads, "app-release.apk").isFile());
        assertTrue(new File(downloads, "notes.txt").isFile());
    }

    @Test
    public void lowConfidenceClassifierKeepsFileAtUsefulRoot() throws Exception {
        downloads = tmp.newFolder("aiLow");
        write(downloads, "mystery.xyz", "unknown");
        UsefulClassifier disabled = UsefulClassifier.disabled();
        OrganizerEngine.Result result = OrganizerEngine.organize(downloads, false, disabled);
        assertEquals(1, result.moved);
        assertTrue(new File(downloads, "Things/Useful/mystery.xyz").isFile());
    }

    @Test
    public void missingDirectoryReportsErrorInsteadOfCrashing() throws Exception {
        File missing = new File(tmp.getRoot(), "does-not-exist");
        OrganizerEngine.Result result = OrganizerEngine.organize(missing, false);
        assertEquals(0, result.moved);
        assertFalse(result.errors.isEmpty());
    }

    @Test
    public void undoHandlesMissingAndOccupiedSourcesGracefully() throws Exception {
        downloads = tmp.newFolder("undoDownload");
        File src = write(downloads, "a.xyz", "data");
        OrganizerEngine.Result result = OrganizerEngine.organize(downloads, false);
        assertEquals(1, result.moved);

        // Simulate a new file taking the original name.
        write(downloads, "a.xyz", "newer");
        OrganizerEngine.UndoResult undo = OrganizerEngine.undo(result.moves);
        assertEquals(0, undo.restored);
        assertEquals(1, undo.failed);
        assertEquals(1, undo.remaining.size());
        assertFalse(undo.errors.isEmpty());
        assertEquals("newer", new String(Files.readAllBytes(src.toPath()), StandardCharsets.UTF_8));
    }
}

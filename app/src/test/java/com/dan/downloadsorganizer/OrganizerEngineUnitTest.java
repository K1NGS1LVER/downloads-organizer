package com.dan.downloadsorganizer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

public class OrganizerEngineUnitTest {

    @Test
    public void classifiesEveryCategoryAndPrecedenceCorrectly() {
        Map<String, String> cases = new LinkedHashMap<>();
        cases.put("Wavelet_Equalizer.json", OrganizerEngine.CAT_AUDIO_EQ);
        cases.put("foo.v4a", OrganizerEngine.CAT_AUDIO_EQ);
        cases.put("Certificate for Daniel.pdf", OrganizerEngine.CAT_CERTS);
        cases.put("resume.pdf", OrganizerEngine.CAT_CERTS);
        cases.put("random.pdf", OrganizerEngine.CAT_BOOKS);
        cases.put("backup.gpg", OrganizerEngine.CAT_ENCFS);
        cases.put("Comic.cbz", OrganizerEngine.CAT_MANGAS);
        cases.put("One Piece Chapter 1050.pdf", OrganizerEngine.CAT_MANGAS);
        cases.put("Pokemon Manga.zip", OrganizerEngine.CAT_MANGAS);
        cases.put("Pokemon Emerald.zip", OrganizerEngine.CAT_ROMS);
        cases.put("p1.gba", OrganizerEngine.CAT_ROMS);
        cases.put("patch.ips", OrganizerEngine.CAT_ROMS);
        cases.put("book.fb2.zip", OrganizerEngine.CAT_BOOKS);
        cases.put("Dune.epub", OrganizerEngine.CAT_BOOKS);
        cases.put("song.OPUS", OrganizerEngine.CAT_AUDIO);
        cases.put("playlist.m3u", OrganizerEngine.CAT_AUDIO);
        cases.put("clip.mkv", OrganizerEngine.CAT_VIDEO);
        cases.put("subs.srt", OrganizerEngine.CAT_VIDEO);
        cases.put("stream.m3u8", OrganizerEngine.CAT_VIDEO);
        cases.put("pic.PNG", OrganizerEngine.CAT_WALLPAPERS);
        cases.put("raw.dng", OrganizerEngine.CAT_WALLPAPERS);
        cases.put("app.apk", OrganizerEngine.CAT_USEFUL);
        cases.put("notes.apkg", OrganizerEngine.CAT_USEFUL);
        cases.put("weird.xyz", OrganizerEngine.CAT_USEFUL);
        cases.put("noext", OrganizerEngine.CAT_USEFUL);
        for (Map.Entry<String, String> entry : cases.entrySet()) {
            assertEquals(entry.getKey(), entry.getValue(),
                    OrganizerEngine.classifyFileName(entry.getKey()));
        }
    }

    @Test
    public void uniqueDestinationHandlesExtensionAndCollisionCounter() throws Exception {
        File dir = Files.createTempDirectory("organizer-dest").toFile();
        File original = new File(dir, "song.opus");
        assertTrue(original.createNewFile());

        File renamed = OrganizerEngine.uniqueDestination(dir, "song.opus");
        assertTrue(renamed.getName(), renamed.getName().matches("song_\\d{8}_\\d{6}\\.opus"));
        assertFalse(renamed.exists());

        File noExtOriginal = new File(dir, "noext");
        assertTrue(noExtOriginal.createNewFile());
        File noExtRenamed = OrganizerEngine.uniqueDestination(dir, "noext");
        assertTrue(noExtRenamed.getName(), noExtRenamed.getName().matches("noext_\\d{8}_\\d{6}"));
    }
}

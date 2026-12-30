package com.dan.downloadsorganizer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class UsefulClassifierTest {

    private static UsefulClassifier loadRealModel() throws Exception {
        File asset = new File("src/main/assets/useful_classifier.tsv");
        if (!asset.isFile()) {
            asset = new File("app/src/main/assets/useful_classifier.tsv");
        }
        try (InputStream in = new FileInputStream(asset)) {
            return UsefulClassifier.load(in);
        }
    }

    private static UsefulClassifier load(String text) throws IOException {
        return UsefulClassifier.load(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void realModelSanityPredictions() throws Exception {
        UsefulClassifier model = loadRealModel();
        assertTrue(model.isEnabled());
        assertEquals(UsefulClassifier.LABEL_INSTALLERS, model.classify("app-release.apk", 40_000_000).label);
        assertEquals(UsefulClassifier.LABEL_CODE, model.classify("script.py", 2_000).label);
        assertEquals(UsefulClassifier.LABEL_CODE, model.classify("organize.sh", 2_000).label);
        assertEquals(UsefulClassifier.LABEL_DOCUMENTS, model.classify("meeting_notes.docx", 50_000).label);
        assertEquals(UsefulClassifier.LABEL_DOCUMENTS, model.classify("notes.txt", 2_000).label);
        assertEquals(UsefulClassifier.LABEL_DATA, model.classify("config.json", 2_000).label);
        assertEquals(UsefulClassifier.LABEL_DATA, model.classify("data.csv", 2_000).label);
        assertNull(model.classify("mystery.xyz", 2_000).label);
    }

    @Test
    public void deterministicAndContentFree() throws Exception {
        UsefulClassifier a = loadRealModel();
        UsefulClassifier b = loadRealModel();
        UsefulClassifier.Prediction first = a.classify("holiday_budget_final.xlsx", 80_000);
        UsefulClassifier.Prediction second = b.classify("holiday_budget_final.xlsx", 80_000);
        assertEquals(first.label, second.label);
        assertEquals(first.confidence, second.confidence, 0.0001f);
        // Distinct content with the same name and size yields the same result.
        UsefulClassifier.Prediction same = a.classify("holiday_budget_final.xlsx", 80_000);
        assertEquals(first.label, same.label);
    }

    @Test
    public void lowConfidenceAndNarrowMarginAreRejected() throws Exception {
        UsefulClassifier model = load(
                "ORGANIZER_CLASSIFIER_V1\n"
                        + "labels\tDocuments\tInstallers\tCode\tArchives\tData\n"
                        + "dimension\t8\n"
                        + "threshold\t0.9\n"
                        + "margin\t0.5\n"
                        + "bias\tDocuments\t0\n"
                        + "bias\tInstallers\t0\n"
                        + "bias\tCode\t0\n"
                        + "bias\tArchives\t0\n"
                        + "bias\tData\t0\n");
        UsefulClassifier.Prediction p = model.classify("notes.txt", 100);
        assertNull(p.label);
        assertNotNull(p.topLabel);
    }

    @Test
    public void disabledModelNeverPredicts() {
        assertEquals(UsefulClassifier.Prediction.NONE, UsefulClassifier.disabled().classify("a.py", 10));
        assertFalse(UsefulClassifier.disabled().isEnabled());
    }

    @Test
    public void malformedModelsAreRejected() {
        String[] bad = {
                "",
                "WRONG_HEADER\n",
                "ORGANIZER_CLASSIFIER_V1\nlabels\tDocuments\n",
                "ORGANIZER_CLASSIFIER_V1\nlabels\tDocuments\tUnknown\n",
                "ORGANIZER_CLASSIFIER_V1\nlabels\tDocuments\tCode\n",
                "ORGANIZER_CLASSIFIER_V1\nlabels\tDocuments\tCode\ndimension\t3\n",
                "ORGANIZER_CLASSIFIER_V1\nlabels\tDocuments\tCode\ndimension\t4\nthreshold\t1.5\nmargin\t0.1\n",
                "ORGANIZER_CLASSIFIER_V1\nlabels\tDocuments\tCode\ndimension\t4\nthreshold\t0.6\nmargin\t0.1\nweight\tDocuments\t9\t1.0\n",
                "ORGANIZER_CLASSIFIER_V1\nlabels\tDocuments\tCode\ndimension\t4\nthreshold\t0.6\nmargin\t0.1\nweight\tDocuments\t0\tbad\n",
                "ORGANIZER_CLASSIFIER_V1\nlabels\tDocuments\tCode\ndimension\t4\nthreshold\t0.6\nmargin\t0.1\nunknown\tx\n"
        };
        for (String text : bad) {
            try {
                load(text);
                fail("Expected IOException for: " + text);
            } catch (IOException expected) {
                // expected
            }
        }
    }

    @Test
    public void featureExtractionAndBucketsAreStable() {
        assertTrue(UsefulClassifier.extractFeatures("Report-2024.PDF", 0).contains("ext:pdf"));
        assertTrue(UsefulClassifier.extractFeatures("Report-2024.PDF", 0).contains("w:report"));
        assertTrue(UsefulClassifier.extractFeatures("Report-2024.PDF", 0).contains("c:rep"));
        assertEquals("zero", UsefulClassifier.sizeBucket(0));
        assertEquals("tiny", UsefulClassifier.sizeBucket(1024));
        assertEquals("small", UsefulClassifier.sizeBucket(50 * 1024));
        assertEquals("medium", UsefulClassifier.sizeBucket(5 * 1024 * 1024));
        assertEquals("large", UsefulClassifier.sizeBucket(100 * 1024 * 1024));
        assertEquals("unknown", UsefulClassifier.sizeBucket(-1));
        assertEquals(UsefulClassifier.featureBucket("ext:pdf", 2048),
                UsefulClassifier.featureBucket("ext:pdf", 2048));
    }
}

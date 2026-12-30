package com.dan.downloadsorganizer;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

final class UsefulClassifierTestSupport {

    private UsefulClassifierTestSupport() {
    }

    static UsefulClassifier realModel() throws Exception {
        File asset = new File("src/main/assets/useful_classifier.tsv");
        if (!asset.isFile()) {
            asset = new File("app/src/main/assets/useful_classifier.tsv");
        }
        try (InputStream in = new FileInputStream(asset)) {
            return UsefulClassifier.load(in);
        }
    }
}

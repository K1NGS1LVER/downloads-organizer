package com.dan.downloadsorganizer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Small deterministic linear softmax classifier for Useful subfolders.
 * Feature hashing keeps the shipped model free of raw filename tokens.
 */
public final class UsefulClassifier {

    public static final String LABEL_DOCUMENTS = "Documents";
    public static final String LABEL_INSTALLERS = "Installers";
    public static final String LABEL_CODE = "Code";
    public static final String LABEL_ARCHIVES = "Archives";
    public static final String LABEL_DATA = "Data";

    public static final String[] LABELS = {
            LABEL_DOCUMENTS, LABEL_INSTALLERS, LABEL_CODE, LABEL_ARCHIVES, LABEL_DATA
    };

    private static final Set<String> ALLOWED_LABELS = new LinkedHashSet<>(Arrays.asList(LABELS));
    private static final int FNV_OFFSET = 0x811c9dc5;
    private static final int FNV_PRIME = 0x01000193;
    private static final UsefulClassifier DISABLED =
            new UsefulClassifier(Collections.emptyList(), 1, 1f, 1f, new float[0], new float[0][], false);

    private final List<String> labels;
    private final int dimension;
    private final float threshold;
    private final float margin;
    private final float[] bias;
    private final float[][] weights;
    private final boolean enabled;

    public static final class Prediction {
        public static final Prediction NONE = new Prediction(null, null, 0f, 0f);

        /** Chosen label, or null when disabled, below threshold, or margin is too narrow. */
        public final String label;
        /** Highest-scoring label even when it was rejected. */
        public final String topLabel;
        public final float confidence;
        public final float margin;

        Prediction(String label, String topLabel, float confidence, float margin) {
            this.label = label;
            this.topLabel = topLabel;
            this.confidence = confidence;
            this.margin = margin;
        }
    }

    private UsefulClassifier(List<String> labels, int dimension, float threshold, float margin,
                             float[] bias, float[][] weights, boolean enabled) {
        this.labels = labels;
        this.dimension = dimension;
        this.threshold = threshold;
        this.margin = margin;
        this.bias = bias;
        this.weights = weights;
        this.enabled = enabled;
    }

    public static UsefulClassifier disabled() {
        return DISABLED;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public static UsefulClassifier load(InputStream input) throws IOException {
        if (input == null) {
            throw new IOException("Classifier input is null");
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        String header = reader.readLine();
        if (!"ORGANIZER_CLASSIFIER_V1".equals(header)) {
            throw new IOException("Unsupported classifier header");
        }

        List<String> labels = null;
        int dimension = -1;
        float threshold = Float.NaN;
        float margin = Float.NaN;
        float[] bias = null;
        float[][] weights = null;
        List<String[]> weightRows = new ArrayList<>();

        String line;
        int lineNumber = 1;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            switch (parts[0]) {
                case "labels":
                    labels = parseLabels(parts, lineNumber);
                    break;
                case "dimension":
                    dimension = parseInt(parts, 2, lineNumber);
                    if (dimension <= 0 || (dimension & (dimension - 1)) != 0) {
                        throw new IOException("Classifier dimension must be a positive power of two");
                    }
                    break;
                case "threshold":
                    threshold = parseUnitFloat(parts, 2, lineNumber);
                    break;
                case "margin":
                    margin = parseUnitFloat(parts, 2, lineNumber);
                    break;
                case "bias": {
                    if (parts.length != 3) {
                        throw new IOException("Bad bias line " + lineNumber);
                    }
                    if (labels == null) {
                        throw new IOException("Labels must precede bias at line " + lineNumber);
                    }
                    if (bias == null) {
                        bias = new float[labels.size()];
                    }
                    int index = labels.indexOf(parts[1]);
                    if (index < 0) {
                        throw new IOException("Unknown label at line " + lineNumber);
                    }
                    bias[index] = parseFloat(parts[2], lineNumber);
                    break;
                }
                case "weight":
                    if (parts.length != 4) {
                        throw new IOException("Bad weight line " + lineNumber);
                    }
                    weightRows.add(parts);
                    break;
                default:
                    throw new IOException("Unknown classifier field at line " + lineNumber);
            }
        }

        if (labels == null || labels.size() < 2) {
            throw new IOException("Classifier needs at least two allowed labels");
        }
        if (dimension < 0) {
            throw new IOException("Classifier dimension missing");
        }
        if (Float.isNaN(threshold) || Float.isNaN(margin)) {
            throw new IOException("Classifier threshold or margin missing");
        }
        if (bias == null) {
            bias = new float[labels.size()];
        }
        weights = new float[labels.size()][dimension];
        for (String[] row : weightRows) {
            int labelIndex = labels.indexOf(row[1]);
            if (labelIndex < 0) {
                throw new IOException("Unknown label in weight row");
            }
            int featureIndex;
            try {
                featureIndex = Integer.parseInt(row[2]);
            } catch (NumberFormatException e) {
                throw new IOException("Bad feature index in weight row", e);
            }
            if (featureIndex < 0 || featureIndex >= dimension) {
                throw new IOException("Feature index out of range in weight row");
            }
            try {
                weights[labelIndex][featureIndex] = Float.parseFloat(row[3]);
            } catch (NumberFormatException e) {
                throw new IOException("Bad weight value in weight row", e);
            }
            if (!Float.isFinite(weights[labelIndex][featureIndex])) {
                throw new IOException("Non-finite weight");
            }
        }
        return new UsefulClassifier(Collections.unmodifiableList(labels), dimension,
                threshold, margin, bias, weights, true);
    }

    private static List<String> parseLabels(String[] parts, int lineNumber) throws IOException {
        if (parts.length < 3) {
            throw new IOException("Classifier needs at least two labels at line " + lineNumber);
        }
        Set<String> seen = new LinkedHashSet<>();
        for (int i = 1; i < parts.length; i++) {
            String label = parts[i];
            if (!ALLOWED_LABELS.contains(label)) {
                throw new IOException("Label not allowed: " + label);
            }
            if (!seen.add(label)) {
                throw new IOException("Duplicate label: " + label);
            }
        }
        return new ArrayList<>(seen);
    }

    private static int parseInt(String[] parts, int expected, int lineNumber) throws IOException {
        if (parts.length != expected) {
            throw new IOException("Bad integer field at line " + lineNumber);
        }
        try {
            return Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            throw new IOException("Bad integer at line " + lineNumber, e);
        }
    }

    private static float parseFloat(String value, int lineNumber) throws IOException {
        try {
            float parsed = Float.parseFloat(value);
            if (!Float.isFinite(parsed)) {
                throw new IOException("Non-finite number at line " + lineNumber);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IOException("Bad number at line " + lineNumber, e);
        }
    }

    private static float parseUnitFloat(String[] parts, int expected, int lineNumber) throws IOException {
        if (parts.length != expected) {
            throw new IOException("Bad float field at line " + lineNumber);
        }
        float value = parseFloat(parts[1], lineNumber);
        if (value < 0f || value > 1f) {
            throw new IOException("Expected value in [0,1] at line " + lineNumber);
        }
        return value;
    }

    public Prediction classify(String filename, long size) {
        if (!enabled || filename == null || filename.isEmpty()) {
            return Prediction.NONE;
        }
        Set<String> features = extractFeatures(filename, size);
        if (features.isEmpty()) {
            return Prediction.NONE;
        }
        float[] logits = Arrays.copyOf(bias, bias.length);
        for (String feature : features) {
            int bucket = featureBucket(feature, dimension);
            for (int i = 0; i < labels.size(); i++) {
                logits[i] += weights[i][bucket];
            }
        }
        float max = logits[0];
        for (float value : logits) {
            if (value > max) {
                max = value;
            }
        }
        double sum = 0d;
        double[] probs = new double[logits.length];
        for (int i = 0; i < logits.length; i++) {
            probs[i] = Math.exp(logits[i] - max);
            sum += probs[i];
        }
        int best = 0;
        int second = logits.length > 1 ? 1 : -1;
        for (int i = 0; i < probs.length; i++) {
            probs[i] /= sum;
            if (i > 0 && logits[i] > logits[best]) {
                best = i;
            }
        }
        if (second != -1) {
            second = best == 0 ? 1 : 0;
            for (int i = 0; i < logits.length; i++) {
                if (i != best && logits[i] > logits[second]) {
                    second = i;
                }
            }
        }
        float confidence = (float) probs[best];
        float runnerUp = second >= 0 ? (float) probs[second] : 0f;
        float gap = confidence - runnerUp;
        String topLabel = labels.get(best);
        String chosen = (confidence + 1e-6f >= threshold && gap + 1e-6f >= margin) ? topLabel : null;
        return new Prediction(chosen, topLabel, confidence, gap);
    }

    static Set<String> extractFeatures(String filename, long size) {
        String lower = filename.toLowerCase(Locale.ROOT);
        int dot = lower.lastIndexOf('.');
        String stem;
        String ext;
        if (dot > 0 && dot < lower.length() - 1) {
            stem = lower.substring(0, dot);
            ext = lower.substring(dot + 1);
        } else {
            stem = lower;
            ext = "";
        }

        Set<String> features = new LinkedHashSet<>();
        for (String token : asciiTokens(stem)) {
            features.add("w:" + token);
            if (token.length() >= 3) {
                for (int i = 0; i + 3 <= token.length(); i++) {
                    features.add("c:" + token.substring(i, i + 3));
                }
            }
        }
        features.add("ext:" + ext);
        features.add("size:" + sizeBucket(size));
        return features;
    }

    private static List<String> asciiTokens(String value) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                current.append(c);
            } else if (current.length() > 0) {
                tokens.add(current.toString());
                current.setLength(0);
            }
        }
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    static String sizeBucket(long size) {
        if (size < 0) {
            return "unknown";
        }
        if (size == 0) {
            return "zero";
        }
        if (size < 10L * 1024L) {
            return "tiny";
        }
        if (size < 1024L * 1024L) {
            return "small";
        }
        if (size < 50L * 1024L * 1024L) {
            return "medium";
        }
        return "large";
    }

    static int featureBucket(String feature, int dimension) {
        int hash = FNV_OFFSET;
        byte[] bytes = feature.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            hash ^= (b & 0xff);
            hash *= FNV_PRIME;
        }
        return hash & (dimension - 1);
    }
}

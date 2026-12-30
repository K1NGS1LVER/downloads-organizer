#!/usr/bin/env python3
"""Train the tiny Organizer Useful classifier with stdlib Python only.

Only filenames and sizes are read from the local TSV (collected from the
phone's Things folders). Output stores FNV-1a hashed feature weights, never
raw filename tokens. Inference logic mirrors UsefulClassifier.java.
"""

from __future__ import annotations

import argparse
import math
import os
import re
import sys

LABELS = ["Documents", "Installers", "Code", "Archives", "Data"]
DIMENSION = 2048
THRESHOLD = 0.60
MARGIN = 0.12
FNV_OFFSET = 0x811C9DC5
FNV_PRIME = 0x01000193
TOKEN_RE = re.compile(r"[a-z0-9]+")

LABEL_BY_EXT = {
    # Documents
    "doc": "Documents", "docx": "Documents", "rtf": "Documents", "odt": "Documents",
    "xls": "Documents", "xlsx": "Documents", "ods": "Documents",
    "ppt": "Documents", "pptx": "Documents", "odp": "Documents",
    "txt": "Documents", "md": "Documents", "markdown": "Documents", "tex": "Documents",
    # Installers
    "apk": "Installers", "apks": "Installers", "xapk": "Installers",
    "exe": "Installers", "msi": "Installers", "deb": "Installers", "rpm": "Installers",
    "dmg": "Installers", "pkg": "Installers", "appimage": "Installers",
    # Code
    "py": "Code", "js": "Code", "ts": "Code", "tsx": "Code", "jsx": "Code",
    "java": "Code", "kt": "Code", "kts": "Code", "c": "Code", "h": "Code",
    "cpp": "Code", "hpp": "Code", "cs": "Code", "go": "Code", "rs": "Code",
    "rb": "Code", "php": "Code", "sh": "Code", "bash": "Code", "zsh": "Code",
    "bat": "Code", "ps1": "Code", "lua": "Code", "pl": "Code", "swift": "Code",
    "dart": "Code", "html": "Code", "css": "Code", "scss": "Code", "less": "Code",
    "sql": "Code", "ipynb": "Code", "vue": "Code", "svelte": "Code",
    "gradle": "Code", "dockerfile": "Code", "makefile": "Code",
    # Archives
    "zip": "Archives", "7z": "Archives", "rar": "Archives", "tar": "Archives",
    "gz": "Archives", "tgz": "Archives", "bz2": "Archives", "xz": "Archives",
    "zst": "Archives", "apkg": "Archives", "iso": "Archives", "img": "Archives",
    "jar": "Archives",
    # Data
    "db": "Data", "sqlite": "Data", "sqlite3": "Data", "csv": "Data", "tsv": "Data",
    "json": "Data", "xml": "Data", "yaml": "Data", "yml": "Data", "ini": "Data",
    "cfg": "Data", "conf": "Data", "toml": "Data", "bin": "Data", "dat": "Data",
    "log": "Data",
}

# Every seed name is repeated across all size buckets so the size feature stays
# a weak signal and never overwhelms filename/extension evidence.
SEED_SIZES = (0, 5_000, 500_000, 20_000_000, 60_000_000)

SEEDS = {
    "Documents": [
        "meeting_notes.docx", "weekly_report.docx", "project_proposal.docx",
        "cover_letter.docx", "lecture_notes.md", "study_notes.md", "readme.md",
        "changelog.md", "todo_list.txt", "quick_notes.txt", "meeting_minutes.txt",
        "book_summary.txt", "user_manual.txt", "installation_guide.txt",
        "resume.txt", "invoice.txt", "receipt_details.txt", "budget_plan.xlsx",
        "expense_tracker.xlsx", "attendance_sheet.xlsx", "presentation_slides.pptx",
        "pitch_deck.pptx", "slides_final.ppt", "essay_draft.rtf", "letter_template.odt",
        "schedule.ods", "diagram.odp", "notes.doc", "report.xls",
    ],
    "Installers": [
        "app-release.apk", "debug_build.apk", "android_app.apk", "my_app_v1.2.apk",
        "game.apk", "installer.apk", "setup.exe", "installer.exe", "setup_x64.exe",
        "program_setup.exe", "driver_installer.msi", "package.msi", "tool.msi",
        "app_installer.deb", "linux_package.deb", "tool_package.rpm", "software.rpm",
        "installer.dmg", "mac_app.dmg", "setup.pkg", "tool_installer.pkg",
        "app-release.apks", "bundle.apks", "split_bundle.xapk", "package.xapk",
        "tool.AppImage", "application.AppImage", "mod_installer.apk", "update.apk",
    ],
    "Code": [
        "script.py", "main.py", "utils.py", "data_parser.py", "organize.sh",
        "deploy.sh", "install.sh", "index.js", "app.js", "server.js", "module.ts",
        "types.ts", "component.tsx", "app.jsx", "App.java", "MainActivity.java",
        "MainActivity.kt", "build.gradle", "main.c", "header.h", "main.cpp",
        "utils.hpp", "Program.cs", "main.go", "lib.rs", "script.rb", "index.php",
        "run.bat", "deploy.ps1", "init.lua", "plugin.lua", "main.dart",
        "index.html", "styles.css", "theme.scss", "notebook.ipynb", "Dockerfile",
        "Makefile", "test_runner.py", "api_client.js",
    ],
    "Archives": [
        "backup.zip", "project_files.zip", "release.zip", "photos.zip", "archive.7z",
        "compressed.7z", "backup.rar", "old_files.rar", "files.tar",
        "source.tar.gz", "project.tgz", "logs.tar.bz2", "data.xz", "bundle.zip",
        "download.zip", "package.zip", "anki_deck.apkg", "StudyNotes.apkg",
        "vocabulary.apkg", "disk_image.iso", "ubuntu.iso", "sdcard.img",
        "firmware.img", "sources.jar", "library.jar", "compressed.gz", "archive.zst",
    ],
    "Data": [
        "data.csv", "records.csv", "export.csv", "users.tsv", "metrics.tsv",
        "database.sqlite", "users.sqlite", "storage.sqlite", "app.db", "cache.db",
        "config.json", "settings.json", "package.json", "data.json", "metadata.json",
        "settings.xml", "config.xml", "manifest.xml", "config.yaml",
        "docker-compose.yml", "settings.ini", "app.cfg", "server.conf",
        "preferences.toml", "server.log", "debug.log", "error.log", "access.log",
        "dump.sql", "schema.sql", "sensor_data.bin", "firmware.bin", "cache.dat",
        "data.dat",
    ],
}


def extension_of(lower: str) -> str:
    dot = lower.rfind(".")
    if dot > 0 and dot < len(lower) - 1:
        return lower[dot + 1:]
    return ""


def stem_of(lower: str) -> str:
    dot = lower.rfind(".")
    if dot > 0 and dot < len(lower) - 1:
        return lower[:dot]
    return lower


def size_bucket(size: int) -> str:
    if size < 0:
        return "unknown"
    if size == 0:
        return "zero"
    if size < 10 * 1024:
        return "tiny"
    if size < 1024 * 1024:
        return "small"
    if size < 50 * 1024 * 1024:
        return "medium"
    return "large"


def extract_features(filename: str, size: int) -> set[str]:
    lower = filename.lower()
    stem = stem_of(lower)
    ext = extension_of(lower)
    features = set()
    for token in TOKEN_RE.findall(stem):
        features.add("w:" + token)
        if len(token) >= 3:
            for i in range(len(token) - 2):
                features.add("c:" + token[i:i + 3])
    features.add("ext:" + ext)
    features.add("size:" + size_bucket(size))
    return features


def feature_bucket(feature: str, dimension: int) -> int:
    h = FNV_OFFSET
    for byte in feature.encode("utf-8"):
        h ^= byte
        h = (h * FNV_PRIME) & 0xFFFFFFFF
    return h & (dimension - 1)


def label_from_extension(filename: str) -> str | None:
    return LABEL_BY_EXT.get(extension_of(filename.lower()))


def load_phone_samples(path: str) -> list[tuple[str, int, str, float]]:
    samples = []
    if not path or not os.path.isfile(path):
        print(f"No phone filename file at {path}; using seed examples only.")
        return samples
    with open(path, "r", encoding="utf-8") as handle:
        for raw in handle:
            line = raw.rstrip("\n")
            if not line:
                continue
            parts = line.split("\t")
            if len(parts) != 2:
                continue
            full_path, size_text = parts
            try:
                size = int(size_text)
            except ValueError:
                continue
            filename = full_path.rsplit("/", 1)[-1]
            if not filename or filename.startswith("."):
                continue
            folder = ""
            marker = "/Things/"
            if marker in full_path:
                folder = full_path.split(marker, 1)[1].split("/", 1)[0]
            label = None
            if folder == "scripts":
                label = "Code"
            else:
                label = label_from_extension(filename)
            if label is not None:
                samples.append((filename, size, label, 0.6))
    print(f"Loaded {len(samples)} usable phone filename examples from {path}")
    return samples


def build_samples(phone_path: str) -> list[tuple[str, int, str, float]]:
    samples = []
    for label, names in SEEDS.items():
        for name in names:
            for size in SEED_SIZES:
                samples.append((name, size, label, 1.0))
    samples.extend(load_phone_samples(phone_path))
    return samples


def train(samples: list[tuple[str, int, str, float]]):
    class_index = {label: i for i, label in enumerate(LABELS)}
    rows = []
    class_totals = {label: 0.0 for label in LABELS}
    for filename, size, label, weight in samples:
        feats = sorted({feature_bucket(f, DIMENSION) for f in extract_features(filename, size)})
        rows.append((feats, class_index[label], weight))
        class_totals[label] += weight

    total_weight = sum(class_totals.values())
    class_scale = {
        label: total_weight / (len(LABELS) * class_totals[label]) if class_totals[label] else 0.0
        for label in LABELS
    }

    weights = [[0.0] * DIMENSION for _ in LABELS]
    bias = [0.0] * len(LABELS)
    learning_rate = 0.8
    regularization = 0.002
    iterations = 650

    for _ in range(iterations):
        grad_w = [[0.0] * DIMENSION for _ in LABELS]
        grad_b = [0.0] * len(LABELS)
        for feats, target, raw_weight in rows:
            weight = raw_weight * class_scale[LABELS[target]]
            logits = [bias[c] + sum(weights[c][b] for b in feats) for c in range(len(LABELS))]
            m = max(logits)
            exps = [math.exp(v - m) for v in logits]
            norm = sum(exps)
            probs = [v / norm for v in exps]
            for c in range(len(LABELS)):
                diff = (probs[c] - (1.0 if c == target else 0.0)) * weight
                grad_b[c] += diff
                row = grad_w[c]
                for b in feats:
                    row[b] += diff
        for c in range(len(LABELS)):
            bias[c] -= learning_rate * (grad_b[c] / total_weight)
            for b in range(DIMENSION):
                grad = grad_w[c][b] / total_weight + regularization * weights[c][b]
                weights[c][b] -= learning_rate * grad

    return weights, bias


def predict(weights, bias, filename: str, size: int):
    feats = sorted({feature_bucket(f, DIMENSION) for f in extract_features(filename, size)})
    logits = [bias[c] + sum(weights[c][b] for b in feats) for c in range(len(LABELS))]
    m = max(logits)
    exps = [math.exp(v - m) for v in logits]
    norm = sum(exps)
    probs = [v / norm for v in exps]
    order = sorted(range(len(LABELS)), key=lambda i: probs[i], reverse=True)
    best = order[0]
    second = order[1] if len(order) > 1 else best
    confidence = probs[best]
    margin = confidence - (probs[second] if second != best else 0.0)
    chosen = LABELS[best] if confidence >= THRESHOLD and margin >= MARGIN else None
    return chosen, LABELS[best], confidence, margin


def write_model(path: str, weights, bias) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as out:
        out.write("ORGANIZER_CLASSIFIER_V1\n")
        out.write("labels\t" + "\t".join(LABELS) + "\n")
        out.write(f"dimension\t{DIMENSION}\n")
        out.write(f"threshold\t{THRESHOLD:.4f}\n")
        out.write(f"margin\t{MARGIN:.4f}\n")
        for c, label in enumerate(LABELS):
            out.write(f"bias\t{label}\t{bias[c]:.7f}\n")
        for c, label in enumerate(LABELS):
            for bucket in range(DIMENSION):
                value = weights[c][bucket]
                if abs(value) >= 0.0001:
                    out.write(f"weight\t{label}\t{bucket}\t{value:.7f}\n")
    print(f"Wrote {path}")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input", default="tools/data/things-filenames.tsv")
    parser.add_argument("--output", default="app/src/main/assets/useful_classifier.tsv")
    parser.add_argument("--verify", action="store_true", help="also run built-in sanity checks")
    args = parser.parse_args()

    samples = build_samples(args.input)
    weights, bias = train(samples)
    write_model(args.output, weights, bias)

    checks = [
        ("app-release.apk", "Installers"),
        ("setup.exe", "Installers"),
        ("script.py", "Code"),
        ("organize.sh", "Code"),
        ("meeting_notes.docx", "Documents"),
        ("notes.txt", "Documents"),
        ("backup.zip", "Archives"),
        ("StudyNotes.apkg", "Archives"),
        ("data.csv", "Data"),
        ("config.json", "Data"),
        ("database.sqlite", "Data"),
    ]
    failed = False
    for name, expected in checks:
        chosen, top, conf, margin = predict(weights, bias, name, 1000)
        print(f"  {name:24s} -> {str(chosen):11s} top={top:11s} p={conf:.3f} margin={margin:.3f}")
        if chosen != expected:
            failed = True
    chosen, top, conf, margin = predict(weights, bias, "mystery.xyz", 1234)
    print(f"  {'mystery.xyz':24s} -> {str(chosen):11s} top={top:11s} p={conf:.3f} margin={margin:.3f}")
    if args.verify and failed:
        print("Model sanity checks failed", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

#!/usr/bin/env python3
"""Verify exact source quotes referenced by SKD Master question/fact JSON files.

Checks every JSON object containing ``sourceFile`` or ``sourceQuote``:
1. ``sourceFile`` must be non-empty and resolve strictly inside ``--sources-dir``.
2. The referenced file must exist and be readable as UTF-8.
3. ``sourceQuote`` must be non-empty and match EXACTLY (case-sensitive) inside
   the source file after whitespace normalization.

Exit codes:
  0  All checked quotes matched (or --self-test caught 100% of planted defects).
  1  One or more quote verification failures (or self-test failed).
  2  Invalid CLI usage.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import tempfile
from dataclasses import dataclass
from pathlib import Path
from typing import Any

WS_RE = re.compile(r"\s+")


@dataclass(frozen=True)
class QuoteIssue:
    location: str
    code: str
    message: str


def normalize_ws(text: str) -> str:
    """Collapse all whitespace sequences (spaces, tabs, newlines, NBSP) to one space."""
    return WS_RE.sub(" ", text).strip()


def _iter_quote_entries(node: Any, file_label: str, path: str = "$"):
    """Yield (location, dict_entry) for objects defining sourceFile or sourceQuote."""
    if isinstance(node, dict):
        if "sourceFile" in node or "sourceQuote" in node:
            item_id = node.get("id")
            loc = f"{file_label}:{item_id}" if isinstance(item_id, str) and item_id.strip() else f"{file_label}:{path}"
            yield loc, node
        for key, value in node.items():
            if isinstance(value, (dict, list)):
                yield from _iter_quote_entries(value, file_label, f"{path}.{key}")
    elif isinstance(node, list):
        for idx, value in enumerate(node):
            yield from _iter_quote_entries(value, file_label, f"{path}[{idx}]")


def _resolve_source_path(sources_root: Path, raw_source_file: str) -> tuple[Path | None, str | None]:
    candidate = raw_source_file.strip()
    if not candidate:
        return None, "sourceFile kosong."
    raw_path = Path(candidate)
    if raw_path.is_absolute():
        return None, f"sourceFile tidak boleh path absolut: '{candidate}'."
    resolved_root = sources_root.resolve()
    resolved_target = (resolved_root / raw_path).resolve()
    try:
        resolved_target.relative_to(resolved_root)
    except ValueError:
        return None, f"sourceFile keluar dari folder sumber: '{candidate}'."
    return resolved_target, None


def verify_paths(sources_dir: Path, targets: list[Path]) -> tuple[int, list[QuoteIssue]]:
    """Verify all JSON files under ``targets`` against files in ``sources_dir``."""
    if not sources_dir.is_dir():
        return 0, [
            QuoteIssue(
                location=str(sources_dir),
                code="SOURCES_DIR_NOT_FOUND",
                message=f"Folder sumber tidak ditemukan: {sources_dir}",
            )
        ]

    json_files: list[Path] = []
    for target in targets:
        if not target.exists():
            return 0, [
                QuoteIssue(
                    location=str(target),
                    code="INPUT_NOT_FOUND",
                    message=f"File/folder input tidak ditemukan: {target}",
                )
            ]
        if target.is_file():
            json_files.append(target)
        elif target.is_dir():
            json_files.extend(sorted(p for p in target.rglob("*.json") if p.is_file()))

    source_cache: dict[Path, str] = {}
    checked = 0
    issues: list[QuoteIssue] = []

    for json_file in json_files:
        try:
            data = json.loads(json_file.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError) as exc:
            issues.append(QuoteIssue(str(json_file), "INVALID_JSON", f"Gagal membaca JSON: {exc}"))
            continue

        for loc, entry in _iter_quote_entries(data, str(json_file)):
            checked += 1
            raw_file = entry.get("sourceFile")
            raw_quote = entry.get("sourceQuote")

            if not isinstance(raw_file, str) or not raw_file.strip():
                issues.append(QuoteIssue(loc, "MISSING_SOURCE_FILE", "Field sourceFile kosong atau bukan string."))
                continue
            if not isinstance(raw_quote, str) or not raw_quote.strip():
                issues.append(QuoteIssue(loc, "MISSING_SOURCE_QUOTE", "Field sourceQuote kosong atau bukan string."))
                continue

            resolved, path_err = _resolve_source_path(sources_dir, raw_file)
            if path_err is not None or resolved is None:
                issues.append(QuoteIssue(loc, "INVALID_SOURCE_PATH", path_err or "Path sumber tidak valid."))
                continue
            if not resolved.is_file():
                issues.append(
                    QuoteIssue(
                        loc,
                        "SOURCE_FILE_NOT_FOUND",
                        f"File sumber '{raw_file}' tidak ditemukan di {sources_dir}.",
                    )
                )
                continue

            norm_source = source_cache.get(resolved)
            if norm_source is None:
                try:
                    norm_source = normalize_ws(resolved.read_text(encoding="utf-8"))
                except OSError as exc:
                    issues.append(QuoteIssue(loc, "SOURCE_READ_ERROR", f"Gagal membaca '{raw_file}': {exc}"))
                    continue
                source_cache[resolved] = norm_source

            norm_quote = normalize_ws(raw_quote)
            if norm_quote not in norm_source:
                issues.append(
                    QuoteIssue(
                        loc,
                        "QUOTE_MISMATCH",
                        f"sourceQuote tidak cocok persis di '{raw_file}': {norm_quote!r}",
                    )
                )

    return checked, issues


def run_self_test() -> int:
    """Plant valid and defective source quotes and verify 100% defect detection."""
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        src_dir = root / "sources"
        src_dir.mkdir()
        (src_dir / "uu_contoh.md").write_text(
            "Pasal 3 ayat 1:\n"
            "Nilai ambang batas kebutuhan umum adalah TWK 65, TIU 80, TKP 166.\n"
            "Durasi ujian SKD adalah 100 menit untuk peserta reguler.\n",
            encoding="utf-8",
        )

        # Case 0: valid quote with different whitespace and line breaks (must pass)
        valid_file = root / "valid.json"
        valid_file.write_text(
            json.dumps(
                {
                    "questions": [
                        {
                            "id": "ok-1",
                            "sourceFile": "uu_contoh.md",
                            "sourceQuote": "Nilai ambang batas\n  kebutuhan umum adalah   TWK 65, TIU 80, TKP 166.",
                        }
                    ]
                },
                ensure_ascii=False,
            ),
            encoding="utf-8",
        )
        ok_checked, ok_issues = verify_paths(src_dir, [valid_file])
        if ok_checked != 1 or ok_issues:
            print(f"SELF-TEST FAIL: valid quote rejected: checked={ok_checked}, issues={ok_issues}")
            return 1

        # Planted defects (every single one MUST be caught with expected code)
        defects = [
            (
                "fake-quote-number",
                {
                    "id": "def-1",
                    "sourceFile": "uu_contoh.md",
                    "sourceQuote": "Nilai ambang batas kebutuhan umum adalah TWK 66, TIU 80, TKP 166.",
                },
                "QUOTE_MISMATCH",
            ),
            (
                "fake-quote-fabricated",
                {
                    "id": "def-2",
                    "sourceFile": "uu_contoh.md",
                    "sourceQuote": "Durasi ujian SKD adalah 120 menit untuk semua peserta.",
                },
                "QUOTE_MISMATCH",
            ),
            (
                "missing-source-file",
                {
                    "id": "def-3",
                    "sourceFile": "tidak_ada.md",
                    "sourceQuote": "Nilai ambang batas kebutuhan umum adalah TWK 65.",
                },
                "SOURCE_FILE_NOT_FOUND",
            ),
            (
                "empty-quote",
                {
                    "id": "def-4",
                    "sourceFile": "uu_contoh.md",
                    "sourceQuote": "   ",
                },
                "MISSING_SOURCE_QUOTE",
            ),
            (
                "path-traversal",
                {
                    "id": "def-5",
                    "sourceFile": "../outside.md",
                    "sourceQuote": "Durasi ujian SKD adalah 100 menit.",
                },
                "INVALID_SOURCE_PATH",
            ),
        ]

        caught = 0
        for name, item, expected_code in defects:
            defect_file = root / f"{name}.json"
            defect_file.write_text(json.dumps({"questions": [item]}, ensure_ascii=False), encoding="utf-8")
            _, found = verify_paths(src_dir, [defect_file])
            codes = {i.code for i in found}
            if expected_code in codes:
                caught += 1
                print(f"  [PASS] {name} -> {expected_code}")
            else:
                print(f"  [FAIL] {name} -> expected {expected_code}, got {sorted(codes)}")

        total = len(defects)
        pct = (caught * 100) // total if total else 0
        print(f"SELF-TEST SUMMARY: valid=PASS, defects_caught={caught}/{total} ({pct}%)")
        return 0 if caught == total else 1


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Verifikasi kecocokan persis sourceQuote terhadap berkas sumber resmi."
    )
    parser.add_argument(
        "--sources-dir",
        type=Path,
        default=Path("content/sources"),
        help="Folder berkas sumber resmi (default: content/sources).",
    )
    parser.add_argument(
        "--self-test",
        action="store_true",
        help="Jalankan uji mandiri dengan kutipan palsu dan pastikan 100%% tertangkap.",
    )
    parser.add_argument(
        "inputs",
        nargs="*",
        type=Path,
        help="File atau folder JSON soal/kutipan yang akan diperiksa.",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)

    if args.self_test:
        return run_self_test()

    targets = args.inputs
    if not targets:
        print("Error: sebutkan minimal satu file atau folder JSON, atau gunakan --self-test.", file=sys.stderr)
        return 2

    checked, issues = verify_paths(args.sources_dir, targets)
    for issue in issues:
        print(f"[{issue.code}] {issue.location}: {issue.message}")

    if issues:
        print(f"FAILED: checked={checked} quotes, issues={len(issues)}")
        return 1

    print(f"OK: checked={checked} quotes, issues=0")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""Fetch the pinned Vazirmatn release used by MRM Server.

The font binaries are deliberately not committed: the repository's
push route cannot carry binary files. CI runs this script before the
Android build, verifies the official release archive by size and
SHA-256, then extracts only the four weights the app uses plus the
OFL licence into generated resource/asset locations (gitignored).

If the generated resources are absent in a local build, the app falls
back to the system sans-serif at runtime instead of failing to compile.
CI must not silently use that fallback: a download or checksum failure
fails this script, and therefore the build.
"""

from __future__ import annotations

import hashlib
import io
import os
import pathlib
import sys
import tempfile
import time
import urllib.error
import urllib.request
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent

VAZIRMATN_VERSION = "v33.003"
ARCHIVE_NAME = "vazirmatn-v33.003.zip"
ARCHIVE_URL = (
    "https://github.com/rastikerdar/vazirmatn/releases/download/"
    "v33.003/vazirmatn-v33.003.zip"
)
# Corroborated against the FreeBSD ports distinfo and the Fedora/Alma
# packaging SHA-512 for the same official archive.
ARCHIVE_SIZE = 13_047_191
ARCHIVE_SHA256 = (
    "0a9afd41967e6f57096a56a181a23f81a2b999b62f1f2a4e4b26736580854fdb"
)

# Archive member basename -> generated Android resource file.
FONT_FILES = {
    "Vazirmatn-Regular.ttf": "vazirmatn_regular.ttf",
    "Vazirmatn-Medium.ttf": "vazirmatn_medium.ttf",
    "Vazirmatn-SemiBold.ttf": "vazirmatn_semibold.ttf",
    "Vazirmatn-Bold.ttf": "vazirmatn_bold.ttf",
}
FONT_DIR = ROOT / "app/src/main/res/font"
LICENCE_PATH = ROOT / "app/src/main/assets/licenses/Vazirmatn-OFL.txt"

MAX_ARCHIVE_BYTES = 20 * 1024 * 1024
MAX_FONT_BYTES = 2 * 1024 * 1024
MAX_LICENCE_BYTES = 256 * 1024
TTF_MAGICS = (b"\x00\x01\x00\x00", b"true", b"OTTO", b"ttcf")


class FetchError(RuntimeError):
    pass


def _sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def download_archive(
    url: str = ARCHIVE_URL,
    expected_size: int = ARCHIVE_SIZE,
    expected_sha256: str = ARCHIVE_SHA256,
    attempts: int = 3,
) -> bytes:
    """Download the pinned archive; checksum mismatch is never retried."""
    last_error: Exception | None = None
    for attempt in range(1, attempts + 1):
        try:
            request = urllib.request.Request(
                url,
                headers={"User-Agent": "MRM-Server-CI/1.0.1"},
            )
            with urllib.request.urlopen(request, timeout=45) as response:
                data = response.read(MAX_ARCHIVE_BYTES + 1)
        except (urllib.error.URLError, TimeoutError, OSError) as error:
            last_error = error
            if attempt < attempts:
                time.sleep(2 * attempt)
                continue
            break

        if len(data) > MAX_ARCHIVE_BYTES:
            raise FetchError("Vazirmatn archive is unexpectedly large")
        if len(data) != expected_size:
            raise FetchError(
                f"Vazirmatn archive size mismatch: got {len(data)}, "
                f"expected {expected_size}"
            )
        digest = _sha256(data)
        if digest != expected_sha256:
            raise FetchError(
                "Vazirmatn archive SHA-256 mismatch: "
                f"got {digest}, expected {expected_sha256}"
            )
        return data

    raise FetchError(f"could not download Vazirmatn archive: {last_error}")


def _safe_members(
    archive: zipfile.ZipFile,
) -> dict[str, list[zipfile.ZipInfo]]:
    """Index regular files by basename, rejecting unsafe zip entries."""
    by_basename: dict[str, list[zipfile.ZipInfo]] = {}
    for info in archive.infolist():
        name = info.filename.replace("\\", "/")
        parts = [part for part in name.split("/") if part not in ("", ".")]
        if (
            name.startswith("/")
            or ".." in parts
            or (parts and ":" in parts[0])
        ):
            raise FetchError(f"unsafe path in Vazirmatn archive: {info.filename}")
        # Unix symlink entries carry the file type in external_attr.
        if (info.external_attr >> 16) & 0o170000 == 0o120000:
            raise FetchError(f"symlink in Vazirmatn archive: {info.filename}")
        if info.is_dir():
            continue
        by_basename.setdefault(pathlib.PurePosixPath(name).name, []).append(info)
    return by_basename


def _pick_member(
    by_basename: dict[str, list[zipfile.ZipInfo]],
    basename: str,
    preferred_suffix: str,
) -> zipfile.ZipInfo:
    candidates = by_basename.get(basename, [])
    if not candidates:
        raise FetchError(f"{basename} missing from Vazirmatn archive")
    preferred = [
        info
        for info in candidates
        if info.filename.replace("\\", "/").endswith(preferred_suffix)
    ]
    if len(preferred) == 1:
        return preferred[0]
    if len(candidates) == 1:
        return candidates[0]
    raise FetchError(f"ambiguous {basename} entries in Vazirmatn archive")


def _read_member(
    archive: zipfile.ZipFile,
    info: zipfile.ZipInfo,
    max_bytes: int,
) -> bytes:
    if info.file_size > max_bytes:
        raise FetchError(f"{info.filename} is unexpectedly large")
    data = archive.read(info)
    if len(data) != info.file_size or len(data) > max_bytes:
        raise FetchError(f"{info.filename} could not be read completely")
    return data


def _write_atomic(path: pathlib.Path, data: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, temp_name = tempfile.mkstemp(
        prefix=f".{path.name}.", dir=str(path.parent)
    )
    try:
        with os.fdopen(fd, "wb") as handle:
            handle.write(data)
        os.replace(temp_name, path)
    except BaseException:
        try:
            os.unlink(temp_name)
        except OSError:
            pass
        raise


def extract_fonts(
    archive_data: bytes,
    font_dir: pathlib.Path = FONT_DIR,
    licence_path: pathlib.Path = LICENCE_PATH,
) -> list[pathlib.Path]:
    """Extract only the four used weights and the OFL licence."""
    try:
        archive = zipfile.ZipFile(io.BytesIO(archive_data))
    except zipfile.BadZipFile as error:
        raise FetchError("Vazirmatn download is not a valid zip archive") from error

    with archive:
        by_basename = _safe_members(archive)
        outputs: list[tuple[pathlib.Path, bytes]] = []
        for archive_name, resource_name in FONT_FILES.items():
            info = _pick_member(
                by_basename,
                archive_name,
                f"fonts/ttf/{archive_name}",
            )
            data = _read_member(archive, info, MAX_FONT_BYTES)
            if len(data) < 50_000 or not data.startswith(TTF_MAGICS):
                raise FetchError(f"{archive_name} is not a valid TTF font")
            outputs.append((font_dir / resource_name, data))

        licence_info = _pick_member(by_basename, "OFL.txt", "OFL.txt")
        licence = _read_member(archive, licence_info, MAX_LICENCE_BYTES)
        if b"SIL OPEN FONT LICENSE" not in licence:
            raise FetchError("OFL.txt in Vazirmatn archive is not the OFL licence")
        outputs.append((licence_path, licence))

    # Validate everything before replacing any generated file, so a bad
    # archive cannot leave a half-updated font family behind.
    for path, data in outputs:
        _write_atomic(path, data)
    return [path for path, _ in outputs]


def check_existing(
    font_dir: pathlib.Path = FONT_DIR,
    licence_path: pathlib.Path = LICENCE_PATH,
) -> list[pathlib.Path]:
    paths = [font_dir / name for name in FONT_FILES.values()]
    for path in paths:
        if not path.is_file():
            raise FetchError(f"generated Vazirmatn font missing: {path}")
        data = path.read_bytes()
        if len(data) < 50_000 or not data.startswith(TTF_MAGICS):
            raise FetchError(f"generated Vazirmatn font is invalid: {path}")
    if not licence_path.is_file() or b"SIL OPEN FONT LICENSE" not in licence_path.read_bytes():
        raise FetchError(f"generated Vazirmatn licence missing/invalid: {licence_path}")
    return paths + [licence_path]


def main(argv: list[str]) -> int:
    try:
        if argv == ["--check-existing"]:
            paths = check_existing()
        elif argv:
            print(
                "usage: fetch_vazirmatn.py [--check-existing]",
                file=sys.stderr,
            )
            return 2
        else:
            paths = extract_fonts(download_archive())
            check_existing()
    except FetchError as error:
        print(f"error: {error}", file=sys.stderr)
        return 1

    for path in paths:
        print(f"Vazirmatn {VAZIRMATN_VERSION}: {path.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))

#!/usr/bin/env python3
"""Jaga semua yang ikut berubah saat rilis tetap sama: app, catatan rilis, README, situs, privasi, MEMORY.

release.py isi      tulis versi, tanggal, ukuran APK, dan jumlah unduhan di README, situs, dan MEMORY, lalu periksa
release.py cek      periksa saja, sebelum rilis
release.py tayang   setelah rilis: bandingkan GitHub Releases, main, dan situs dengan isi repo ini

Sumbernya: versionName di app/build.gradle.kts dan catatan rilis versi itu. Exit 1 bila ada yang belum sama.
"""
import html
import json
import pathlib
import re
import subprocess
import sys
import tempfile
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
REPO = "wahyurama-creator/Ridecomp"
SITE = "https://ridecomp.ai.id/"
ID = "Januari Februari Maret April Mei Juni Juli Agustus September Oktober November Desember".split()
EN = "January February March April May June July August September October November December".split()
# Nama yang dipakai kebijakan privasi untuk domain di SEC-NET-03; domain lain harus disebut apa adanya.
PRIVACY_NAMES = {"www.strava.com": "Strava", "api-v3.strava.com": "Strava", "www.googleapis.com": "Google Drive", "github.com": "GitHub"}
bad = []


def read(path):
    return (ROOT / path).read_text(encoding="utf-8")


def run(*command):
    return subprocess.run(command, cwd=ROOT, capture_output=True, text=True)


def gh(path):
    result = run("gh", "api", f"repos/{REPO}/{path}")
    if result.returncode:
        sys.exit(f"gh api {path}: {result.stderr.strip()}")
    return json.loads(result.stdout)


def live(path):
    request = urllib.request.Request(f"{SITE}{path}", headers={"Cache-Control": "no-cache"})
    return urllib.request.urlopen(request, timeout=30).read().decode()


def need(ok, problem):
    if not ok:
        bad.append(problem)


gradle = read("app/build.gradle.kts")
version = re.search(r'versionName = "([^"]+)"', gradle)[1]
code = int(re.search(r"versionCode = (\d+)", gradle)[1])
notes_path = f"docs/releases/RELEASE-NOTES-{version}.md"
if not (ROOT / notes_path).exists():
    sys.exit(f"{notes_path} belum ada")
notes = read(notes_path)
date = re.search(r"Tanggal:\*\* (\d{4}-\d\d-\d\d)", notes)[1]
year, month, dayno = map(int, date.split("-"))
schema = re.search(r"const val VERSION = (\d+)", read("data/src/main/kotlin/com/ridecomp/data/db/RideCompDatabase.kt"))[1]


def filled(releases):
    """isi README, halaman situs, dan MEMORY yang seharusnya, per file"""
    apks = [a for r in releases for a in r["assets"] if a["name"].endswith(".apk")]
    total = sum(a["download_count"] for a in apks) // 100 * 100
    sizes = [a["size"] for a in apks if a["name"] == f"RideComp-{version}.apk"]
    built = ROOT / "app/build/outputs/apk/release"
    about = built / "output-metadata.json"
    is_built = about.exists() and f'"versionName": "{version}"' in about.read_text()
    size = sizes[0] if sizes else (built / "app-universal-release.apk").stat().st_size if is_built else None
    need(size, f"APK rilis {version} belum dibuat, ukurannya belum diketahui")
    dot = f"{total:,}".replace(",", ".")
    edits = {
        "README.md": [
            (r"APK_downloads-[\d.]+k", f"APK_downloads-{total / 1000:.1f}k"),
            (r"More than [\d,]+ APK downloads", f"More than {total:,} APK downloads"),
            (r"Downloaded more than [\d,]+ times(.*?), \d+ \w+ \d{4}\)", rf"Downloaded more than {total:,} times\1, {dayno} {EN[month - 1]} {year})"),
        ],
        "site/page.html": [
            (r"(<[^>]* data-ver>)[\d.]+", rf"\g<1>{version}"),
            (r"download/v[\d.]+/RideComp-\d+\.\d+\.\d+", f"download/v{version}/RideComp-{version}"),
            (r'(<span lang="id" data-dl>)[\d.]+', rf"\g<1>{dot}"),
            (r'(<span lang="en" data-dl>)[\d,]+', rf"\g<1>{total:,}"),
            (r'data-date="[\d-]+">[^<]+', f'data-date="{date}">{dayno} {ID[month - 1]} {year}'),
        ] + ([(r"( data-size>)\d+", rf"\g<1>{round(size / 1e6)}")] if size else []),
        "site/install.html": [
            (r"download/v[\d.]+/RideComp-\d+\.\d+\.\d+", f"download/v{version}/RideComp-{version}"),
            (r"( data-size>)\d+", rf"\g<1>{round(size / 1e6)}"),
        ] if size else [],
        "docs/MEMORY.md": [
            (r"(khusus rilis stabil, sekarang di )\d+\.\d+\.\d+", rf"\g<1>{version}"),
            (r"(\*\*Rilis terakhir:\*\* )\S+ \(beta\), [\d-]+, skema DB v\d+", rf"\g<1>{version} (beta), {date}, skema DB v{schema}"),
            (r"\[Release notes\]\(releases/RELEASE-NOTES-[\d.]+\.md\)", f"[Release notes](releases/RELEASE-NOTES-{version}.md)"),
        ],
    }
    result = {}
    for path, pairs in edits.items():
        text = read(path)
        for pattern, new in pairs:
            text, count = re.subn(pattern, new, text)
            need(count, f"{path}: tidak ada lagi tulisan yang cocok dengan {pattern}")
        result[path] = text
    return result


def check_repo(releases):
    for path, text in filled(releases).items():
        old, new = read(path).splitlines(), text.splitlines()
        lines = [str(i + 1) for i, (a, b) in enumerate(zip(old, new)) if a != b]
        need(not lines, f"{path} belum sama dengan {version}, baris {', '.join(lines)}: jalankan release.py isi")
    major, minor, patch = map(int, version.split("."))
    need(code == major * 1000 + minor * 10 + patch, f"versionCode {code} tidak cocok dengan {version}")
    format_check = run(sys.executable, "scripts/check-release-notes.py", notes_path)
    need(format_check.returncode == 0, f"{notes_path}: {format_check.stdout.strip()}")
    roadmap = json.loads(read("site/roadmap.json"))
    need(any(r["v"] == version for r in roadmap["releases"]), f"site/roadmap.json belum punya {version}")
    privacy = read("docs/releases/PRIVACY.md")
    row = re.search(r"^\| SEC-NET-03 .*$", read("docs/core/11-SECURITY-RULES.md"), re.M)[0]
    for domain in re.findall(r"`([a-z0-9-]+(?:\.[a-z0-9-]+)+)`", row):
        need(f"{PRIVACY_NAMES.get(domain, domain)}" in privacy, f"docs/releases/PRIVACY.md belum menyebut {domain}")
    site_pages()


def site_pages():
    """halaman situs yang dibuat dari repo ini, per alamat"""
    with tempfile.TemporaryDirectory() as folder:
        build = run(sys.executable, "site/build.py", folder)
        need(build.returncode == 0, f"site/build.py gagal: {(build.stderr or build.stdout).strip()[-200:]}")
        return {str(p.relative_to(folder)): p.read_text() for p in pathlib.Path(folder).rglob("*.html")}


def words(text):
    return " ".join(re.findall(r"\w+", html.unescape(re.sub(r"<[^>]+>", " ", text))))


def check_live(releases):
    release = next((r for r in releases if r["tag_name"] == f"v{version}"), None)
    need(release and not release["draft"], f"GitHub Releases belum punya v{version}")
    if release:
        names = {a["name"]: a for a in release["assets"]}
        apks = [f"RideComp-{version}{abi}.apk" for abi in ("", "-arm64-v8a", "-armeabi-v7a")]
        for name in [*apks, "SHA256SUMS.txt", "PRIVACY.md"]:
            need(name in names, f"rilis v{version} tidak punya {name}")
        sums = run("gh", "release", "download", f"v{version}", "-R", REPO, "-p", "SHA256SUMS.txt", "-O", "-").stdout
        for name in apks:
            digest = (names.get(name, {}).get("digest") or "").removeprefix("sha256:")
            need(digest and f"{digest}  {name}" in sums, f"SHA-256 {name} tidak sama dengan SHA256SUMS.txt")
        need(release["body"].split() == notes.split(), f"isi rilis di GitHub tidak sama dengan {notes_path}")
        need(gh("releases/latest")["tag_name"] == f"v{version}", f"GitHub belum menandai v{version} sebagai Latest")
    run("git", "fetch", "-q", "origin", "main")
    for path in ("app/build.gradle.kts", "README.md", notes_path):
        need(run("git", "show", f"origin/main:{path}").stdout == read(path), f"{path} di main tidak sama")
    need(f'"tag_name":"v{version}"' in live("releases.js"), "releases.js di situs belum baru: jalankan scripts/update-site-releases.sh")
    for page, text in site_pages().items():
        need(live(page) == text, f"{page} di situs belum sama dengan site/")
    page = words(live("privacy.html"))
    policy = re.sub(r"\]\([^)]*\)", "]", read("docs/releases/PRIVACY.md"))
    missing = [line for line in map(words, re.findall(r"^[^#\n].*", policy, re.M)) if line not in page]
    need(not missing, f"privacy.html di situs belum sama dengan PRIVACY.md, {len(missing)} baris: {missing[0][:70] if missing else ''}")


mode = sys.argv[1] if len(sys.argv) == 2 else ""
if mode not in ("isi", "cek", "tayang"):
    sys.exit(__doc__)
releases = gh("releases?per_page=100")
if mode == "isi":
    for path, text in filled(releases).items():
        (ROOT / path).write_text(text, encoding="utf-8")
    bad.clear()
check_live(releases) if mode == "tayang" else check_repo(releases)
print("\n".join(f"- {problem}" for problem in bad) if bad else f"{version} ({mode}): semua sama")
sys.exit(1 if bad else 0)

#!/usr/bin/env python3
"""Private Hostinger release manager. Never handles passwords or payment secrets."""
import argparse
import contextlib
import fcntl
import hashlib
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import sqlite3
import stat
import tarfile
import tempfile
import time

MAX_ARCHIVE = 64 * 1024**2
MAX_EXPANDED = 256 * 1024**2
MAX_MEMBERS = 20_000
ID = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._-]{0,79}$")
SHA = re.compile(r"^[a-f0-9]{64}$")
FORBIDDEN = {".git", ".env", "secrets", "credentials", "private", "__pycache__", ".ssh"}

def check_id(value):
    if not ID.fullmatch(value) or value in {".", ".."}:
        raise ValueError("invalid release ID")
    return value

def private_dir(p):
    p = Path(p).absolute()
    p.mkdir(parents=True, exist_ok=True, mode=0o700)
    if p.is_symlink() or not p.is_dir() or p.stat().st_uid != os.getuid() or p.stat().st_mode & 0o077:
        raise ValueError("directory must be private, owned by current user, and not a symlink")
    return p

def regular(p):
    p = Path(p)
    if p.is_symlink() or not p.is_file():
        raise ValueError("expected regular file")
    return p

def digest(p):
    h = hashlib.sha256()
    with regular(p).open("rb") as f:
        for b in iter(lambda: f.read(1024*1024), b""):
            h.update(b)
    return h.hexdigest()

@contextlib.contextmanager
def locked(root):
    root = private_dir(root)
    fd = os.open(root / ".release.lock", os.O_CREAT | os.O_RDWR | os.O_NOFOLLOW, 0o600)
    with os.fdopen(fd, "w") as f:
        fcntl.flock(f, fcntl.LOCK_EX)
        yield root

# Only these reviewed, non-secret source files may appear under private/.
PREMIUM_SOURCE = {
    "server/premium/private/core.php",
    "server/premium/private/config.example.php",
    "server/premium/private/pix-admin.php",
}
def path_for(name, is_directory=False):
    if not name or "\\" in name or "\x00" in name or name.startswith("/"):
        raise ValueError("unsafe archive path")
    parts = PurePosixPath(name).parts
    normalized = "/".join(parts)
    if normalized == "server/premium/private" and is_directory:
        return Path(*parts)
    if normalized in PREMIUM_SOURCE and not is_directory:
        return Path(*parts)
    if not parts or any(p in {"..", "."} or p.lower() in FORBIDDEN or
                       p.lower().startswith(".env.") or p.lower().endswith((".pem", ".key", ".jks", ".keystore", ".sqlite", ".sqlite3", ".db"))
                       for p in parts):
        raise ValueError("unsafe or private archive member")
    return Path(*parts)

def extract(package, dest):
    package = regular(package)
    if package.stat().st_size > MAX_ARCHIVE:
        raise ValueError("compressed archive too large")
    seen = set()
    total = 0
    with tarfile.open(package, "r:gz") as tar:
        for count, m in enumerate(tar, 1):
            if count > MAX_MEMBERS:
                raise ValueError("too many archive members")
            if m.isdir() and m.name in {".", "./"}:
                continue
            rel = path_for(m.name, m.isdir())
            if rel in seen:
                raise ValueError("duplicate archive member")
            seen.add(rel)
            if m.isdir():
                (dest / rel).mkdir(parents=True, exist_ok=True, mode=0o700)
                continue
            if not m.isfile() or m.size < 0 or getattr(m, "sparse", None):
                raise ValueError("only ordinary files and directories allowed")
            total += m.size
            if total > MAX_EXPANDED:
                raise ValueError("expanded archive exceeds limit")
            target = dest / rel
            target.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
            with tar.extractfile(m) as source, target.open("xb") as out:
                remaining = m.size
                while remaining:
                    data = source.read(min(remaining, 1024*1024))
                    if not data:
                        raise ValueError("truncated archive member")
                    out.write(data)
                    remaining -= len(data)
                out.flush()
                os.fsync(out.fileno())
            target.chmod(0o600)  # never trust archived permissions
    if not any(p.is_file() for p in dest.rglob("*")):
        raise ValueError("empty release")

def stage(root, package, expected_sha, release_id):
    if not SHA.fullmatch(expected_sha):
        raise ValueError("invalid SHA-256")
    check_id(release_id)
    with locked(root) as root:
        releases = private_dir(root / "releases")
        target = releases / release_id
        if target.exists() or target.is_symlink():
            raise ValueError("release already exists")
        # A private snapshot prevents changing the package after checksum verification.
        with tempfile.TemporaryDirectory(prefix=".stage-", dir=root) as work:
            snapshot = Path(work) / "package.tar.gz"
            src = regular(package)
            if src.stat().st_size > MAX_ARCHIVE:
                raise ValueError("compressed archive too large")
            with src.open("rb") as inp, snapshot.open("xb") as out:
                copied = 0
                while True:
                    data = inp.read(1024*1024)
                    if not data:
                        break
                    copied += len(data)
                    if copied > MAX_ARCHIVE:
                        raise ValueError("compressed archive too large")
                    out.write(data)
            if digest(snapshot) != expected_sha:
                raise ValueError("package checksum mismatch")
            dest = Path(work) / "files"
            dest.mkdir(mode=0o700)
            extract(snapshot, dest)
            os.rename(dest, target)
        return target

def read_link(root, name):
    p = root / name
    if not p.is_symlink():
        if p.exists():
            raise ValueError("release pointer is not a symlink")
        return None
    target = PurePosixPath(os.readlink(p))
    if len(target.parts) != 2 or target.parts[0] != "releases":
        raise ValueError("invalid release pointer")
    release = check_id(target.parts[1])
    d = root / "releases" / release
    if d.is_symlink() or not d.is_dir():
        raise ValueError("invalid release directory")
    return release

def set_link(root, name, release):
    check_id(release)
    if (root / name).exists() and not (root / name).is_symlink():
        raise ValueError("refusing to overwrite non-symlink")
    with tempfile.TemporaryDirectory(prefix=".pointer-", dir=root) as work:
        link = Path(work) / "link"
        os.symlink("releases/" + release, link)
        os.replace(link, root / name)

def db_backup(source, backup_dir):
    source = regular(source).resolve()
    backup_dir = private_dir(backup_dir)
    fd, tmp = tempfile.mkstemp(prefix=".backup-", suffix=".sqlite", dir=backup_dir)
    os.close(fd)
    tmp = Path(tmp)
    try:
        with contextlib.closing(sqlite3.connect(source.as_uri() + "?mode=ro", uri=True, timeout=10)) as src, contextlib.closing(sqlite3.connect(tmp)) as dst:
            src.backup(dst)
            if dst.execute("PRAGMA quick_check").fetchone() != ("ok",):
                raise ValueError("backup failed SQLite integrity check")
        name = time.strftime("%Y%m%dT%H%M%SZ", time.gmtime()) + "-" + str(time.time_ns()) + "-" + digest(tmp)[:12] + ".sqlite"
        dest = backup_dir / name
        if dest.exists():
            raise ValueError("backup already exists")
        os.rename(tmp, dest)
        return dest
    finally:
        tmp.unlink(missing_ok=True)

def restore_candidate(backup, output):
    # Never overwrite a live database: verify and restore into a new private file.
    backup = regular(backup).resolve()
    output = Path(output).absolute()
    private_dir(output.parent)
    fd = os.open(output, os.O_CREAT | os.O_EXCL | os.O_WRONLY | os.O_NOFOLLOW, 0o600)
    os.close(fd)
    try:
        with contextlib.closing(sqlite3.connect(backup.as_uri() + "?mode=ro", uri=True)) as src, contextlib.closing(sqlite3.connect(output)) as dst:
            src.backup(dst)
            if dst.execute("PRAGMA integrity_check").fetchone() != ("ok",):
                raise ValueError("restore failed SQLite integrity check")
        return output
    except BaseException:
        output.unlink(missing_ok=True)
        raise

BACKUP_NAME = re.compile(r"^[0-9]{8}T[0-9]{6}Z-[0-9]+-([a-f0-9]{12})\.sqlite$")
def backup_cycle(database, backup_dir, keep=14):
    """Cron-friendly snapshot, restore drill and bounded retention of managed backups.
    No production database is replaced; unrelated files are never removed.
    """
    if not isinstance(keep,int) or not 2 <= keep <= 365:
        raise ValueError("keep must be between 2 and 365")
    with locked(backup_dir) as root:
        new = db_backup(database, root)
        with tempfile.TemporaryDirectory(prefix=".restore-drill-", dir=root) as work:
            # TemporaryDirectory is private; a complete restore tests readability.
            restore_candidate(new, Path(work) / "candidate.sqlite")
        managed = []
        for file in root.iterdir():
            match = BACKUP_NAME.fullmatch(file.name)
            if match and not file.is_symlink() and file.is_file():
                if digest(file).startswith(match.group(1)):
                    managed.append(file)
        managed.sort(key=lambda p: p.name, reverse=True)
        for old in managed[keep:]:
            if old != new:
                old.unlink()
        return new

def activate(root, release, database=None, backup_dir=None):
    check_id(release)
    with locked(root) as root:
        target = root / "releases" / release
        if target.is_symlink() or not target.is_dir():
            raise ValueError("release not staged")
        current = read_link(root, "current")
        read_link(root, "previous")
        if current == release:
            return release
        if bool(database) != bool(backup_dir):
            raise ValueError("both database and backup_dir are required for database backup")
        if database:
            db_backup(database, backup_dir)
        if current:
            set_link(root, "previous", current)
        set_link(root, "current", release)
        return release

def rollback(root, database=None, backup_dir=None):
    with locked(root) as root:
        current = read_link(root, "current")
        previous = read_link(root, "previous")
        if not current or not previous or current == previous:
            raise ValueError("no distinct previous release")
        if bool(database) != bool(backup_dir):
            raise ValueError("both database and backup_dir required")
        if database:
            db_backup(database, backup_dir)
        set_link(root, "current", previous)
        set_link(root, "previous", current)
        return previous

def main():
    p = argparse.ArgumentParser(description=__doc__)
    sub = p.add_subparsers(dest="command", required=True)
    s = sub.add_parser("stage")
    s.add_argument("--root", required=True); s.add_argument("--package", required=True)
    s.add_argument("--sha256", required=True); s.add_argument("--release", required=True)
    a = sub.add_parser("activate"); a.add_argument("--root", required=True); a.add_argument("--release", required=True)
    r = sub.add_parser("rollback"); r.add_argument("--root", required=True)
    for parser in (a, r):
        parser.add_argument("--database"); parser.add_argument("--backup-dir")
    b = sub.add_parser("backup"); b.add_argument("--database", required=True); b.add_argument("--backup-dir", required=True)
    m = sub.add_parser("backup-cycle"); m.add_argument("--database", required=True); m.add_argument("--backup-dir", required=True); m.add_argument("--keep",type=int,default=14)
    c = sub.add_parser("restore-candidate"); c.add_argument("--backup", required=True); c.add_argument("--output", required=True)
    arg = p.parse_args()
    if arg.command == "stage": print(stage(arg.root, arg.package, arg.sha256, arg.release))
    elif arg.command == "activate": print(activate(arg.root, arg.release, arg.database, arg.backup_dir))
    elif arg.command == "rollback": print(rollback(arg.root, arg.database, arg.backup_dir))
    elif arg.command == "backup": print(db_backup(arg.database, arg.backup_dir))
    elif arg.command == "backup-cycle": print(backup_cycle(arg.database,arg.backup_dir,arg.keep))
    else: print(restore_candidate(arg.backup, arg.output))

if __name__ == "__main__":
    main()

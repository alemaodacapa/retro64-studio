import hashlib
import io
from pathlib import Path
import sqlite3
import tarfile
import tempfile
import unittest
from ops import release

class ReleaseTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name) / "private"
        self.package = Path(self.tmp.name) / "api.tar.gz"
    def tearDown(self):
        self.tmp.cleanup()
    def make(self, items):
        with tarfile.open(self.package, "w:gz") as tf:
            for name, body, typ in items:
                t = tarfile.TarInfo(name); t.type = typ
                if typ in (tarfile.SYMTYPE, tarfile.LNKTYPE): t.linkname = "../../outside"
                elif typ == tarfile.REGTYPE: t.size = len(body)
                tf.addfile(t, io.BytesIO(body) if typ == tarfile.REGTYPE else None)
        return hashlib.sha256(self.package.read_bytes()).hexdigest()
    def stage(self, version, body=b"test"):
        digest = self.make([("api/index.php", body, tarfile.REGTYPE)])
        return release.stage(self.root, self.package, digest, version)
    def test_revision_and_rollback(self):
        self.stage("v1", b"one")
        release.activate(self.root, "v1")
        self.stage("v2", b"two")
        release.activate(self.root, "v2")
        self.assertEqual((self.root / "current/api/index.php").read_bytes(), b"two")
        self.assertEqual(release.rollback(self.root), "v1")
        self.assertEqual((self.root / "current/api/index.php").read_bytes(), b"one")
    def test_sha_mismatch_and_duplicate_release(self):
        self.make([("file", b"x", tarfile.REGTYPE)])
        with self.assertRaises(ValueError): release.stage(self.root, self.package, "0"*64, "invalid")
        self.stage("same")
        with self.assertRaises(ValueError): self.stage("same", b"overwritten")
    def test_archive_attacks(self):
        for i, (name, typ) in enumerate([("../outside", tarfile.REGTYPE), ("/absolute", tarfile.REGTYPE),
          ("api/link", tarfile.SYMTYPE), ("api/hard", tarfile.LNKTYPE), ("api/pipe", tarfile.FIFOTYPE),
          ("api/.env", tarfile.REGTYPE), ("api/secret.pem", tarfile.REGTYPE),
          ("api/data.sqlite", tarfile.REGTYPE), ("api\\evil", tarfile.REGTYPE)]):
            with self.subTest(name=name):
                sha = self.make([(name,b"x",typ)])
                with self.assertRaises(ValueError): release.stage(self.root, self.package, sha, f"fail{i}")
                self.assertFalse((self.root / "releases" / f"fail{i}").exists())
    def test_premium_source_allowlist(self):
        sha = self.make([
            ("server/premium/private", b"", tarfile.DIRTYPE),
            ("server/premium/private/core.php", b"<?php", tarfile.REGTYPE),
            ("server/premium/private/config.example.php", b"<?php", tarfile.REGTYPE),
            ("server/premium/private/pix-admin.php", b"<?php", tarfile.REGTYPE),
            ("server/premium/public/index.php", b"<?php", tarfile.REGTYPE),
        ])
        staged = release.stage(self.root,self.package,sha,"premium-source")
        self.assertTrue((staged / "server/premium/private/core.php").is_file())
        for i, name in enumerate(["server/premium/private/config.php",
            "server/premium/private/.env", "server/premium/private/secret.json",
            "other/private/core.php"]):
            sha = self.make([(name,b"secret",tarfile.REGTYPE)])
            with self.assertRaises(ValueError): release.stage(self.root,self.package,sha,f"private{i}")
    def test_duplicate_member_rejected(self):
        sha = self.make([("a",b"1",tarfile.REGTYPE),("a",b"2",tarfile.REGTYPE)])
        with self.assertRaises(ValueError): release.stage(self.root, self.package, sha,"duplicate")
    def test_backup_cycle_retention_and_restore(self):
        db = Path(self.tmp.name) / "app.sqlite"
        with sqlite3.connect(db) as c:
            c.execute("CREATE TABLE sample (n INTEGER)")
            c.execute("INSERT INTO sample VALUES(1)")
        bd = release.private_dir(self.root / "daily")
        unrelated = bd / "manual-backup.sqlite"
        unrelated.write_bytes(b"do not delete")
        snapshots = [release.backup_cycle(db, bd, 2) for _ in range(3)]
        self.assertFalse(snapshots[0].exists())
        self.assertTrue(snapshots[1].exists())
        self.assertTrue(snapshots[2].exists())
        self.assertEqual(unrelated.read_bytes(), b"do not delete")
        with sqlite3.connect(snapshots[2]) as c:
            self.assertEqual(c.execute("SELECT n FROM sample").fetchone(),(1,))
        with self.assertRaises(ValueError): release.backup_cycle(db,bd,1)
    def test_sqlite_backup_restore_and_pre_activation_backup(self):
        db = Path(self.tmp.name) / "app.sqlite"
        with sqlite3.connect(db) as c:
            c.execute("CREATE TABLE sample (n INTEGER)"); c.execute("INSERT INTO sample VALUES(7)")
        self.stage("v1")
        bd = self.root / "backups"
        release.activate(self.root,"v1",db,bd)
        backups = list(bd.glob("*.sqlite"))
        self.assertEqual(len(backups),1)
        with sqlite3.connect(db) as c: c.execute("UPDATE sample SET n=99")
        restored = release.restore_candidate(backups[0],bd / "restored.sqlite")
        with sqlite3.connect(restored) as c: self.assertEqual(c.execute("SELECT n FROM sample").fetchone(),(7,))
        with sqlite3.connect(db) as c: self.assertEqual(c.execute("SELECT n FROM sample").fetchone(),(99,))
        with self.assertRaises(FileExistsError): release.restore_candidate(backups[0],restored)

if __name__ == "__main__": unittest.main()

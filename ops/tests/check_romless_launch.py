from pathlib import Path
root=Path("app/src/main")
service=(root/"java/paulscode/android/mupen64plusae/jni/CoreService.java").read_text()
fragment=(root/"java/paulscode/android/mupen64plusae/jni/CoreFragment.java").read_text()
start=service.index("if (isNdd) {")
end=service.index("if(!NativeConfigFiles.syncConfigFiles", start)
block=service[start:end]
for token in ("FileUtil.deleteFolder(new File(workingDir))","loadingFinished()","onFailure(ERROR_DISK_ONLY_WITHOUT_CARTRIDGE)","onFinish()","exitGracefully()","return;"):
    assert token in block, token
assert end < service.index("mCoreInterface.coreStartup",end)
assert "mCoreInterface.openRom(getApplicationContext(), mRomPath)" in service
assert "mCoreInterface.openZip(getApplicationContext(), mZipPath, mRomPath)" in service
assert "setDdDiskPath(getApplicationContext(), mRomHeaderName, mGamePrefs.diskPath64Dd)" in service
assert "R.string.retro64_disk_requires_cartridge" in fragment
assert not any(p.suffix.lower() in (".n64",".z64",".v64") for p in (root/"assets").rglob("*"))
print("ROM-less startup / disk-only rejection checks passed")

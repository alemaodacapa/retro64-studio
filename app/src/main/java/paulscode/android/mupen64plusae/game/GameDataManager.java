package paulscode.android.mupen64plusae.game;


import java.io.File;

import paulscode.android.mupen64plusae.persistent.GamePrefs;
import paulscode.android.mupen64plusae.persistent.GlobalPrefs;
import paulscode.android.mupen64plusae.util.FileUtil;

@SuppressWarnings("WeakerAccess")
public class GameDataManager
{
    private static final String V2 = "v2";

    private GlobalPrefs mGlobalPrefs;
    private final GamePrefs mGamePrefs;
    private String mAutoSavePath;
    private final int mMaxAutoSave;
    private static final String sFormatString = "yyyy-MM-dd-HH-mm-ss";
    private static final String sMatcherString = "^\\d\\d\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d\\..*sav$";
    private static final String sDefaultString = "yyyy-mm-dd-hh-mm-ss.sav";

    public GameDataManager(GlobalPrefs globalPrefs, GamePrefs gamePrefs, int maxAutoSaves)
    {
        mGlobalPrefs = globalPrefs;
        mGamePrefs = gamePrefs;
        mAutoSavePath = mGamePrefs.getAutoSaveDir() + "/";
        mMaxAutoSave = maxAutoSaves;
    }

    public String getLatestAutoSave()
    {
        File latest=paulscode.android.mupen64plusae.retro.AutoSaveFiles.latest(new File(mAutoSavePath));
        return latest==null?null:latest.getAbsolutePath();
    }

    public void clearOldest()
    {
        paulscode.android.mupen64plusae.retro.AutoSaveFiles.retain(new File(mAutoSavePath),mMaxAutoSave);
    }

    public String getAutoSaveFileName()
    {
        return paulscode.android.mupen64plusae.retro.AutoSaveFiles.newPath(new File(mAutoSavePath),System.currentTimeMillis()).getAbsolutePath();
    }

    public void makeDirs()
    {
        // Make sure various directories exist so that we can write to them
        FileUtil.makeDirs(mGamePrefs.getSramDataDir());
        FileUtil.makeDirs(mGamePrefs.getAutoSaveDir());
        FileUtil.makeDirs(mGamePrefs.getSlotSaveDir());
        FileUtil.makeDirs(mGamePrefs.getUserSaveDir());
        FileUtil.makeDirs(mGamePrefs.getCoreUserConfigDir());
        FileUtil.makeDirs(mGlobalPrefs.coreUserDataDir);
        FileUtil.makeDirs(mGlobalPrefs.coreUserCacheDir);
        mAutoSavePath = mGamePrefs.getAutoSaveDir() + "/";
    }
}


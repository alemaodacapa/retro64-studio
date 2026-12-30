/*
 * Mupen64PlusAE, an N64 emulator for the Android platform
 * 
 * Copyright (C) 2013 Paul Lamb
 * 
 * This file is part of Mupen64PlusAE.
 * 
 * Mupen64PlusAE is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 * 
 * Mupen64PlusAE is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License along with Mupen64PlusAE. If
 * not, see <http://www.gnu.org/licenses/>.
 * 
 * Authors: littleguy77
 */
package paulscode.android.mupen64plusae;

import android.app.Application;

public class AppMupen64Plus extends Application
{
    @Override
    public void onCreate()
    {
        super.onCreate();
        // Drop only the obsolete untrusted host override, never games, saves or receipts.
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(this).edit()
            .remove("retroAchievementsHostOverride").apply();
        // Reset the Play age gate on main process start. The separate emulation process consumes only the local gate.
        String name=null;
        if(android.os.Build.VERSION.SDK_INT>=28)name=Application.getProcessName();
        else {
            android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);
            java.util.List<android.app.ActivityManager.RunningAppProcessInfo> processes=am==null?null:am.getRunningAppProcesses();
            if(processes!=null)for(android.app.ActivityManager.RunningAppProcessInfo process:processes)
                if(process.pid==android.os.Process.myPid()){name=process.processName;break;}
        }
        if(name==null||getPackageName().equals(name)){
            paulscode.android.mupen64plusae.retro.PrivacyGate.clearStoreSignalAtAppStart(this);
            AdsWorkManagerGate.resetOnStart(this);
        }
    }
}

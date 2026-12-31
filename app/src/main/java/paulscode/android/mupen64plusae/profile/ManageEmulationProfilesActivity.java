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
package paulscode.android.mupen64plusae.profile;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.View;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import androidx.activity.result.ActivityResultLauncher;

import paulscode.android.mupen64plusae.R;

import java.util.ArrayList;
import java.util.List;

import paulscode.android.mupen64plusae.ActivityHelper;
import paulscode.android.mupen64plusae.persistent.AppData;
import paulscode.android.mupen64plusae.persistent.ConfigFile;

public class ManageEmulationProfilesActivity extends ManageProfilesActivity
{
    public static final String SHOW_BUILT_IN_PREF_KEY = "ShowBuiltIns_ManageEmulationProfilesActivity";

    @Override
    protected ConfigFile getConfigFile( boolean isBuiltin )
    {
        return isBuiltin ? mAppData.GetEmulationProfilesConfig() : mGlobalPrefs.GetEmulationProfilesConfig();
    }
    
    @Override
    protected String getNoDefaultProfile()
    {
        return mGlobalPrefs.getEmulationProfileDefaultDefault();
    }

    @Override
    protected String getNoSecondaryDefaultProfile()
    {
        return "";
    }
    
    @Override
    protected String getDefaultProfile()
    {
        return mGlobalPrefs.getEmulationProfileDefault();
    }

    @Override
    protected String getSecondaryDefaultProfile()
    {
        return mGlobalPrefs.getEmulationProfileDefault();
    }
    
    @Override
    protected void putDefaultProfile( String name )
    {
        mGlobalPrefs.putEmulationProfileDefault( name );
    }

    @Override
    protected void putSecondaryDefaultProfile( String name )
    {
        mGlobalPrefs.putEmulationProfileDefault( name );
    }

    @Override
    protected void onEditProfile(ActivityResultLauncher<Intent> launcher, Profile profile )
    {
        Intent intent = new Intent( this, EmulationProfileActivity.class );
        intent.putExtra( ActivityHelper.Keys.PROFILE_NAME, profile.name );
        launcher.launch(intent);
    }

    /** Selecting a rendering profile is distinct from copying/renaming its definition. */
    @Override
    protected void onListItemClick(ListView list, View view, int position, long id)
    {
        final Object entry = list.getItemAtPosition(position);
        if (!(entry instanceof Profile)) {
            super.onListItemClick(list, view, position, id);
            return;
        }
        final Profile profile = (Profile) entry;
        final String name = profile.getName();
        final boolean active = name.equals(getDefaultProfile());
        paulscode.android.mupen64plusae.retro.StudioUi.dialog(this)
                .setTitle(name)
                .setMessage(active
                        ? R.string.retro64_profile_active_message
                        : R.string.retro64_profile_apply_message)
                .setPositiveButton(R.string.retro64_profile_apply, (dialog, which) -> {
                    putDefaultProfile(name);
                    refreshList();
                    Toast.makeText(this,
                            getString(R.string.retro64_profile_applied, name),
                            Toast.LENGTH_LONG).show();
                })
                .setNeutralButton(R.string.profile_manage_profiles, (dialog, which) ->
                        super.onListItemClick(list, view, position, id))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    protected int getWindowTitleResource()
    {
        return R.string.ManageEmulationProfilesActivity_title;
    }

    @Override
    protected String getBuiltinVisibilityKey()
    {
        return SHOW_BUILT_IN_PREF_KEY;
    }

    @Override
    protected List<Profile> getHiddenProfileList() {
        ArrayList<Profile> profileList = new ArrayList<>();

        String openGlVersion = AppData.getOpenGlEsVersion(this);
        if (openGlVersion.equals("2.0")) {
            profileList.add(new Profile(true, "Software-Renderer", ""));
        }

        boolean supportsParallelRdp = false;
        PackageManager pm = getPackageManager();
        if (pm != null && pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x401000)){
            supportsParallelRdp = true;
        }

        if (!supportsParallelRdp) {
            profileList.add(new Profile(true, "Parallel", ""));
        }
        return profileList;
    }
}

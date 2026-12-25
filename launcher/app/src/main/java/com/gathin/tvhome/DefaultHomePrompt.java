package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;

/** A one-time invitation, not an automatic Home takeover. The OS owns the choice. */
final class DefaultHomePrompt {
    static final String PREFS = "homescreen_onboarding";
    static final String OFFERED = "default_home_offered";
    private static final int HOME_ROLE_REQUEST = 73;

    private DefaultHomePrompt() {}

    static boolean isDefaultHome(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                RoleManager manager = context.getSystemService(RoleManager.class);
                if (manager != null && manager.isRoleAvailable(RoleManager.ROLE_HOME)
                        && manager.isRoleHeld(RoleManager.ROLE_HOME)) return true;
            } catch (IllegalArgumentException | SecurityException ignored) {
                // Some TVs don't expose the role manager; fall back to the resolved HOME intent.
            }
        }
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo current = context.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return current != null && current.activityInfo != null
                && context.getPackageName().equals(current.activityInfo.packageName);
    }

    static boolean maybeShow(Activity activity) {
        if (!activity.hasWindowFocus() || activity.isFinishing() || activity.isDestroyed()) return false;
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(OFFERED, false)) return false;
        // Remember even a dismissal, so Home and app launches never keep interrupting users.
        if (isDefaultHome(activity)) {
            prefs.edit().putBoolean(OFFERED, true).apply();
            return false;
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.default_home_prompt_title)
                .setMessage(R.string.default_home_prompt_body)
                .setNegativeButton(R.string.default_home_prompt_later, null)
                .setPositiveButton(R.string.default_home_prompt_choose, (d, which) -> requestHome(activity))
                .create();
        // Leanback remote users should land on the non-changing choice by default.
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus());
        prefs.edit().putBoolean(OFFERED, true).apply();
        dialog.show();
        return true;
    }

    private static void requestHome(Activity activity) {
        if (isDefaultHome(activity)) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                RoleManager manager = activity.getSystemService(RoleManager.class);
                if (manager != null && manager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    activity.startActivityForResult(manager.createRequestRoleIntent(RoleManager.ROLE_HOME),
                            HOME_ROLE_REQUEST);
                    return;
                }
            } catch (ActivityNotFoundException | SecurityException | IllegalArgumentException ignored) {
                // Manufacturer does not support requesting the role here. Try its official Home picker.
            }
        }
        activity.startActivity(new Intent(activity, HomeSettingsActivity.class));
    }
}

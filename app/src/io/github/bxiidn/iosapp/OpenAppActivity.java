// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Where a shortcut to an iPhone app on the Android home screen leads (LauncherActivity.pin):
 * it opens that app (IosApps.open) and is gone, or the setup guide where iOS is not set up yet.
 */
public final class OpenAppActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Intent i = getIntent();
        String id = i == null ? null : i.getStringExtra(IosApps.EXTRA_OPEN);
        finish();
        if (Setup.needed(this)) {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        if (IosApps.plausible(id)) IosApps.open(this, id);
    }
}

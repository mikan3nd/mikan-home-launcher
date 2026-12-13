// SPDX-License-Identifier: Apache-2.0
// Modified by Mikan Home contributors on 2026-12-13: original icon pack help activity.
package io.github.mikan3nd.mikanhome.icons;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

public final class MikanHomeIconsActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView message = new TextView(this);
        message.setGravity(Gravity.CENTER);
        message.setPadding(32, 32, 32, 32);
        message.setText(getString(R.string.mikanhome_icons_help));
        message.setTextSize(18f);
        setContentView(message);
    }
}

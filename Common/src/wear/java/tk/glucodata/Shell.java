/*      This file is part of Juggluco. GPLv3 or later.                               */
/*      Watch builds have no Material portrait shell; see mobile/Shell.java.         */
package tk.glucodata;

import android.content.res.Configuration;
import android.view.View;

import androidx.core.graphics.Insets;

public final class Shell {
private Shell() {}
static boolean enabled() { return false; }
static boolean chromeVisible() { return false; }
static Insets graphInsets(Insets bars) { return bars; }
static View build(MainActivity act,GlucoseCurve curve) { return curve; }
static void configurationChanged(MainActivity act,Configuration config) { }
static void refresh() { }
static void refreshSoon() { }
}

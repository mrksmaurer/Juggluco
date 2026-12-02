/*      This file is part of Juggluco, an Android app to receive and display         */
/*      glucose values from Freestyle Libre 2 and 3 sensors.                         */
/*                                                                                   */
/*      Juggluco is free software: you can redistribute it and/or modify             */
/*      it under the terms of the GNU General Public License as published            */
/*      by the Free Software Foundation, either version 3 of the License, or         */
/*      (at your option) any later version.                                          */
/*                                                                                   */
/*      Material 3 portrait shell: top app bar, current value card, time bar,        */
/*      layer chips, add-amount button and a bottom navigation bar around the        */
/*      native glucose graph.  Every control calls the same code as the native       */
/*      graph menus (see Menus.java and GlucoseCurve.onSingleTapUp).                 */

package tk.glucodata;

import static tk.glucodata.Log.doLog;
import static tk.glucodata.MainActivity.REQUEST_BARCODE;
import static tk.glucodata.Natives.getInvertColors;
import static tk.glucodata.NumberView.smallScreen;

import android.content.res.Configuration;
import android.os.Build;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipDrawable;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormat;
import java.util.Date;

import tk.glucodata.settings.Settings;

public final class Shell {
private static final String LOG_ID="Shell";
private Shell() {}

private static View root=null;
private static View chromeTop=null,chips=null,nav=null,fab=null;
private static TextView valueView,unitView,trendView,metaView;
private static View alarmBanner;
private static MaterialButton dateButton;
private static MaterialToolbar toolbar;
private static MainActivity owner=null;
private static boolean chromeShown=false;
private static boolean builtDark=false;

/* The shell follows the app theme chosen in Settings; the graph's own
   "Dark mode" switch also makes it dark. */
private static boolean isDark(MainActivity act) {
    return getInvertColors()||!act.isLightAppTheme();
    }

static boolean enabled() {
    return true;
    }

/* The portrait shell is shown in portrait orientation. In landscape the graph
   is shown full screen, as before. */
static boolean wantChrome(Configuration config) {
    return config.orientation!=Configuration.ORIENTATION_LANDSCAPE;
    }
static boolean chromeVisible() {
    return root!=null&&chromeShown;
    }

/* Insets the native graph should keep free: none when the shell already places
   the graph between the app bar and the navigation bar. */
static Insets graphInsets(Insets bars) {
    return chromeVisible()?Insets.NONE:bars;
    }

/* Builds the shell around curve and returns the view for setContentView(). */
static View build(MainActivity act,GlucoseCurve curve) {
    owner=act;
    builtDark=isDark(act);
    final ContextThemeWrapper themed=new ContextThemeWrapper(act,builtDark?R.style.Theme_Juggluco_M3_Dark:R.style.Theme_Juggluco_M3_Light);
    final View view=LayoutInflater.from(themed).inflate(R.layout.m3_shell,null,false);
    root=view;
    chromeTop=view.findViewById(R.id.m3_chrome_top);
    chips=view.findViewById(R.id.m3_chips_scroll);
    nav=view.findViewById(R.id.m3_nav);
    fab=view.findViewById(R.id.m3_fab);
    valueView=view.findViewById(R.id.m3_value);
    unitView=view.findViewById(R.id.m3_unit);
    trendView=view.findViewById(R.id.m3_trend);
    metaView=view.findViewById(R.id.m3_meta);
    alarmBanner=view.findViewById(R.id.m3_alarm_banner);
    dateButton=view.findViewById(R.id.m3_date);
    toolbar=view.findViewById(R.id.m3_toolbar);

    final ViewGroup parent=(ViewGroup)curve.getParent();
    if(parent!=null)
        parent.removeView(curve);
    final FrameLayout holder=view.findViewById(R.id.m3_graph_holder);
    holder.addView(curve,0,new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));

    setupToolbar(act,curve);
    setupTimebar(act,curve);
    setupChips(act,themed);
    setupNav(act,curve);
    fab.setOnClickListener(v->newAmount(act,curve));
    view.findViewById(R.id.m3_value_card).setOnClickListener(v-> {
        Natives.settonow();
        act.requestRender();
        refresh();
        });
    view.findViewById(R.id.m3_alarm_stop).setOnClickListener(v-> {
        Notify.stopalarm();
        refresh();
        });

    if(Build.VERSION.SDK_INT >= 30) {
        ViewCompat.setOnApplyWindowInsetsListener(view,(v,windowInsets)-> {
            final Insets bars=windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            if(chromeShown) {
                chromeTop.setPadding(bars.left,bars.top,bars.right,0);
                chips.setPadding(bars.left,0,bars.right,0);
                }
            else {
                chromeTop.setPadding(0,0,0,0);
                chips.setPadding(0,0,0,0);
                }
            return windowInsets;
            });
        }
    applyChrome(act.getResources().getConfiguration());
    view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View v) { startTicker(); }
        @Override public void onViewDetachedFromWindow(View v) { stopTicker(); }
        });
    refresh();
    return view;
    }

private static void applyChrome(Configuration config) {
    chromeShown=wantChrome(config);
    final int vis=chromeShown?View.VISIBLE:View.GONE;
    chromeTop.setVisibility(vis);
    chips.setVisibility(vis);
    nav.setVisibility(vis);
    fab.setVisibility(vis);
    ViewCompat.requestApplyInsets(root);
    }

static void configurationChanged(MainActivity act,Configuration config) {
    if(root==null||owner!=act)
        return;
    applyChrome(config);
    if(act.curve!=null)
        act.curve.refreshNativeGeometry();
    refresh();
    }

private static void setupToolbar(MainActivity act,GlucoseCurve curve) {
    toolbar.inflateMenu(R.menu.m3_toolbar);
    final Menu menu=toolbar.getMenu();
    if(tk.glucodata.BuildConfig.SiBionics==1) {
        MenuItem about=menu.findItem(R.id.m3_about);
        if(about!=null)
            about.setTitle(R.string.photo);
        }
    toolbar.setOnMenuItemClickListener(item-> {
        final int id=item.getItemId();
        if(id==R.id.m3_search) {
            curve.startsearch();
            }
        else if(id==R.id.m3_systemui) {
            final boolean val=!Natives.getsystemui();
            Natives.setsystemui(val);
            act.selectionSystemUI();
            }
        else if(id==R.id.m3_darkmode) {
            final boolean val=!getInvertColors();
            Natives.setInvertColors(val);
            act.lightBars(!val);
            rebuild(act);
            }
        else if(id==R.id.m3_float) {
            Floating.setfloatglucose(act,!Natives.getfloatglucose());
            }
        else if(id==R.id.m3_talk) {
            Talker.config(act);
            }
        else if(id==R.id.m3_chatgpt) {
            JugglucoChat.show(act);
            }
        else if(id==R.id.m3_export) {
            curve.dialogs.showexport(act,curve.getWidth(),curve.getHeight(),null);
            }
        else if(id==R.id.m3_mirror) {
            (new Backup()).mkbackupview(act);
            }
        else if(id==R.id.m3_watch) {
            tk.glucodata.Watch.show(act);
            }
        else if(id==R.id.m3_about) {
            if(tk.glucodata.BuildConfig.SiBionics==1)
                PhotoScan.scan(act,REQUEST_BARCODE);
            else
                GlucoseCurve.doabout(act);
            }
        else if(id==R.id.m3_close) {
            act.moveTaskToBack(true);
            }
        else
            return false;
        act.requestRender();
        refresh();
        return true;
        });
    toolbar.setOnClickListener(v->{});
    }

private static void syncSwitches() {
    if(toolbar==null)
        return;
    final Menu menu=toolbar.getMenu();
    MenuItem it;
    if((it=menu.findItem(R.id.m3_systemui))!=null) it.setChecked(Natives.getsystemui());
    if((it=menu.findItem(R.id.m3_darkmode))!=null) it.setChecked(getInvertColors());
    if((it=menu.findItem(R.id.m3_float))!=null) it.setChecked(Natives.getfloatglucose());
    }

/* Dark mode changes the shell colours: inflate it again around the same curve. */
private static void rebuild(MainActivity act) {
    final GlucoseCurve curve=act.curve;
    if(curve==null)
        return;
    stopTicker();
    final View newroot=build(act,curve);
    act.setContentView(newroot);
    }

private static void move(MainActivity act,Runnable action) {
    Natives.clearTapMarker();
    action.run();
    act.requestRender();
    refresh();
    }
private static void setupTimebar(MainActivity act,GlucoseCurve curve) {
    root.findViewById(R.id.m3_weekback).setOnClickListener(v->move(act,()->Natives.prevday(7)));
    root.findViewById(R.id.m3_dayback).setOnClickListener(v->move(act,()->Natives.prevday(1)));
    root.findViewById(R.id.m3_daylater).setOnClickListener(v->move(act,()->Natives.nextday(1)));
    root.findViewById(R.id.m3_weeklater).setOnClickListener(v->move(act,()->Natives.nextday(7)));
    root.findViewById(R.id.m3_now).setOnClickListener(v->move(act,Natives::settonow));
    dateButton.setOnClickListener(v->curve.startdatepick(Natives.getstarttime()));
    }

private interface Getter { boolean get(); }
private interface Setter { void set(boolean val); }
private static void addChip(ChipGroup group,ContextThemeWrapper themed,int label,Getter get,Setter set,MainActivity act) {
    final Chip chip=new Chip(themed);
    chip.setChipDrawable(ChipDrawable.createFromAttributes(themed,null,0,com.google.android.material.R.style.Widget_Material3_Chip_Filter));
    chip.setText(label);
    chip.setCheckable(true);
    chip.setChecked(get.get());
    chip.setOnCheckedChangeListener((b,checked)-> {
        set.set(checked);
        act.requestRender();
        });
    group.addView(chip);
    }
private static void setupChips(MainActivity act,ContextThemeWrapper themed) {
    final ChipGroup group=root.findViewById(R.id.m3_chips);
    group.removeAllViews();
    addChip(group,themed,R.string.streamname,Natives::getshowstream,Natives::setshowstream,act);
    addChip(group,themed,R.string.historyname,Natives::getshowhistories,Natives::setshowhistories,act);
    addChip(group,themed,R.string.scansname,Natives::getshowscans,Natives::setshowscans,act);
    addChip(group,themed,R.string.amountsname,Natives::getshownumbers,Natives::setshownumbers,act);
    addChip(group,themed,R.string.mealsname,Natives::getshowmeals,Natives::setshowmeals,act);
    final Chip layers=new Chip(themed);
    layers.setChipDrawable(ChipDrawable.createFromAttributes(themed,null,0,com.google.android.material.R.style.Widget_Material3_Chip_Assist));
    layers.setText(R.string.m3_layers);
    layers.setChipIconResource(R.drawable.m3_ic_layers);
    layers.setOnClickListener(v->showLayers(act,themed));
    group.addView(layers);
    }

/* The calibrated variants of stream, history and scans. */
private static void showLayers(MainActivity act,ContextThemeWrapper themed) {
    final String cal=act.getString(R.string.calibrated);
    final String[] names={
        act.getString(R.string.streamname)+" ("+cal+")",
        act.getString(R.string.historyname)+" ("+cal+")",
        act.getString(R.string.scansname)+" ("+cal+")"};
    final boolean[] checked={Natives.getshowcalibratedstream(),Natives.getshowcalibratedhistories(),Natives.getshowcalibratedscans()};
    new MaterialAlertDialogBuilder(themed)
        .setTitle(R.string.m3_layers)
        .setMultiChoiceItems(names,checked,(d,which,isChecked)-> {
            switch(which) {
                case 0: Natives.setshowcalibratedstream(isChecked);break;
                case 1: Natives.setshowcalibratedhistories(isChecked);break;
                default: Natives.setshowcalibratedscans(isChecked);break;
                }
            act.requestRender();
            })
        .setPositiveButton(R.string.ok,null)
        .show();
    }

private static void setupNav(MainActivity act,GlucoseCurve curve) {
    final BottomNavigationView bar=(BottomNavigationView)nav;
    bar.setSelectedItemId(R.id.m3_nav_glucose);
    bar.setOnItemSelectedListener(item-> {
        final int id=item.getItemId();
        if(id==R.id.m3_nav_entries) {
            Natives.makenumbers();
            act.requestRender();
            curve.getnumcontrol(act);
            }
        else if(id==R.id.m3_nav_stats) {
            if(Natives.makepercentages()) {
                act.requestRender();
                Stats.mkstats(act);
                }
            }
        else if(id==R.id.m3_nav_sensor) {
            bluediag.start(act);
            }
        else if(id==R.id.m3_nav_settings) {
            Settings.set(act);
            }
        else {
            Natives.settonow();
            act.requestRender();
            }
        /* The screens open on top of the shell; Glucose stays the selected
           destination underneath, so returning with Back shows it again. */
        return id==R.id.m3_nav_glucose;
        });
    bar.setOnItemReselectedListener(item-> {
        if(item.getItemId()==R.id.m3_nav_glucose) {
            Natives.settonow();
            act.requestRender();
            }
        });
    }

private static void newAmount(MainActivity act,GlucoseCurve curve) {
    if(Natives.staticnum()) {
        help.help(R.string.staticnum,act);
        }
    else {
        curve.numberview.addnumberview(act);
        if(!smallScreen)
            curve.showkeyboard(act);
        }
    }

private static String trendText(MainActivity act,float rate) {
    if(Float.isNaN(rate))
        return "";
    if(rate>=2.0f) return "↑ "+act.getString(R.string.m3_trend_up_fast);
    if(rate>=1.0f) return "↗ "+act.getString(R.string.m3_trend_up);
    if(rate>-1.0f) return "→ "+act.getString(R.string.m3_trend_flat);
    if(rate>-2.0f) return "↘ "+act.getString(R.string.m3_trend_down);
    return "↓ "+act.getString(R.string.m3_trend_down_fast);
    }

/* Updates value card, date, alarm banner and quick switches. */
static void refresh() {
    final MainActivity act=owner;
    if(root==null||act==null||!Applic.Nativesloaded)
        return;
    try {
        final strGlucose glucose=Natives.lastglucose();
        final long now=System.currentTimeMillis()/1000L;
        if(glucose!=null&&glucose.value!=null&&(now-glucose.time)<60L*60L) {
            valueView.setText(glucose.value);
            trendView.setText(trendText(act,glucose.rate));
            final long min=(now-glucose.time)/60L;
            final String age=min<1?act.getString(R.string.m3_just_now):act.getString(R.string.m3_minutes_ago,(int)min);
            metaView.setText(glucose.sensorid!=null?age+" · "+glucose.sensorid:age);
            }
        else {
            valueView.setText("--");
            trendView.setText("");
            metaView.setText(R.string.m3_no_value);
            }
        unitView.setText(Natives.getunit()==1?R.string.mmolL:R.string.mgdL);
        /* getendtime() is in milliseconds: show the day at the right end of the graph. */
        final long end=Natives.getendtime()-1000L;
        if(end>0)
            dateButton.setText(DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(end)));
        alarmBanner.setVisibility(Natives.getisalarm()?View.VISIBLE:View.GONE);
        syncSwitches();
        }
    catch(Throwable th) {
        Log.stack(LOG_ID,"refresh",th);
        }
    }

private static final Runnable soon=Shell::refresh;
/* Debounced refresh after gestures that move the graph in time. */
static void refreshSoon() {
    if(root!=null) {
        root.removeCallbacks(soon);
        root.postDelayed(soon,300L);
        }
    }

private static final Runnable ticker=new Runnable() {
    @Override public void run() {
        refresh();
        if(root!=null)
            root.postDelayed(this,15_000L);
        }
    };
private static void startTicker() {
    if(root!=null) {
        root.removeCallbacks(ticker);
        root.postDelayed(ticker,15_000L);
        }
    }
private static void stopTicker() {
    if(root!=null)
        root.removeCallbacks(ticker);
    }
}

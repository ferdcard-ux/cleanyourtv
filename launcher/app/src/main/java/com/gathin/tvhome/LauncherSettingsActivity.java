package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private static final int PICK_WALLPAPER_REQUEST = 7;
    /** Dark backgrounds the text and the dock band are designed for. */
    private static final int[] BACKGROUND_COLORS = {0xFF000000, 0xFF0B1A2A, 0xFF101820, 0xFF0A2226,
            0xFF0E2018, 0xFF1A1030, 0xFF22101A, 0xFF2A1A0C};
    private static final int[] SKY_LEVELS = {0, 30, 60, 100};
    private SharedPreferences choices;
    private final TextView[] themeChoices = new TextView[BuiltInThemes.NAMES.length];
    private final TextView[] backgroundChoices = new TextView[BACKGROUND_COLORS.length];
    private final TextView[] skyChoices = new TextView[SKY_LEVELS.length];
    private TextView wallpaperTheme;
    private TextView wallpaperNone;
    private TextView wallpaperCustom;
    private TextView statsChoice;
    private TextView libraryChoice;
    private final TextView[] columnChoices = new TextView[4];
    private final TextView[] rowChoices = new TextView[4];
    private static final int[] DOCK_OPACITIES = {100, 70, 50, 30};
    private final TextView[] dockChoices = new TextView[DOCK_OPACITIES.length];
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private TextView wallpaperChoice;
    private TextView animationsChoice;
    private TextView advancedChoice;
    private TextView followThemeChoice;
    private TextView openOnStartChoice;
    private int columns;
    private int rowsBelowDock;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;
    private boolean advancedEffects;
    private int backgroundColor;
    private int skyIntensity;
    private boolean showStats;
    private boolean appLibrary;
    private boolean importing;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_launcher_settings);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        Config config = Config.load(this);
        readConfig(config);
        findViewById(R.id.reorderChoice).setOnClickListener(v -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
        });

        int[] themeIds = {R.id.themeOriginal, R.id.themeAurora, R.id.themeSixColumns};
        for (int i = 0; i < themeIds.length; i++) {
            final String name = BuiltInThemes.NAMES[i];
            themeChoices[i] = findViewById(themeIds[i]);
            themeChoices[i].setOnClickListener(v -> {
                if (!BuiltInThemes.apply(this, name)) {
                    Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
                    return;
                }
                readConfig(Config.load(this));
                changed();
                refresh();
            });
        }

        LinearLayout swatches = findViewById(R.id.backgroundChoices);
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < BACKGROUND_COLORS.length; i++) {
            final int color = BACKGROUND_COLORS[i];
            TextView swatch = new TextView(this, null, 0, R.style.SettingsColumnChoice);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (52 * density), 1f);
            lp.setMarginEnd((int) (10 * density));
            swatch.setLayoutParams(lp);
            swatch.setBackground(swatchBackground(color, density));
            swatch.setContentDescription(String.format("#%06X", color & 0xFFFFFF));
            swatch.setOnClickListener(v -> {
                backgroundColor = color;
                choices.edit().putInt("background_color", color).apply();
                changed();
                refresh();
            });
            swatches.addView(swatch);
            backgroundChoices[i] = swatch;
        }

        wallpaperTheme = findViewById(R.id.wallpaperTheme);
        wallpaperTheme.setOnClickListener(v -> {
            choices.edit().remove("wallpaper_mode").apply();
            changed();
            refresh();
        });
        wallpaperNone = findViewById(R.id.wallpaperNone);
        wallpaperNone.setOnClickListener(v -> {
            choices.edit().putString("wallpaper_mode", "none").apply();
            changed();
            refresh();
        });
        wallpaperCustom = findViewById(R.id.wallpaperCustom);
        wallpaperCustom.setOnClickListener(v -> pickWallpaper());

        int[] skyIds = {R.id.skyOff, R.id.skySoft, R.id.skyMedium, R.id.skyStrong};
        for (int i = 0; i < skyIds.length; i++) {
            final int level = SKY_LEVELS[i];
            skyChoices[i] = findViewById(skyIds[i]);
            skyChoices[i].setOnClickListener(v -> {
                skyIntensity = level;
                choices.edit().putInt("sky_intensity", level).apply();
                changed();
                refresh();
            });
        }

        int[] ids = {R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7};
        for (int i = 0; i < ids.length; i++) {
            final int value = i + 4;
            columnChoices[i] = findViewById(ids[i]);
            columnChoices[i].setOnClickListener(v -> {
                if (columns == value) return;
                columns = value;
                choices.edit().putInt("columns", value).apply();
                changed();
                refresh();
            });
        }
        int[] rowIds = {R.id.rows0, R.id.rows1, R.id.rows2, R.id.rows3};
        for (int i = 0; i < rowIds.length; i++) {
            final int value = i;
            rowChoices[i] = findViewById(rowIds[i]);
            rowChoices[i].setOnClickListener(v -> {
                if (rowsBelowDock == value) return;
                rowsBelowDock = value;
                choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] dockIds = {R.id.dock100, R.id.dock70, R.id.dock50, R.id.dock30};
        for (int i = 0; i < dockIds.length; i++) {
            final int value = DOCK_OPACITIES[i];
            dockChoices[i] = findViewById(dockIds[i]);
            dockChoices[i].setOnClickListener(v -> {
                if (dockOpacity == value) return;
                dockOpacity = value;
                choices.edit().putInt(Config.DOCK_OPACITY_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] clockIds = {R.id.clockSystem, R.id.clock12, R.id.clock24};
        for (int i = 0; i < clockIds.length; i++) {
            final String value = CLOCK_FORMATS[i];
            clockChoices[i] = findViewById(clockIds[i]);
            clockChoices[i].setOnClickListener(v -> {
                if (value.equals(clockFormat)) return;
                clockFormat = value;
                choices.edit().putString(Config.CLOCK_FORMAT_KEY, value).apply();
                changed();
                refresh();
            });
        }
        // Mirror text alignment without globally opting the launcher into RTL. Numeric rows
        // still need explicit ordering in Android's no-supportsRtl compatibility mode.
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(rowChoices);
            reverseRow(dockChoices);
            reverseRow(clockChoices);
        }
        wallpaperChoice = findViewById(R.id.wallpaperChoice);
        wallpaperChoice.setOnClickListener(v -> showWallpaperPicker());
        animationsChoice = findViewById(R.id.animationsChoice);
        animationsChoice.setOnClickListener(v -> {
            animations = !animations;
            if (!animations) advancedEffects = false;
            choices.edit().putBoolean("animations", animations)
                    .putBoolean("advanced_effects", advancedEffects).apply();
            changed();
            refresh();
        });
        advancedChoice = findViewById(R.id.advancedChoice);
        advancedChoice.setOnClickListener(v -> {
            if (advancedEffects) {
                setAdvanced(false);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.advanced_effects)
                        .setMessage(R.string.advanced_effects_warning)
                        .setPositiveButton(R.string.enable, (dialog, which) -> setAdvanced(true))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });
        statsChoice = findViewById(R.id.statsChoice);
        statsChoice.setOnClickListener(v -> {
            showStats = !showStats;
            choices.edit().putBoolean("show_stats", showStats).apply();
            changed();
            refresh();
        });
        libraryChoice = findViewById(R.id.libraryChoice);
        libraryChoice.setOnClickListener(v -> {
            appLibrary = !appLibrary;
            choices.edit().putBoolean("app_library", appLibrary).apply();
            changed();
            refresh();
        });
        openOnStartChoice = findViewById(R.id.openOnStartChoice);
        if (config.openOnStartChoice) {
            openOnStartChoice.setVisibility(View.VISIBLE);
            openOnStartChoice.setOnClickListener(v -> showOpenOnStartPicker());
        }
        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> {
            if (!hasOnTvChoices()) return;
            Config.clearOnTvChoices(choices.edit()).remove(OpenOnStart.KEY).commit();
            readConfig(Config.load(this));
            changed();
            refresh();
        });
        findViewById(R.id.defaultHomeChoice).setOnClickListener(v ->
                open(new Intent(this, HomeSettingsActivity.class)));
        findViewById(R.id.tvSettingsChoice).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        refresh();
        themeChoices[0].requestFocus();
    }

    /** The values in effect: config.xml, the theme, then the on-TV choices (see Config.load). */
    private void readConfig(Config config) {
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;
        backgroundColor = config.backgroundColor;
        skyIntensity = config.skyIntensity;
        showStats = config.showStats;
        appLibrary = config.appLibrary;
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    private void showWallpaperPicker() {
        File dir = Config.dir(this);
        List<File> images = new java.util.ArrayList<>(WallpaperRotation.images(
                dir == null ? null : new File(dir, "wallpapers")));
        // A theme with a single wallpaper.jpg offers that picture too (Config maps the choice back to it).
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (single != null && single.isFile()) images.add(0, single);
        String[] labels = new String[images.size() + 1];
        for (int i = 0; i < images.size(); i++) labels[i] = images.get(i).getName();
        labels[images.size()] = getString(R.string.wallpaper_none);
        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int checked = "none".equals(current) ? images.size()
                : indexOf(images, current);
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == images.size()) {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, "none").apply();
                    } else {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY,
                                images.get(which).getName()).apply();
                    }
                    changed();
                    Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .setNeutralButton(R.string.wallpaper_theme_default, (dialog, which) -> {
                    choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Off, then every app with a TV entry point by name. Saved at once; it is read on the next boot. */
    private void showOpenOnStartPicker() {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.open_on_start_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
                    else {
                        OpenOnStart.skipThisBoot(this);
                        choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
                    }
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private static int indexOf(List<File> images, String name) {
        if (name == null) return -1;
        for (int i = 0; i < images.size(); i++) {
            if (images.get(i).getName().equals(name)) return i;
        }
        return -1;
    }

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved, whether these
     * settings are left with Back or with the remote's Home button (which cancels the activity result).
     */
    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private void setAdvanced(boolean enabled) {
        advancedEffects = enabled;
        choices.edit().putBoolean("advanced_effects", enabled).apply();
        changed();
        refresh();
    }

    private void refresh() {
        String applied = choices.getString(Config.APPLIED_THEME_KEY, "");
        for (int i = 0; i < themeChoices.length; i++) {
            themeChoices[i].setSelected(BuiltInThemes.NAMES[i].equals(applied));
        }
        for (int i = 0; i < backgroundChoices.length; i++) {
            backgroundChoices[i].setSelected(backgroundColor == BACKGROUND_COLORS[i]);
        }
        String wallpaperMode = choices.getString("wallpaper_mode", "");
        wallpaperTheme.setSelected(wallpaperMode.isEmpty());
        wallpaperNone.setSelected("none".equals(wallpaperMode));
        wallpaperCustom.setSelected("custom".equals(wallpaperMode));
        for (int i = 0; i < skyChoices.length; i++) {
            skyChoices[i].setSelected(skyIntensity == SKY_LEVELS[i]);
        }
        for (int i = 0; i < columnChoices.length; i++) {
            columnChoices[i].setSelected(columns == i + 4);
        }
        for (int i = 0; i < rowChoices.length; i++) {
            rowChoices[i].setSelected(rowsBelowDock == i);
        }
        for (int i = 0; i < dockChoices.length; i++) {
            dockChoices[i].setSelected(dockOpacity == DOCK_OPACITIES[i]);
        }
        for (int i = 0; i < clockChoices.length; i++) {
            clockChoices[i].setSelected(CLOCK_FORMATS[i].equals(clockFormat));
        }
        animationsChoice.setText(getString(R.string.animations_state,
                getString(animations ? R.string.on : R.string.off)));
        advancedChoice.setText(getString(R.string.advanced_effects_state,
                getString(advancedEffects ? R.string.on : R.string.off)));
        advancedChoice.setEnabled(animations);
        advancedChoice.setAlpha(animations ? 1f : 0.5f);
        String wallpaperCurrent = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        wallpaperChoice.setText(getString(R.string.wallpaper_state,
                "none".equals(wallpaperCurrent) ? getString(R.string.wallpaper_none)
                        : wallpaperCurrent != null ? wallpaperCurrent
                        : getString(R.string.wallpaper_theme_default)));
        statsChoice.setText(getString(R.string.stats_state, getString(showStats ? R.string.on : R.string.off)));
        libraryChoice.setText(getString(R.string.app_library_state, getString(appLibrary ? R.string.on : R.string.off)));
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()));
        followThemeChoice.setSelected(!hasOnTvChoices());
    }

    /** Theme-overridable choices (Config.ON_TV_KEYS) plus the app opened on start, which Follow theme also clears. */
    private boolean hasOnTvChoices() {
        return Config.hasOnTvChoices(choices) || choices.contains(OpenOnStart.KEY);
    }

    /** The usual chip background with the colour as a rounded square inside it; focus and selection still show around it. */
    private Drawable swatchBackground(int color, float density) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(color);
        fill.setCornerRadius(9 * density);
        fill.setStroke((int) Math.max(1, density), 0x55FFFFFF);
        int inset = (int) (7 * density);
        return new LayerDrawable(new Drawable[]{getDrawable(R.drawable.settings_choice_bg),
                new InsetDrawable(fill, inset)});
    }

    // ---- custom wallpaper -------------------------------------------------------------------------

    private void pickWallpaper() {
        if (importing) return;
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(pick, PICK_WALLPAPER_REQUEST);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_WALLPAPER_REQUEST || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final DisplayMetrics dm = getResources().getDisplayMetrics();
        final File target = Config.customWallpaper(this);
        importing = true;
        new Thread(() -> {
            boolean ok = importWallpaper(uri, target, Math.max(dm.widthPixels, dm.heightPixels),
                    Math.min(dm.widthPixels, dm.heightPixels));
            runOnUiThread(() -> {
                importing = false;
                if (isFinishing() || isDestroyed()) return;
                if (!ok) {
                    Toast.makeText(this, R.string.wallpaper_failed, Toast.LENGTH_LONG).show();
                    return;
                }
                choices.edit().putString("wallpaper_mode", "custom").apply();
                changed();
                refresh();
            });
        }, "wallpaper-import").start();
    }

    /**
     * Copies the picture into the private files as a screen-sized JPEG, so Home decodes a small file and the
     * picture stays even if the original is on a USB drive that goes away. False on any problem.
     */
    private boolean importWallpaper(Uri uri, File target, int screenW, int screenH) {
        File tmp = new File(target.getPath() + ".tmp");
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) return false;
                BitmapFactory.decodeStream(in, null, opts);
            }
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return false;
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = WallpaperSize.sampleSize(opts.outWidth, opts.outHeight, screenW, screenH);
            if (!WallpaperSize.accepted(opts.outWidth / opts.inSampleSize, opts.outHeight / opts.inSampleSize)) return false;
            Bitmap bmp;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) return false;
                bmp = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bmp == null) return false;
            int[] scale = WallpaperSize.coverScale(bmp.getWidth(), bmp.getHeight(), screenW, screenH);
            if (scale != null) {
                Bitmap scaled = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, (int) ((long) bmp.getWidth() * scale[1] / scale[0])),
                        Math.max(1, (int) ((long) bmp.getHeight() * scale[1] / scale[0])), true);
                if (scaled != bmp) bmp.recycle();
                bmp = scaled;
            }
            try (OutputStream out = new FileOutputStream(tmp)) {
                if (!bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)) return false;
            } finally {
                bmp.recycle();
            }
            if (!tmp.renameTo(target)) return false;
            return true;
        } catch (Exception | OutOfMemoryError e) {
            return false;
        } finally {
            if (tmp.exists()) tmp.delete();
        }
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}

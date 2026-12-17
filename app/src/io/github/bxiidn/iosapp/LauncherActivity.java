// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * iOS App's home: the iPhone apps installed in iOS, each one opened straight from here (iOS
 * boots, or keeps running, in the background; IosApps.open lands the user in the app, not on
 * the Home Screen). From an app's long press: open, a shortcut on the Android home screen,
 * backing up and restoring its data (AppData), installing a newer IPA over it, uninstalling.
 * Installing an IPA, showing iOS itself and the settings (with the diagnostic logs) are here
 * too.
 */
public final class LauncherActivity extends Activity {
    private static final int PICK_BACKUP_TARGET = 0x4250, PICK_RESTORE_SOURCE = 0x5253, PICK_APP_FOLDER = 0x4146;

    private Ui ui;
    private LinearLayout body;
    private TextView status;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private FileObserver watch;
    private String pendingApp;  // the app a document picker was opened for
    private volatile boolean running;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        WindowBrightness.apply(this);
        ui = new Ui(this);
        if (saved != null) pendingApp = saved.getString("pending");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ui.bg);
        root.setFitsSystemWindows(true);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(4));
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(ui.textPrimary);
        bar.addView(title);
        status = new TextView(this);
        status.setTextSize(13);
        status.setTextColor(ui.textSecondary);
        bar.addView(status);
        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(24));
        scroll.addView(body);
        ui.column(body);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        render();  // the grid's columns follow the new width
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("pending", pendingApp);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        watchCatalog();
        worker.execute(() -> {
            boolean now = !Setup.needed(this) && IosApps.serves(Device.current(this)) && Kernel.running(this);
            running = now;
            if (now) IosApps.refresh(this);  // iOS lists its apps anew: an uninstall from its Home Screen shows here
            main.post(this::renderStatus);
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (watch != null) watch.stopWatching();
        watch = null;
    }

    @Override
    protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")  // FileObserver(String, int): Android 10's takes a File
    private void watchCatalog() {
        File dir = IosApps.dir(this);
        if (!dir.isDirectory()) return;
        watch = new FileObserver(dir.getPath(), FileObserver.MOVED_TO | FileObserver.CLOSE_WRITE) {
            @Override
            public void onEvent(int event, String path) {
                if ("apps.json".equals(path)) main.post(LauncherActivity.this::render);
            }
        };
        watch.startWatching();
    }

    // ---- the page ----

    private void renderStatus() {
        Device d = IosApps.device(this);
        if (Setup.needed(this)) status.setText(R.string.launcher_status_setup);
        else status.setText(getString(running ? R.string.launcher_status_running : R.string.launcher_status_stopped,
                d.version, d.name));
    }

    private void render() {
        body.removeAllViews();
        renderStatus();
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, ui.dp(4), 0, ui.dp(12));
        action(actions, getString(R.string.launcher_install), true, v -> InstallActivity.pick(this));
        action(actions, getString(R.string.launcher_open_app), true, v -> chooseApp());
        action(actions, getString(R.string.launcher_show_ios), false, v -> showIos());
        action(actions, getString(R.string.launcher_settings), false,
                v -> startActivity(new Intent(this, SettingsActivity.class)));
        body.addView(actions);

        if (Setup.needed(this)) {
            LinearLayout card = ui.card(body, getString(R.string.launcher_setup_button));
            ui.noteRow(card, getString(R.string.launcher_status_setup),
                    getString(R.string.launcher_setup_detail, IosApps.device(this).version, IosApps.device(this).name));
            Button go = ui.button(body, getString(R.string.launcher_setup_button), v -> showIos());
            ui.primary(go);
            return;
        }
        if (!IosApps.serves(Device.current(this))) {
            ui.paragraph(body, getString(R.string.launcher_wrong_device));
            return;
        }

        List<IosApps.App> apps = IosApps.list(this);
        ui.text(body, getString(R.string.launcher_section_apps), 13, ui.textSecondary, ui.dp(4));
        if (apps.isEmpty()) {
            LinearLayout card = ui.card(body, null);
            ui.noteRow(card, getString(R.string.launcher_empty),
                    getString(IosApps.catalogTime(this) == 0 ? R.string.launcher_not_listed : R.string.launcher_empty_detail));
        } else {
            grid(apps);
        }

        LinearLayout more = ui.card(body, getString(R.string.launcher_section_more));
        ui.row(more, getString(R.string.launcher_install_folder), getString(R.string.launcher_install_folder_detail),
                v -> pickAppFolder());
        ui.row(more, getString(R.string.launcher_apple_account), getString(R.string.launcher_apple_account_detail),
                v -> IosApps.open(this, IosApps.APPLE_ACCOUNT));
        ui.row(more, getString(R.string.launcher_refresh), null, v -> worker.execute(() -> {
            if (!IosApps.refresh(this)) IosApps.toast(this, getString(R.string.launcher_uninstall_needs_ios));
        }));
    }

    private void action(LinearLayout row, String label, boolean primary, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(click);
        if (primary) ui.primary(b);
        else ui.flat(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.setMarginEnd(ui.dp(8));
        row.addView(b, lp);
    }

    /** The apps as an icon grid, as many columns as fit. */
    private void grid(List<IosApps.App> apps) {
        int width = getResources().getConfiguration().screenWidthDp;
        int columns = Math.max(3, Math.min(14, (width - 32) / iconCell(width)));
        LinearLayout row = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                body.addView(row);
            }
            row.addView(cell(apps.get(i)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
        for (int i = apps.size() % columns; i != 0 && i < columns; i++)
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
    }

    /** A tablet's grid gets bigger icons: 62 dp on a phone, 76 dp from 840 dp of width. */
    private static int iconSize(int widthDp) {
        return widthDp >= 840 ? 76 : 62;
    }

    private static int iconCell(int widthDp) {
        return iconSize(widthDp) + 34;
    }

    private View cell(IosApps.App a) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(ui.dp(4), ui.dp(10), ui.dp(4), ui.dp(10));
        ImageView icon = new ImageView(this);
        Bitmap b = IosApps.icon(this, a);
        if (b != null) {
            icon.setImageBitmap(b);
            icon.setClipToOutline(true);
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(ui.dp(14));
            icon.setBackground(shape);
        } else {
            icon.setImageResource(R.drawable.ic_launcher_monochrome);
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(ui.dp(14));
            shape.setColor(ui.card);
            icon.setBackground(shape);
        }
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int size = ui.dp(iconSize(getResources().getConfiguration().screenWidthDp));
        c.addView(icon, new LinearLayout.LayoutParams(size, size));
        TextView name = new TextView(this);
        name.setText(a.label());
        name.setTextSize(12);
        name.setTextColor(ui.textPrimary);
        name.setGravity(Gravity.CENTER_HORIZONTAL);
        name.setSingleLine();
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(0, ui.dp(6), 0, 0);
        c.addView(name);
        c.setContentDescription(a.label());
        c.setOnClickListener(v -> IosApps.open(this, a.id));
        c.setOnLongClickListener(v -> {
            details(a);
            return true;
        });
        return c;
    }

    /**
     * "Open app": the installed apps to pick one from; the one picked opens straight away, iOS
     * starting behind a cover with its icon where it is not running (MainActivity, OpenCover).
     */
    private void chooseApp() {
        if (Setup.needed(this)) { showIos(); return; }
        if (!IosApps.serves(Device.current(this))) {
            IosApps.toast(this, getString(R.string.launcher_wrong_device));
            return;
        }
        List<IosApps.App> apps = IosApps.list(this);
        if (apps.isEmpty()) {
            IosApps.toast(this, getString(IosApps.catalogTime(this) == 0 ? R.string.launcher_not_listed : R.string.launcher_empty_detail));
            return;
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        scroll.addView(list);
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.Idroid_Dialog)
                .setTitle(R.string.launcher_open_app_title)
                .setView(scroll)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        for (IosApps.App a : apps) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
            ImageView icon = new ImageView(this);
            Bitmap b = IosApps.icon(this, a);
            if (b != null) icon.setImageBitmap(b);
            else icon.setImageResource(R.drawable.ic_launcher_monochrome);
            icon.setClipToOutline(true);
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(ui.dp(10));
            shape.setColor(ui.card);
            icon.setBackground(shape);
            icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
            row.addView(icon, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
            TextView name = new TextView(this);
            name.setText(a.label());
            name.setTextSize(16);
            name.setTextColor(ui.textPrimary);
            name.setSingleLine();
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setPadding(ui.dp(14), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.setBackgroundResource(android.R.drawable.list_selector_background);
            row.setContentDescription(a.label());
            row.setOnClickListener(v -> {
                dialog.dismiss();
                IosApps.open(this, a.id);
            });
            list.addView(row);
        }
        dialog.show();
    }

    private void showIos() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
    }

    // ---- an app's menu ----

    private void details(IosApps.App a) {
        String unknown = getString(R.string.launcher_unknown);
        String archs = a.ipa != null && !a.ipa.get("archs").isEmpty() ? a.ipa.get("archs") : unknown;
        File data = AppData.dir(this, a);
        String size = data != null ? Formatter.formatShortFileSize(this, AppData.size(data)) : unknown;
        String info = getString(R.string.launcher_info, a.id, nonEmpty(a.version, unknown), nonEmpty(a.build, unknown),
                nonEmpty(a.minimumOS, unknown), archs, size);
        String[] items = {
            getString(R.string.launcher_action_open), getString(R.string.launcher_action_shortcut),
            getString(R.string.launcher_action_backup), getString(R.string.launcher_action_restore),
            getString(R.string.launcher_action_update), getString(R.string.launcher_action_uninstall),
        };
        TextView message = new TextView(this);
        message.setText(info);
        message.setTextColor(ui.textSecondary);
        message.setTextSize(13);
        message.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(4));
        message.setTextIsSelectable(true);
        new AlertDialog.Builder(this)
                .setTitle(a.label())
                .setView(message)
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: IosApps.open(this, a.id); break;
                        case 1: pin(a); break;
                        case 2: backup(a); break;
                        case 3: restore(a); break;
                        case 4: InstallActivity.pick(this); break;
                        case 5: confirmUninstall(a); break;
                        default: break;
                    }
                })
                .setNegativeButton(R.string.launcher_cancel, null)
                .show();
    }

    private static String nonEmpty(String s, String otherwise) {
        return s == null || s.isEmpty() ? otherwise : s;
    }

    /** A shortcut to the app on the Android home screen (OpenAppActivity opens it). */
    private void pin(IosApps.App a) {
        ShortcutManager sm = getSystemService(ShortcutManager.class);
        if (sm == null || !sm.isRequestPinShortcutSupported()) {
            Toast.makeText(this, R.string.launcher_shortcut_unsupported, Toast.LENGTH_LONG).show();
            return;
        }
        Bitmap b = IosApps.icon(this, a);
        Icon icon = b != null ? Icon.createWithBitmap(b) : Icon.createWithResource(this, R.mipmap.ic_launcher);
        Intent open = new Intent(this, OpenAppActivity.class)
                .setAction(IosApps.ACTION_OPEN)
                .putExtra(IosApps.EXTRA_OPEN, a.id);
        ShortcutInfo info = new ShortcutInfo.Builder(this, "ios:" + a.id)
                .setShortLabel(a.label())
                .setLongLabel(a.label())
                .setIcon(icon)
                .setIntent(open)
                .build();
        sm.requestPinShortcut(info, null);
    }

    private void backup(IosApps.App a) {
        if (AppData.dir(this, a) == null) {
            Toast.makeText(this, R.string.launcher_no_data, Toast.LENGTH_LONG).show();
            return;
        }
        pendingApp = a.id;
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(new Date());
        String file = a.label().replaceAll("[^A-Za-z0-9 ._-]", "") + " " + stamp + ".iosappbackup.zip";
        Intent pick = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/zip")
                .putExtra(Intent.EXTRA_TITLE, file);
        startActivityForResult(pick, PICK_BACKUP_TARGET);
    }

    private void restore(IosApps.App a) {
        if (AppData.dir(this, a) == null) {
            Toast.makeText(this, R.string.launcher_no_data, Toast.LENGTH_LONG).show();
            return;
        }
        pendingApp = a.id;
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*");
        startActivityForResult(pick, PICK_RESTORE_SOURCE);
    }

    /** A .app folder (Storage Access Framework tree): installed as an IPA would be (Installer). */
    private void pickAppFolder() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), PICK_APP_FOLDER);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, R.string.ipa_no_picker, Toast.LENGTH_LONG).show();
        }
    }

    private void installAppFolder(Uri tree) {
        Intent i = new Intent(this, MainActivity.class)
                .setAction(Installer.ACTION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(android.content.ClipData.newRawUri(null, tree));
        startActivity(i);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        InstallActivity.picked(this, request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == PICK_APP_FOLDER) {
            installAppFolder(data.getData());
            return;
        }
        IosApps.App a = pendingApp != null ? IosApps.find(this, pendingApp) : null;
        if (a == null) return;
        Uri uri = data.getData();
        if (request == PICK_BACKUP_TARGET) writeBackup(a, uri);
        else if (request == PICK_RESTORE_SOURCE) checkRestore(a, uri);
    }

    private void writeBackup(IosApps.App a, Uri uri) {
        worker.execute(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new java.io.IOException("no stream");
                AppData.backup(AppData.dir(this, a), a, out);
                IosApps.toast(this, getString(R.string.launcher_backup_done));
            } catch (Exception e) {
                IosApps.toast(this, getString(R.string.launcher_backup_failed, String.valueOf(e.getMessage())));
            }
        });
    }

    private void checkRestore(IosApps.App a, Uri uri) {
        worker.execute(() -> {
            Properties p;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                p = in == null ? null : AppData.manifest(in);
            } catch (Exception e) {
                p = null;
            }
            Properties manifest = p;
            main.post(() -> {
                if (manifest == null) {
                    Toast.makeText(this, R.string.launcher_restore_not_backup, Toast.LENGTH_LONG).show();
                } else if (!a.id.equals(manifest.getProperty("bundleId"))) {
                    Toast.makeText(this, getString(R.string.launcher_restore_wrong,
                            manifest.getProperty("bundleId", "?"), a.id), Toast.LENGTH_LONG).show();
                } else {
                    new AlertDialog.Builder(this)
                            .setMessage(getString(R.string.launcher_restore_confirm, a.label()))
                            .setPositiveButton(R.string.launcher_restore_button, (d, w) -> doRestore(a, uri))
                            .setNegativeButton(R.string.launcher_cancel, null)
                            .show();
                }
            });
        });
    }

    private void doRestore(IosApps.App a, Uri uri) {
        worker.execute(() -> {
            try {
                Kernel.shutdown();  // the app must not write while its files are replaced
                File dir = AppData.dir(this, a);
                if (dir == null) throw new java.io.IOException(getString(R.string.launcher_no_data));
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new java.io.IOException("no stream");
                    AppData.restore(dir, in);
                }
                running = false;
                IosApps.toast(this, getString(R.string.launcher_restore_done));
            } catch (Exception e) {
                IosApps.toast(this, getString(R.string.launcher_restore_failed, String.valueOf(e.getMessage())));
            }
            main.post(this::render);
        });
    }

    private void confirmUninstall(IosApps.App a) {
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.launcher_uninstall_confirm, a.label()))
                .setPositiveButton(R.string.launcher_action_uninstall, (d, w) -> worker.execute(() -> {
                    try {
                        if (!Kernel.running(this)) {
                            IosApps.toast(this, getString(R.string.launcher_uninstall_needs_ios));
                            return;
                        }
                        String answer = IosApps.uninstall(this, a.id);
                        if (answer != null && answer.startsWith("uninstalled"))
                            IosApps.toast(this, getString(R.string.launcher_uninstall_done, a.label()));
                        else
                            IosApps.toast(this, getString(R.string.launcher_uninstall_failed, a.label(),
                                    answer == null ? "no answer from iOS" : IosApps.lastLine(answer)));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    main.post(this::render);
                }))
                .setNegativeButton(R.string.launcher_cancel, null)
                .show();
    }
}

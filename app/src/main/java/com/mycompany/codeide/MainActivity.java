package com.mycompany.codeide;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.regex.*;

public class MainActivity extends Activity {
    static final Pattern KW = Pattern.compile("\\b(public|private|protected|class|extends|implements|import|package|void|int|long|boolean|String|new|return|static|final|if|else|for|while|super|this|true|false|null|try|catch)\\b");
    static final Pattern ST = Pattern.compile("\"[^\"\\n]*\"");
    static final Pattern CM = Pattern.compile("//.*|<!--[\\s\\S]*?-->");
    static final Pattern TG = Pattern.compile("</?[A-Za-z][\\w.]*");

    EditText ed;
    LinearLayout tabs;
    Button pathBtn;
    File root, browseDir, current;
    ArrayList<File> openFiles = new ArrayList<>();
    SharedPreferences sp;
    AlertDialog permDlg;
    boolean started;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            buildUi();
        } catch (Throwable e) {
            showError(e);
        }
    }

    void showError(Throwable e) {
        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        TextView t = new TextView(this);
        t.setText("RALAT:\n" + sw);
        t.setTextIsSelectable(true);
        t.setTextSize(11);
        t.setPadding(20, 80, 20, 20);
        ScrollView sv = new ScrollView(this);
        sv.addView(t);
        setContentView(sv);
    }

    void buildUi() {
        sp = getSharedPreferences("ide", 0);
        root = new File(Environment.getExternalStorageDirectory(), "AppProjects");

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.parseColor("#1E1E1E"));
        page.setPadding(0, 60, 0, 0);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        pathBtn = btn("\uD83D\uDCC1 Projek", v -> { if (started) browse(browseDir); });
        pathBtn.setTextColor(Color.parseColor("#FFCA28"));
        bar.addView(pathBtn, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(btn("Simpan", v -> { save(); toast("Disimpan"); }));
        page.addView(bar);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        tabs = new LinearLayout(this);
        hs.addView(tabs);
        page.addView(hs);

        ed = new EditText(this);
        ed.setTypeface(Typeface.MONOSPACE);
        ed.setTextSize(14);
        ed.setTextColor(Color.parseColor("#D4D4D4"));
        ed.setBackgroundColor(Color.TRANSPARENT);
        ed.setGravity(Gravity.TOP | Gravity.START);
        ed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        ed.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) {}
            public void afterTextChanged(Editable s) { highlight(s); }
        });
        page.addView(ed, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);
    }

    boolean hasAccess() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        if (Build.VERSION.SDK_INT >= 23)
            return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        return true;
    }

    void askAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } else {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
        }
    }

    void showPerm() {
        if (permDlg != null && permDlg.isShowing()) return;
        permDlg = new AlertDialog.Builder(this).setTitle("Kebenaran diperlukan")
            .setMessage("CodeIDE perlu akses fail untuk simpan projek di folder AppProjects. Tekan butang, kemudian hidupkan suis untuk CodeIDE dan tekan kembali.")
            .setCancelable(false)
            .setPositiveButton("Beri kebenaran", (d, w) -> askAccess())
            .create();
        permDlg.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (root == null) return;
            if (!hasAccess()) { showPerm(); return; }
            if (permDlg != null) { permDlg.dismiss(); permDlg = null; }
            if (!started) {
                started = true;
                root.mkdirs();
                File d = new File(sp.getString("dir", root.getAbsolutePath()));
                if (!d.isDirectory() || !d.getAbsolutePath().startsWith(root.getAbsolutePath())) d = root;
                browse(d);
            }
        } catch (Throwable e) {
            showError(e);
        }
    }

    void browse(File d) {
        save();
        browseDir = d;
        sp.edit().putString("dir", d.getAbsolutePath()).apply();
        pathBtn.setText("\uD83D\uDCC1 " + d.getName());
        final File[] ks = d.listFiles() == null ? new File[0] : d.listFiles();
        Arrays.sort(ks, (a, b) -> {
            if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
            return a.getName().compareToIgnoreCase(b.getName());
        });
        final boolean atRoot = d.equals(root);
        final int off = atRoot ? 2 : 3;
        String[] items = new String[ks.length + off];
        items[0] = "+ Create new Project here...";
        items[1] = "+ Create new file here...";
        if (!atRoot) items[2] = "\u2B06 ..";
        for (int i = 0; i < ks.length; i++)
            items[i + off] = (ks[i].isDirectory() ? "\uD83D\uDCC1 " : "\uD83D\uDCC4 ") + ks[i].getName();
        final File dir = d;
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle(d.getAbsolutePath())
            .setItems(items, (x, i) -> {
                if (i == 0) newProject(dir);
                else if (i == 1) newFile(dir);
                else if (!atRoot && i == 2) browse(dir.getParentFile());
                else {
                    File f = ks[i - off];
                    if (f.isDirectory()) browse(f); else open(f);
                }
            })
            .setNegativeButton("Tutup", null).create();
        dlg.show();
        dlg.getListView().setOnItemLongClickListener((p, v, pos, id) -> {
            int k = pos - off;
            if (k >= 0 && k < ks.length) confirmDelete(ks[k]);
            return true;
        });
    }

    void newProject(final File parent) {
        final EditText n = new EditText(this);
        n.setHint("NamaProjek");
        new AlertDialog.Builder(this).setTitle("Projek baru").setView(n)
            .setPositiveButton("Cipta", (d, w) -> createProject(parent, n.getText().toString()))
            .setNegativeButton("Batal", null).show();
    }

    void createProject(File parent, String raw) {
        String n = raw.replaceAll("[^A-Za-z0-9_]", "");
        if (n.isEmpty()) { toast("Nama tidak sah"); return; }
        File d = new File(parent, n);
        if (d.exists()) { toast("Sudah wujud"); return; }
        String pkg = "com.mycompany." + n.toLowerCase();
        File src = new File(d, "src/" + pkg.replace('.', '/'));
        src.mkdirs();
        new File(d, "res/layout").mkdirs();
        new File(d, "res/values").mkdirs();
        write(new File(src, "MainActivity.java"),
            "package " + pkg + ";\n\nimport android.app.*;\nimport android.os.*;\n\npublic class MainActivity extends Activity {\n    @Override\n    public void onCreate(Bundle savedInstanceState) {\n        super.onCreate(savedInstanceState);\n        setContentView(R.layout.main);\n    }\n}\n");
        write(new File(d, "res/layout/main.xml"),
            "<?xml version='1.0' encoding='utf-8'?>\n<LinearLayout xmlns:android='http://schemas.android.com/apk/res/android'\n    android:layout_width='fill_parent'\n    android:layout_height='fill_parent'\n    android:orientation='vertical'>\n    <TextView android:text='Hello World'\n        android:layout_width='wrap_content'\n        android:layout_height='wrap_content'/>\n</LinearLayout>\n");
        write(new File(d, "AndroidManifest.xml"),
            "<?xml version='1.0' encoding='utf-8'?>\n<manifest xmlns:android='http://schemas.android.com/apk/res/android'\n    package='" + pkg + "'>\n    <application android:label='@string/app_name'>\n        <activity android:name='.MainActivity'>\n            <intent-filter>\n                <action android:name='android.intent.action.MAIN'/>\n                <category android:name='android.intent.category.LAUNCHER'/>\n            </intent-filter>\n        </activity>\n    </application>\n</manifest>\n");
        write(new File(d, "res/values/strings.xml"),
            "<?xml version='1.0' encoding='utf-8'?>\n<resources>\n    <string name='app_name'>" + n + "</string>\n</resources>\n");
        browse(d);
    }

    void newFile(final File dir) {
        final EditText n = new EditText(this);
        n.setHint("NamaFail.java");
        new AlertDialog.Builder(this).setTitle("Fail baru").setView(n)
            .setPositiveButton("Cipta", (d, w) -> {
                String s = n.getText().toString().trim();
                if (s.isEmpty() || s.contains("/")) return;
                File f = new File(dir, s);
                if (!f.exists()) write(f, "");
                open(f);
            }).setNegativeButton("Batal", null).show();
    }

    void confirmDelete(final File f) {
        new AlertDialog.Builder(this).setTitle("Padam " + f.getName() + "?")
            .setPositiveButton("Padam", (d, w) -> {
                deleteRec(f);
                String p = f.getAbsolutePath();
                for (File o : new ArrayList<>(openFiles))
                    if (o.getAbsolutePath().startsWith(p)) openFiles.remove(o);
                if (current != null && current.getAbsolutePath().startsWith(p)) {
                    current = null;
                    ed.setText("");
                }
                refreshTabs();
                browse(browseDir);
            }).setNegativeButton("Batal", null).show();
    }

    void deleteRec(File f) {
        File[] k = f.listFiles();
        if (k != null) for (File x : k) deleteRec(x);
        f.delete();
    }

    Button btn(String t, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(t);
        x.setTextColor(Color.WHITE);
        x.setBackgroundColor(Color.TRANSPARENT);
        x.setAllCaps(false);
        x.setOnClickListener(l);
        return x;
    }

    void refreshTabs() {
        tabs.removeAllViews();
        for (final File f : openFiles) {
            Button t = btn(f.getName(), v -> open(f));
            t.setTextColor(f.equals(current) ? Color.parseColor("#4FC3F7") : Color.GRAY);
            t.setOnLongClickListener(v -> { closeTab(f); return true; });
            tabs.addView(t);
        }
    }

    void closeTab(File f) {
        save();
        openFiles.remove(f);
        if (f.equals(current)) {
            current = null;
            if (!openFiles.isEmpty()) open(openFiles.get(openFiles.size() - 1));
            else { ed.setText(""); refreshTabs(); }
        } else refreshTabs();
    }

    void open(File f) {
        save();
        if (!openFiles.contains(f)) openFiles.add(f);
        current = f;
        ed.setText(read(f));
        refreshTabs();
    }

    void highlight(Editable s) {
        try {
            for (Object o : s.getSpans(0, s.length(), ForegroundColorSpan.class)) s.removeSpan(o);
            boolean xml = current != null && current.getName().toLowerCase().endsWith(".xml");
            if (xml) paint(s, TG, "#569CD6"); else paint(s, KW, "#569CD6");
            paint(s, ST, "#CE9178");
            paint(s, CM, "#6A9955");
        } catch (Throwable e) {
        }
    }

    void paint(Editable s, Pattern p, String c) {
        Matcher m = p.matcher(s);
        int col = Color.parseColor(c);
        while (m.find())
            s.setSpan(new ForegroundColorSpan(col), m.start(), m.end(), Editable.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    void save() {
        if (current != null && current.exists() && ed != null) write(current, ed.getText().toString());
    }

    @Override
    protected void onPause() { super.onPause(); save(); }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    static String read(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            in.read(b);
            return new String(b, "UTF-8");
        } catch (IOException e) { return ""; }
    }

    static void write(File f, String s) {
        try (FileOutputStream o = new FileOutputStream(f)) {
            o.write(s.getBytes("UTF-8"));
        } catch (IOException e) {}
    }
}

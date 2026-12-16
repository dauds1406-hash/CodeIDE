package com.mycompany.codeide;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.Arrays;
import java.util.regex.*;

public class MainActivity extends Activity {
    static final Pattern KW = Pattern.compile("\\b(public|private|protected|class|extends|implements|import|package|void|int|long|boolean|String|new|return|static|final|if|else|for|while|super|this|true|false|null|try|catch)\\b");
    static final Pattern ST = Pattern.compile("\"[^\"\\n]*\"");
    static final Pattern CM = Pattern.compile("//.*|<!--[\\s\\S]*?-->");
    static final Pattern TG = Pattern.compile("</?[A-Za-z][\\w.]*");

    EditText ed;
    LinearLayout tabs;
    Button projBtn;
    File root, proj, current;
    SharedPreferences sp;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            init();
        } catch (Throwable e) {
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
    }

    void init() {
        sp = getSharedPreferences("ide", 0);
        root = new File(getFilesDir(), "projects");
        root.mkdirs();
        if (projects().length == 0) createProject("MyApp1");

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.parseColor("#1E1E1E"));
        page.setPadding(0, 60, 0, 0);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        projBtn = btn("Projek", v -> showProjects());
        projBtn.setTextColor(Color.parseColor("#FFCA28"));
        bar.addView(projBtn, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(btn("+ Fail", v -> newFile()));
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

        File p = null;
        String last = sp.getString("last", "");
        for (File f : projects()) if (f.getName().equals(last)) p = f;
        if (p == null) p = projects()[0];
        openProject(p);
    }

    File[] projects() {
        File[] f = root.listFiles(x -> x.isDirectory());
        if (f == null) return new File[0];
        Arrays.sort(f);
        return f;
    }

    File[] files() {
        File[] f = proj == null ? null : proj.listFiles(x -> x.isFile());
        if (f == null) return new File[0];
        Arrays.sort(f);
        return f;
    }

    File createProject(String raw) {
        String n = raw.replaceAll("[^A-Za-z0-9_]", "");
        if (n.isEmpty()) return null;
        File d = new File(root, n);
        if (d.exists()) return d;
        d.mkdirs();
        String pkg = "com.mycompany." + n.toLowerCase();
        write(new File(d, "MainActivity.java"),
            "package " + pkg + ";\n\nimport android.app.*;\nimport android.os.*;\n\npublic class MainActivity extends Activity {\n    @Override\n    public void onCreate(Bundle savedInstanceState) {\n        super.onCreate(savedInstanceState);\n        setContentView(R.layout.main);\n    }\n}\n");
        write(new File(d, "main.xml"),
            "<?xml version='1.0' encoding='utf-8'?>\n<LinearLayout xmlns:android='http://schemas.android.com/apk/res/android'\n    android:layout_width='fill_parent'\n    android:layout_height='fill_parent'\n    android:orientation='vertical'>\n    <TextView android:text='Hello World'\n        android:layout_width='wrap_content'\n        android:layout_height='wrap_content'/>\n</LinearLayout>\n");
        write(new File(d, "AndroidManifest.xml"),
            "<?xml version='1.0' encoding='utf-8'?>\n<manifest xmlns:android='http://schemas.android.com/apk/res/android'\n    package='" + pkg + "'>\n    <application android:label='@string/app_name'>\n        <activity android:name='.MainActivity'>\n            <intent-filter>\n                <action android:name='android.intent.action.MAIN'/>\n                <category android:name='android.intent.category.LAUNCHER'/>\n            </intent-filter>\n        </activity>\n    </application>\n</manifest>\n");
        write(new File(d, "strings.xml"),
            "<?xml version='1.0' encoding='utf-8'?>\n<resources>\n    <string name='app_name'>" + n + "</string>\n</resources>\n");
        return d;
    }

    void openProject(File p) {
        save();
        proj = p;
        current = null;
        sp.edit().putString("last", p.getName()).apply();
        projBtn.setText("\uD83D\uDCC1 " + p.getName());
        File[] fs = files();
        if (fs.length > 0) {
            open(fs[0]);
        } else {
            ed.setText("");
            refreshTabs();
        }
    }

    void showProjects() {
        save();
        File[] ps = projects();
        final String[] items = new String[ps.length + 1];
        for (int i = 0; i < ps.length; i++) items[i] = ps[i].getName();
        items[ps.length] = "+ Projek baru";
        new AlertDialog.Builder(this).setTitle("Projek anda")
            .setItems(items, (d, i) -> {
                if (i == items.length - 1) newProject();
                else openProject(new File(root, items[i]));
            })
            .setNeutralButton("Padam projek ini", (d, w) -> confirmDelete(proj, true))
            .setNegativeButton("Tutup", null).show();
    }

    void newProject() {
        final EditText n = new EditText(this);
        n.setHint("NamaProjek");
        new AlertDialog.Builder(this).setTitle("Projek baru").setView(n)
            .setPositiveButton("Cipta", (d, w) -> {
                File p = createProject(n.getText().toString().trim());
                if (p == null) toast("Nama tidak sah"); else openProject(p);
            }).setNegativeButton("Batal", null).show();
    }

    void confirmDelete(final File f, final boolean isProject) {
        new AlertDialog.Builder(this).setTitle("Padam " + f.getName() + "?")
            .setPositiveButton("Padam", (d, w) -> {
                deleteRec(f);
                if (isProject) {
                    current = null;
                    proj = null;
                    File[] ps = projects();
                    if (ps.length == 0) createProject("MyApp1");
                    openProject(projects()[0]);
                } else {
                    current = null;
                    File[] fs = files();
                    if (fs.length > 0) open(fs[0]); else { ed.setText(""); refreshTabs(); }
                }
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
        for (final File f : files()) {
            Button t = btn(f.getName(), v -> open(f));
            t.setTextColor(f.equals(current) ? Color.parseColor("#4FC3F7") : Color.GRAY);
            t.setOnLongClickListener(v -> { confirmDelete(f, false); return true; });
            tabs.addView(t);
        }
    }

    void open(File f) {
        save();
        current = f;
        ed.setText(read(f));
        refreshTabs();
    }

    void newFile() {
        if (proj == null) return;
        final EditText n = new EditText(this);
        n.setHint("NamaFail.java");
        new AlertDialog.Builder(this).setTitle("Fail baru").setView(n)
            .setPositiveButton("Cipta", (d, w) -> {
                String s = n.getText().toString().trim();
                if (s.isEmpty() || s.contains("/")) return;
                File f = new File(proj, s);
                if (!f.exists()) write(f, "");
                open(f);
            }).setNegativeButton("Batal", null).show();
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

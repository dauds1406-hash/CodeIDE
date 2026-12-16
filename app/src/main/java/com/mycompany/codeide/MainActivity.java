package com.mycompany.codeide;

import android.app.Activity;
import android.app.AlertDialog;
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
    File dir, current;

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
        dir = new File(getFilesDir(), "MyApp");
        dir.mkdirs();
        String[] existing = dir.list();
        if (existing == null || existing.length == 0) {
            write(new File(dir, "MAIN.XML"),
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n    android:layout_width=\"fill_parent\"\n    android:layout_height=\"fill_parent\"\n    android:orientation=\"vertical\">\n    <TextView android:text=\"Hello World\"\n        android:layout_width=\"wrap_content\"\n        android:layout_height=\"wrap_content\"/>\n</LinearLayout>\n");
            write(new File(dir, "MAINACTIVITY.JAVA"),
                "package com.mycompany.myapp5;\n\nimport android.app.*;\nimport android.os.*;\n\npublic class MainActivity extends Activity {\n    /** Called when the activity is first created. */\n    @Override\n    public void onCreate(Bundle savedInstanceState) {\n        super.onCreate(savedInstanceState);\n        setContentView(R.layout.main);\n    }\n}\n");
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#1E1E1E"));
        root.setPadding(0, 60, 0, 0);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        tabs = new LinearLayout(this);
        hs.addView(tabs);
        bar.addView(hs, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(btn("+", v -> newFile()));
        bar.addView(btn("Simpan", v -> { save(); toast("Disimpan"); }));
        root.addView(bar);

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
        root.addView(ed, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        File[] fs = files();
        if (fs.length > 0) open(fs[0]);
    }

    File[] files() {
        File[] f = dir.listFiles();
        if (f == null) return new File[0];
        Arrays.sort(f);
        return f;
    }

    Button btn(String t, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(t);
        x.setTextColor(Color.WHITE);
        x.setBackgroundColor(Color.TRANSPARENT);
        x.setOnClickListener(l);
        return x;
    }

    void refreshTabs() {
        tabs.removeAllViews();
        for (final File f : files()) {
            Button t = btn(f.getName(), v -> open(f));
            t.setTextColor(f.equals(current) ? Color.parseColor("#4FC3F7") : Color.GRAY);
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
        if (current != null && ed != null) write(current, ed.getText().toString());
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

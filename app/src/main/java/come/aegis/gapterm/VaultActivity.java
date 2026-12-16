package com.aegis.gapterm;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.*;

import java.security.SecureRandom;

public class VaultActivity extends Activity {
    private Vault vault;
    private EditText url, token, gap, key, notes;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        vault = new Vault(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(24, 48, 24, 24);

        root.addView(label("VAULT (encrypted on this phone)"));
        root.addView(label("Render link"));
        url = field("https://gapterm-xxxx.onrender.com", vault.get("url"), 1);
        root.addView(url);
        root.addView(label("Token override (leave empty: the app has it built in)"));
        token = field("token", vault.get("token"), 1);
        root.addView(token);

        LinearLayout tr = new LinearLayout(this);
        Button gen = btn("Generate token");
        gen.setOnClickListener(v -> {
            byte[] r = new byte[24];
            new SecureRandom().nextBytes(r);
            StringBuilder sb = new StringBuilder();
            for (byte x : r) sb.append(String.format("%02x", x));
            token.setText(sb.toString());
            toast("Generated. Save, then paste the same value into Render's TOKEN env var.");
        });
        Button copy = btn("Copy token");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("token", token.getText().toString()));
            toast("Copied");
        });
        tr.addView(gen);
        tr.addView(copy);
        root.addView(tr);

        root.addView(label("Gap Cloud SSH command"));
        String g = vault.get("gap_cmd");
        gap = field("ssh ...", g.isEmpty() ? "ssh -p 2121 free@gap-node-01-u3.vm.elestio.app" : g, 1);
        root.addView(gap);

        root.addView(label("SSH private key (use 'Save key' in the terminal to fill this)"));
        key = field("-----BEGIN OPENSSH PRIVATE KEY-----", vault.get("ssh_key"), 6);
        root.addView(key);

        root.addView(label("Notes (claim link, Basic Auth password, etc.)"));
        notes = field("notes", vault.get("notes"), 5);
        root.addView(notes);

        LinearLayout br = new LinearLayout(this);
        Button save = btn("Save");
        save.setOnClickListener(v -> {
            vault.put("url", url.getText().toString().trim());
            vault.put("token", token.getText().toString().trim());
            vault.put("gap_cmd", gap.getText().toString().trim());
            vault.put("ssh_key", key.getText().toString().trim());
            vault.put("notes", notes.getText().toString());
            toast("Saved");
            finish();
        });
        Button wipe = btn("Wipe vault");
        wipe.setOnClickListener(v -> {
            vault.clearAll();
            url.setText(""); token.setText(""); gap.setText(""); key.setText(""); notes.setText("");
            toast("Wiped");
        });
        br.addView(save);
        br.addView(wipe);
        root.addView(br);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    private TextView label(String t) {
        TextView x = new TextView(this);
        x.setText(t);
        x.setTextColor(Color.parseColor("#33FF66"));
        x.setTextSize(12);
        x.setPadding(0, 20, 0, 4);
        return x;
    }

    private EditText field(String hint, String val, int lines) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(val);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.GRAY);
        e.setTextSize(12);
        e.setTypeface(Typeface.MONOSPACE);
        e.setGravity(Gravity.TOP);
        if (lines > 1) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            e.setMinLines(lines);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            e.setSingleLine(true);
        }
        return e;
    }

    private Button btn(String t) {
        Button x = new Button(this);
        x.setText(t);
        x.setAllCaps(false);
        return x;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}

package com.aegis.gapterm;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

import okhttp3.*;

public class MainActivity extends Activity {
    private static final String END = "-----END OPENSSH PRIVATE KEY-----";
    private static final String BEGIN = "-----BEGIN OPENSSH PRIVATE KEY-----";

    private TextView out;
    private ScrollView sv;
    private EditText in;
    private WebSocket ws;
    private Vault vault;
    private final OkHttpClient client = new OkHttpClient();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final StringBuilder buf = new StringBuilder();
    private final StringBuilder cap = new StringBuilder();
    private volatile boolean capturing = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        vault = new Vault(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(12, 40, 12, 12);

        LinearLayout top = row();
        Button bVault = btn("Vault");
        bVault.setOnClickListener(v -> startActivity(new Intent(this, VaultActivity.class)));
        Button bConn = btn("Connect");
        bConn.setOnClickListener(v -> connect());
        Button bGap = btn("Gap SSH");
        bGap.setOnClickListener(v -> {
            String c = vault.get("gap_cmd");
            if (c.isEmpty()) c = "ssh -p 2121 free@gap-node-01-u3.vm.elestio.app";
            sendRaw(c + "\n");
        });
        Button bPub = btn("Pubkey");
        bPub.setOnClickListener(v -> sendRaw("cat ~/.ssh/id_ed25519.pub\n"));
        Button bSave = btn("Save key");
        bSave.setOnClickListener(v -> saveKey());
        top.addView(bVault); top.addView(bConn); top.addView(bGap); top.addView(bPub); top.addView(bSave);
        root.addView(scroll(top));

        out = new TextView(this);
        out.setTextColor(Color.parseColor("#33FF66"));
        out.setTypeface(Typeface.MONOSPACE);
        out.setTextSize(12);
        out.setTextIsSelectable(true);
        sv = new ScrollView(this);
        sv.addView(out);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout keys = row();
        keys.addView(keyBtn("Ctrl+C", "\u0003"));
        keys.addView(keyBtn("Ctrl+D", "\u0004"));
        keys.addView(keyBtn("Tab", "\t"));
        keys.addView(keyBtn("Up", "\u001b[A"));
        Button clear = btn("Clear");
        clear.setOnClickListener(v -> { buf.setLength(0); out.setText(""); });
        keys.addView(clear);
        root.addView(scroll(keys));

        in = new EditText(this);
        in.setHint("command");
        in.setTextColor(Color.WHITE);
        in.setHintTextColor(Color.GRAY);
        in.setTextSize(13);
        in.setSingleLine(true);
        in.setTypeface(Typeface.MONOSPACE);
        in.setImeOptions(EditorInfo.IME_ACTION_SEND);
        in.setOnEditorActionListener((v, a, e) -> { sendLine(); return true; });
        Button send = btn("Send");
        send.setOnClickListener(v -> sendLine());
        LinearLayout bottom = row();
        bottom.addView(in, new LinearLayout.LayoutParams(0, -2, 1));
        bottom.addView(send);
        root.addView(bottom);

        setContentView(root);
        append("1) Vault: add Render link\n2) Connect\n3) Gap SSH\n");
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private HorizontalScrollView scroll(LinearLayout l) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.addView(l);
        return h;
    }

    private Button btn(String t) {
        Button x = new Button(this);
        x.setText(t);
        x.setAllCaps(false);
        x.setTextSize(12);
        return x;
    }

    private Button keyBtn(String label, final String seq) {
        Button x = btn(label);
        x.setOnClickListener(v -> sendRaw(seq));
        return x;
    }

    private void sendRaw(String s) {
        if (ws == null) { append("Not connected.\n"); return; }
        ws.send(s);
    }

    private void connect() {
        if (ws != null) ws.close(1000, "bye");
        String u = vault.get("url").trim();
        String t = vault.get("token").trim();
        if (t.isEmpty()) t = BuildConfig.TOKEN;
        if (u.isEmpty()) { append("Open Vault and add the Render link.\n"); return; }
        if (t.isEmpty()) { append("No token: set the TOKEN secret in GitHub and rebuild, or add one in Vault.\n"); return; }
        u = u.replaceFirst("^https://", "wss://").replaceFirst("^http://", "ws://");
        if (!u.startsWith("ws")) u = "wss://" + u;
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        String full = u + "/?token=" + Uri.encode(t);
        append("Connecting...\n");
        ws = client.newWebSocket(new Request.Builder().url(full).build(), new WebSocketListener() {
            @Override public void onOpen(WebSocket w, Response r) {
                append("[connected]\n");
                String k = vault.get("ssh_key");
                if (!k.isEmpty()) {
                    w.send("\u0001KEY:" + Base64.encodeToString(k.getBytes(), Base64.NO_WRAP));
                }
            }
            @Override public void onMessage(WebSocket w, String text) { onText(text); }
            @Override public void onClosed(WebSocket w, int c, String reason) {
                append("\n[closed " + c + " " + reason + "]\n");
            }
            @Override public void onFailure(WebSocket w, Throwable t, Response r) {
                append("\n[error] " + t.getMessage() + "\n(Render free tier may be waking up; retry in ~50s)\n");
            }
        });
    }

    private void saveKey() {
        if (ws == null) { append("Not connected.\n"); return; }
        synchronized (cap) { cap.setLength(0); }
        capturing = true;
        ws.send("cat ~/.ssh/id_ed25519\n");
        ui.postDelayed(() -> {
            if (capturing) { capturing = false; append("[save key timed out]\n"); }
        }, 6000);
    }

    private void onText(String text) {
        if (capturing) {
            String c;
            synchronized (cap) { cap.append(text.replace("\r", "")); c = cap.toString(); }
            int s = c.indexOf(BEGIN), e = c.indexOf(END);
            if (s >= 0 && e > s) {
                vault.put("ssh_key", c.substring(s, e + END.length()));
                capturing = false;
                append("[ssh key saved to vault]\n");
            }
            return;
        }
        append(text);
    }

    private void sendLine() {
        if (ws == null) { append("Not connected.\n"); return; }
        ws.send(in.getText().toString() + "\n");
        in.setText("");
    }

    private void append(final String s) {
        final String clean = s
                .replaceAll("\u001B\\[[0-9;?]*[ -/]*[@-~]", "")
                .replaceAll("\u001B\\][^\u0007]*\u0007", "")
                .replace("\r", "");
        ui.post(() -> {
            buf.append(clean);
            if (buf.length() > 30000) buf.delete(0, buf.length() - 30000);
            out.setText(buf.toString());
            sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
        });
    }
}

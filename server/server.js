const http = require("http");
const fs = require("fs");
const crypto = require("crypto");
const { WebSocketServer } = require("ws");
const { spawn, spawnSync } = require("child_process");

const TOKEN = process.env.TOKEN || "";
const server = http.createServer((q, r) => r.end("gapterm ok"));
const wss = new WebSocketServer({ server });

function okToken(t) {
  const a = Buffer.from(t || "");
  const b = Buffer.from(TOKEN);
  return (
    TOKEN.length > 0 && a.length === b.length && crypto.timingSafeEqual(a, b)
  );
}

wss.on("connection", (ws, req) => {
  const u = new URL(req.url, "http://x");
  if (!okToken(u.searchParams.get("token"))) {
    ws.close(1008, "unauthorized");
    return;
  }
  const sh = spawn("script", ["-qfc", "bash -i", "/dev/null"], {
    cwd: "/root",
    env: {
      ...process.env,
      TOKEN: "",
      TERM: "dumb",
      HOME: "/root",
      PS1: "\\w $ ",
    },
  });
  const send = (d) => {
    if (ws.readyState === 1) ws.send(d.toString());
  };
  sh.stdout.on("data", send);
  sh.stderr.on("data", send);

  ws.on("message", (m) => {
    const s = m.toString();
    if (s.startsWith("\x01KEY:")) {
      // restore SSH key from the app vault
      try {
        const pem =
          Buffer.from(s.slice(5), "base64").toString("utf8").trim() + "\n";
        fs.mkdirSync("/root/.ssh", { recursive: true });
        fs.writeFileSync("/root/.ssh/id_ed25519", pem, { mode: 0o600 });
        const pub = spawnSync("ssh-keygen", [
          "-y",
          "-f",
          "/root/.ssh/id_ed25519",
        ]);
        if (pub.status === 0)
          fs.writeFileSync("/root/.ssh/id_ed25519.pub", pub.stdout);
        send("[ssh key restored from vault]\n");
      } catch (e) {
        send("[key restore failed]\n");
      }
      return;
    }
    sh.stdin.write(s);
  });
  ws.on("close", () => sh.kill("SIGKILL"));
  sh.on("exit", () => ws.close());
});

server.listen(process.env.PORT || 3000, () => console.log("listening"));

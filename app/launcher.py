"""Spcheats Panel: отдельное приложение для управления модом. Только стандартная библиотека Python 3.8+."""
import argparse, json, os, platform, shutil, subprocess, sys, threading, time, webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

HERE = Path(__file__).resolve().parent
DEFAULTS = {"aim": False, "aura": False, "esp": False, "range": 4.2,
            "espRange": 48, "aimSmooth": 1.0, "targetMode": 0,
            "rotMode": 0, "turnSpeed": 30.0, "mods": []}


def default_config_dir():
    system = platform.system()
    if system == "Windows":
        return Path(os.environ.get("APPDATA", Path.home())) / ".minecraft" / "config"
    if system == "Darwin":
        return Path.home() / "Library/Application Support/minecraft/config"
    return Path.home() / ".minecraft" / "config"


def make_handler(cfg_dir, port):
    cfg, status = cfg_dir / "spcheats.json", cfg_dir / "spcheats_status.json"

    class H(BaseHTTPRequestHandler):
        def log_message(self, *a):
            pass

        def _host_ok(self):
            return self.headers.get("Host", "") in (f"127.0.0.1:{port}", f"localhost:{port}")

        def _send(self, code, body, ctype="application/json"):
            data = body if isinstance(body, bytes) else body.encode("utf-8")
            self.send_response(code)
            self.send_header("Content-Type", ctype + "; charset=utf-8")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)

        def do_GET(self):
            if not self._host_ok():
                return self._send(403, "{}")
            if self.path in ("/", "/index.html"):
                return self._send(200, (HERE / "index.html").read_bytes(), "text/html")
            if self.path == "/api/state":
                state = dict(DEFAULTS)
                try:
                    state.update(json.loads(cfg.read_text("utf-8")))
                except Exception:
                    pass
                st = {"alive": False, "singleplayer": False}
                try:
                    st = json.loads(status.read_text("utf-8"))
                    st["alive"] = time.time() * 1000 - st.get("time", 0) < 5000
                except Exception:
                    pass
                return self._send(200, json.dumps({"config": state, "status": st, "path": str(cfg)}))
            self._send(404, "{}")

        def do_POST(self):
            if not self._host_ok() or self.path != "/api/config":
                return self._send(403, "{}")
            try:
                n = int(self.headers.get("Content-Length", 0))
                data = json.loads(self.rfile.read(n))
                clean = {k: type(v)(data[k]) for k, v in DEFAULTS.items() if k in data}
                cfg_dir.mkdir(parents=True, exist_ok=True)
                tmp = cfg.with_suffix(".tmp")
                tmp.write_text(json.dumps(clean, indent=2), "utf-8")
                tmp.replace(cfg)
                self._send(200, '{"ok":true}')
            except Exception as e:
                self._send(400, json.dumps({"error": str(e)}))

    return H


def open_window(url):
    """Пытаемся открыть как отдельное окно-приложение (Edge/Chrome --app), иначе обычный браузер."""
    candidates = []
    if platform.system() == "Windows":
        for base in (os.environ.get("PROGRAMFILES(X86)"), os.environ.get("PROGRAMFILES"), os.environ.get("LOCALAPPDATA")):
            if base:
                candidates += [Path(base) / "Microsoft/Edge/Application/msedge.exe",
                               Path(base) / "Google/Chrome/Application/chrome.exe"]
    else:
        candidates = [shutil.which(x) for x in ("google-chrome", "chromium", "chromium-browser", "microsoft-edge")]
    for c in candidates:
        if c and Path(c).exists():
            subprocess.Popen([str(c), f"--app={url}", "--window-size=1280,800"])
            return
    webbrowser.open(url)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", type=Path, default=default_config_dir(), help="папка .minecraft/config")
    ap.add_argument("--port", type=int, default=48555)
    ap.add_argument("--no-window", action="store_true")
    a = ap.parse_args()
    srv = ThreadingHTTPServer(("127.0.0.1", a.port), make_handler(a.dir, a.port))
    url = f"http://127.0.0.1:{a.port}/"
    print(f"Панель: {url}\nКонфиг: {a.dir}\nCtrl+C для выхода")
    if not a.no_window:
        threading.Timer(0.5, open_window, args=(url,)).start()
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()

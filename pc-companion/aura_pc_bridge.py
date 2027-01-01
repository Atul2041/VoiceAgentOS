"""
AURA AI — Free Open-Source Windows PC Companion Bridge (MIT License)
Provides:
  1) Free Neural Hindi/English TTS via Microsoft Edge-TTS (hi-IN-SwaraNeural, hi-IN-MadhurNeural, en-IN-NeerjaNeural)
  2) Live PC Telemetry (CPU, RAM, Disk, Battery)
  3) Safe Remote PC Control from Android (open app, type text, volume/media, lock screen, optional cmd)
  4) Optional Local Free AI via Ollama (just point AURA's Custom AI URL to http://<PC_IP>:11434/v1/chat/completions)

Run: start_aura_pc.bat  OR  python aura_pc_bridge.py
"""
import asyncio
import ctypes
import io
import os
import secrets
import socket
import subprocess
import webbrowser
from typing import Any, Dict

import edge_tts
import psutil
from fastapi import FastAPI, Header, HTTPException
from fastapi.responses import Response
from pydantic import BaseModel

try:
    import pyautogui
except Exception:
    pyautogui = None

PORT = int(os.environ.get("AURA_PC_PORT", "8787"))
TOKEN_FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), ".aura_token")

if os.environ.get("AURA_TOKEN"):
    PAIR_TOKEN = os.environ["AURA_TOKEN"].strip()
elif os.path.exists(TOKEN_FILE):
    PAIR_TOKEN = open(TOKEN_FILE, "r", encoding="utf-8").read().strip()
else:
    PAIR_TOKEN = secrets.token_hex(8)
    with open(TOKEN_FILE, "w", encoding="utf-8") as f:
        f.write(PAIR_TOKEN)

app = FastAPI(title="AURA AI PC Companion Bridge", version="2.1.0")


def _check_token(x_aura_token: str | None) -> None:
    if not PAIR_TOKEN:
        return
    if (x_aura_token or "").strip() != PAIR_TOKEN:
        raise HTTPException(status_code=401, detail="Invalid X-AURA-Token")


def _local_ip() -> str:
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("8.8.8.8", 80))
        ip = s.getsockname()[0]
        s.close()
        return ip
    except Exception:
        return "127.0.0.1"


class TtsRequest(BaseModel):
    text: str
    voice: str = "hi-IN-SwaraNeural"


class ActionRequest(BaseModel):
    action: str
    params: Dict[str, Any] = {}


@app.get("/health")
def health():
    return {"ok": True, "service": "AURA PC Bridge", "version": "2.1.0"}


@app.get("/status")
def status(x_aura_token: str | None = Header(default=None)):
    _check_token(x_aura_token)
    bat = psutil.sensors_battery()
    disk = psutil.disk_usage(os.path.abspath(os.sep))
    return {
        "hostname": socket.gethostname(),
        "cpu_pct": psutil.cpu_percent(interval=0.2),
        "ram_pct": psutil.virtual_memory().percent,
        "disk_pct": disk.percent,
        "battery_pct": int(bat.percent) if bat else None,
        "charging": bool(bat.power_plugged) if bat else None,
    }


@app.post("/tts")
async def tts(req: TtsRequest, x_aura_token: str | None = Header(default=None)):
    _check_token(x_aura_token)
    clean = req.text.strip()
    if not clean:
        raise HTTPException(status_code=400, detail="Empty text")
    voice = req.voice.strip() or "hi-IN-SwaraNeural"
    communicate = edge_tts.Communicate(clean, voice)
    buf = io.BytesIO()
    async for chunk in communicate.stream():
        if chunk["type"] == "audio":
            buf.write(chunk["data"])
    audio_bytes = buf.getvalue()
    if not audio_bytes:
        raise HTTPException(status_code=500, detail="Edge-TTS returned empty audio")
    return Response(content=audio_bytes, media_type="audio/mpeg")


@app.post("/action")
def action(req: ActionRequest, x_aura_token: str | None = Header(default=None)):
    _check_token(x_aura_token)
    act = req.action.strip().lower()
    p = req.params or {}

    if act == "open_app":
        target = str(p.get("target", "")).strip()
        if not target:
            return {"ok": False, "message": "Missing target"}
        if target.startswith("http://") or target.startswith("https://") or "." in target and " " not in target:
            url = target if target.startswith("http") else f"https://{target}"
            webbrowser.open(url)
            return {"ok": True, "message": f"PC पर {url} खोल दिया गया।"}
        aliases = {
            "chrome": "chrome",
            "notepad": "notepad",
            "calc": "calc",
            "calculator": "calc",
            "explorer": "explorer",
            "cmd": "cmd",
            "code": "code",
            "vscode": "code",
            "settings": "ms-settings:",
        }
        cmd = aliases.get(target.lower(), target)
        subprocess.Popen(f'start "" "{cmd}"', shell=True)
        return {"ok": True, "message": f"PC पर '{target}' खोला जा रहा है।"}

    if act == "type_text":
        if pyautogui is None:
            return {"ok": False, "message": "pyautogui इंस्टॉल नहीं है (pip install pyautogui)"}
        text = str(p.get("text", ""))
        pyautogui.typewrite(text, interval=0.02)
        return {"ok": True, "message": "PC पर टेक्स्ट टाइप कर दिया गया।"}

    if act == "media":
        if pyautogui is None:
            return {"ok": False, "message": "pyautogui इंस्टॉल नहीं है"}
        key_map = {
            "volume_up": "volumeup",
            "volume_down": "volumedown",
            "mute": "volumemute",
            "play_pause": "playpause",
        }
        key = key_map.get(str(p.get("command", "")).lower())
        if not key:
            return {"ok": False, "message": "Unknown media command"}
        pyautogui.press(key)
        return {"ok": True, "message": f"PC मीडिया कमांड '{key}' चलाया गया।"}

    if act == "lock_screen":
        if os.name == "nt":
            ctypes.windll.user32.LockWorkStation()
            return {"ok": True, "message": "PC स्क्रीन लॉक कर दी गई।"}
        return {"ok": False, "message": "Lock screen is supported on Windows."}

    if act == "run_cmd":
        cmd = str(p.get("command", "")).strip()
        if not cmd:
            return {"ok": False, "message": "Empty command"}
        out = subprocess.run(cmd, shell=True, capture_output=True, text=True, timeout=15)
        summary = (out.stdout or out.stderr or "Done").strip()[:300]
        return {"ok": out.returncode == 0, "message": f"PC Output: {summary}"}

    return {"ok": False, "message": f"Unknown action: {act}"}


if __name__ == "__main__":
    import uvicorn

    ip = _local_ip()
    print("=" * 56)
    print("  AURA AI — Free Windows PC Companion Bridge v2.1.0")
    print("=" * 56)
    print(f"  PC Link URL  : http://{ip}:{PORT}")
    print(f"  Pairing Token: {PAIR_TOKEN}")
    print("  Edge-TTS     : FREE (hi-IN-SwaraNeural / hi-IN-MadhurNeural)")
    print("  Put this URL & Token in AURA AI -> Hub -> PC Link!")
    print("=" * 56)
    uvicorn.run(app, host="0.0.0.0", port=PORT)

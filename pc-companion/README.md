# AURA AI — Free Windows PC Companion Bridge (MIT Open-Source)

Connect your Windows PC to the **AURA AI** Android app for **₹0 / FREE** — no paid subscription required!

## What You Get
1. **Free Natural Hindi / Indian English Voice (`Edge-TTS`)**
   - `hi-IN-SwaraNeural` (Hindi Female — super natural)
   - `hi-IN-MadhurNeural` (Hindi Male)
   - `en-IN-NeerjaNeural` (Indian English Female)
   - Runs without a GPU or paid API key!
2. **PC ⇄ Phone Remote Control over Wi-Fi**
   - Check live PC CPU / RAM / Disk / Battery (`pc_status`)
   - Open apps & websites (`pc_open_app`)
   - Type text (`pc_type_text`)
   - Volume & Play/Pause media control (`pc_media_control`)
   - Lock screen (`pc_lock_screen`, asks confirmation)
   - Run shell commands (`pc_run_command`, asks confirmation)
3. **Optional Free Local AI Brain (Ollama)**
   - Install free **Ollama** (`https://ollama.com`) on your PC, pull a model (e.g., `ollama pull qwen2.5:7b`), and paste `http://<PC_IP>:11434/v1/chat/completions` into **AURA AI → Settings → Custom / Ollama URL**.

## Quick Setup (Windows)
1. Install Python 3.10+ from `https://python.org` (check **"Add Python to PATH"**).
2. Download this `pc-companion` folder and double-click **`start_aura_pc.bat`**.
3. Copy the **`PC Link URL`** (e.g. `http://192.168.1.12:8787`) and **`Pairing Token`** shown in the terminal.
4. On your phone, open **AURA AI → Hub → PC ⇄ Phone Link**, paste the URL + Token, tap **Save & Test**.
5. Optional: To get free neural Hindi voice, go to **Settings → TTS** and pick **`Edge-TTS (PC Link — FREE)`**!

## Control From Anywhere (Outside Home Wi-Fi — Free)
Install free **Tailscale** (`https://tailscale.com`) on both your Windows PC and Android phone, then use your PC's Tailscale IP (`http://100.x.x.x:8787`). Zero port forwarding needed!

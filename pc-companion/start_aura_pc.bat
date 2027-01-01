@echo off
title AURA AI PC Companion Bridge (FREE)
echo Installing required open-source packages...
pip install -r requirements.txt
echo.
echo Starting AURA AI PC Bridge on port 8787...
python aura_pc_bridge.py
pause

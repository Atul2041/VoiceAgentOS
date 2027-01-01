#!/usr/bin/env python3
"""
AURA AI Offline ECDSA P-256 License Key Generator (Zero pip dependencies — uses openssl!).

Keep your `aura_license_private.pem` STRICTLY SECRET and NEVER commit it to GitHub.

Examples:
  # 30-day key locked to one phone:
  python3 aura_keygen.py --key /path/to/aura_license_private.pem --device A3F9-8C12-4E7B --days 30

  # Lifetime key locked to one phone:
  python3 aura_keygen.py --key /path/to/aura_license_private.pem --device A3F9-8C12-4E7B --lifetime

  # Signed Owner/Dev MASTER key (works on any device — guard it carefully!):
  python3 aura_keygen.py --key /path/to/aura_license_private.pem --device ALL --lifetime --plan MASTER
"""

import argparse
import base64
import subprocess
import sys
import tempfile
import time
from pathlib import Path


def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate AURA AI ECDSA P-256 signed license keys.")
    parser.add_argument("--key", required=True, help="Path to your private ECDSA PEM key (NEVER commit this!)")
    parser.add_argument("--device", required=True, help="User Device Code (XXXX-XXXX-XXXX) or ALL for Master key")
    parser.add_argument("--days", type=int, default=0, help="Validity in days from today (ignored if --lifetime)")
    parser.add_argument("--lifetime", action="store_true", help="Issue a lifetime key (expiry=0)")
    parser.add_argument("--plan", default="", help="Optional plan label (default: LIFETIME / PRO-Xd / MASTER)")
    args = parser.parse_args()

    key_path = Path(args.key).expanduser()
    if not key_path.exists():
        print(f"ERROR: Private key not found: {key_path}", file=sys.stderr)
        return 1

    device = args.device.strip().upper()
    if device == "MASTER":
        device = "ALL"

    if args.lifetime or args.days <= 0:
        expiry_day = 0
        default_plan = "MASTER" if device == "ALL" else "LIFETIME"
    else:
        today_day = int(time.time() // 86400)
        expiry_day = today_day + args.days
        default_plan = f"PRO-{args.days}D"

    plan = (args.plan.strip().upper() or default_plan).replace("|", "-")
    payload = f"v1|{device}|{expiry_day}|{plan}".encode("utf-8")

    with tempfile.NamedTemporaryFile(delete=False) as pf, tempfile.NamedTemporaryFile(delete=False) as sf:
        pf.write(payload)
        payload_file = pf.name
        sig_file = sf.name

    try:
        proc = subprocess.run(
            ["openssl", "dgst", "-sha256", "-sign", str(key_path), "-out", sig_file, payload_file],
            capture_output=True,
            text=True,
        )
        if proc.returncode != 0:
            print(f"ERROR running openssl: {proc.stderr}", file=sys.stderr)
            return 2
        sig_bytes = Path(sig_file).read_bytes()
    finally:
        Path(payload_file).unlink(missing_ok=True)
        Path(sig_file).unlink(missing_ok=True)

    token = f"AURA1.{b64url(payload)}.{b64url(sig_bytes)}"
    print("=== AURA AI LICENSE KEY ===")
    print(f"Device : {device}")
    print(f"Plan   : {plan}")
    print(f"Expiry : {'LIFETIME' if expiry_day == 0 else time.strftime('%Y-%m-%d', time.gmtime(expiry_day * 86400))}")
    print("\n" + token + "\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

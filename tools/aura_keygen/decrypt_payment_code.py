#!/usr/bin/env python3
"""
AURA AI Wallet — APAY1 Encrypted Payment Code Decryptor & 120s Validator (Reference Script).
Zero pip dependencies beyond `openssl` (or port directly to Cloudflare Workers WebCrypto).

Keep `aura_payment_enc_private.pem` STRICTLY on your server / offline — NEVER commit it to GitHub!

Example:
  python3 decrypt_payment_code.py --key /path/to/aura_payment_enc_private.pem --code "APAY1...."
"""

import argparse
import base64
import hashlib
import json
import subprocess
import sys
import tempfile
import time
from pathlib import Path


def b64url_decode(s: str) -> bytes:
    pad = "=" * ((4 - len(s) % 4) % 4)
    return base64.urlsafe_b64decode(s + pad)


def decrypt_apay1(priv_key_path: Path, token: str) -> dict:
    clean = token.strip()
    if "code=" in clean:
        from urllib.parse import parse_qs, urlparse
        qs = parse_qs(urlparse(clean).query)
        clean = qs.get("code", [clean])[0].strip()

    parts = clean.split(".")
    if len(parts) != 4 or parts[0] != "APAY1":
        raise ValueError("Invalid APAY1 token format")

    eph_pub_der = b64url_decode(parts[1])
    iv = b64url_decode(parts[2])
    cipher_and_tag = b64url_decode(parts[3])
    if len(iv) != 12 or len(cipher_and_tag) < 17:
        raise ValueError("Invalid IV or ciphertext length")

    ciphertext = cipher_and_tag[:-16]
    tag = cipher_and_tag[-16:]

    with tempfile.TemporaryDirectory() as td:
        td_path = Path(td)
        eph_pub_file = td_path / "eph_pub.der"
        eph_pub_pem = td_path / "eph_pub.pem"
        secret_file = td_path / "shared.bin"
        eph_pub_file.write_bytes(eph_pub_der)

        subprocess.run(
            ["openssl", "ec", "-pubin", "-inform", "DER", "-in", str(eph_pub_file), "-out", str(eph_pub_pem)],
            check=True, capture_output=True,
        )
        subprocess.run(
            ["openssl", "pkeyutl", "-derive", "-inkey", str(priv_key_path), "-peerkey", str(eph_pub_pem), "-out", str(secret_file)],
            check=True, capture_output=True,
        )
        shared_secret = secret_file.read_bytes()

    aes_key = hashlib.sha256(shared_secret + b"AURA-PAY-ENC-v1").digest()

    try:
        from cryptography.hazmat.primitives.ciphers.aead import AESGCM
        plaintext = AESGCM(aes_key).decrypt(iv, ciphertext + tag, b"APAY1")
    except ImportError as exc:
        raise RuntimeError(
            "Install `cryptography` (pip install cryptography) for AES-256-GCM decryption, "
            "or use WebCrypto/Node crypto.createDecipheriv('aes-256-gcm', key, iv) on Cloudflare Workers."
        ) from exc

    return json.loads(plaintext.decode("utf-8"))


def main() -> int:
    parser = argparse.ArgumentParser(description="Decrypt and validate AURA Wallet APAY1 payment codes.")
    parser.add_argument("--key", required=True, help="Path to aura_payment_enc_private.pem (NEVER commit!)")
    parser.add_argument("--code", required=True, help="APAY1.... token or full payment URL with ?code=")
    args = parser.parse_args()

    payload = decrypt_apay1(Path(args.key).expanduser(), args.code)
    now_sec = int(time.time())
    exp = int(payload.get("exp", 0))
    remaining = exp - now_sec
    pub_hash = hashlib.sha256(f"AURA-PUB-v1:{payload['d'].upper()}".encode("utf-8")).hexdigest()

    print("=== AURA WALLET APAY1 DECRYPTED ===")
    print(f"Device Code : {payload['d']}")
    print(f"Public Hash : {pub_hash}")
    print(f"Session ID  : {payload['s']}")
    print(f"Plan Code   : {payload['p']}")
    print(f"Remaining   : {remaining}s")
    if remaining <= 0:
        print("STATUS      : EXPIRED (120s door closed — reject payment!)")
        return 2
    print("STATUS      : VALID & OPEN (create checkout session now)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

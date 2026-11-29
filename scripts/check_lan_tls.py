#!/usr/bin/env python3
"""Validate LAN TLS files before an operator starts the Messenger listener.

This command is read-only: it does not start a server, open a port, change a
firewall, or print private-key contents.
"""
import argparse
import base64
import hashlib
import ipaddress
import os
from pathlib import Path
import shutil
import stat
import subprocess
import sys


def _run(args, input_bytes=None):
    try:
        result = subprocess.run(
            ["openssl", *args], stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=True, input=input_bytes,
        )
    except FileNotFoundError as exc:
        raise RuntimeError("openssl_not_found") from exc
    except subprocess.CalledProcessError as exc:
        raise RuntimeError("openssl_validation_failed") from exc
    return result.stdout


def validate(cert_path: str, key_path: str, ip_text: str) -> str:
    if not shutil.which("openssl"):
        raise RuntimeError("openssl_not_found")
    try:
        address = ipaddress.ip_address(ip_text)
    except ValueError as exc:
        raise ValueError("literal_ip_required") from exc
    if (address.is_loopback or address.is_unspecified or address.is_multicast
            or address.is_reserved or not (address.is_private or address.is_link_local)):
        raise ValueError("usable_private_or_link_local_ip_required")

    cert = Path(cert_path)
    key = Path(key_path)
    for path in (cert, key):
        if path.is_symlink() or not path.is_file() or not os.access(path, os.R_OK):
            raise RuntimeError("tls_file_missing_or_unsafe")

    if os.name == "posix" and stat.S_IMODE(key.stat().st_mode) & 0o077:
        raise RuntimeError("private_key_permissions_too_open")

    _run(["x509", "-in", str(cert), "-noout", "-checkend", "0"])
    _run(["x509", "-in", str(cert), "-noout", "-checkip", address.compressed])

    eku = _run(["x509", "-in", str(cert), "-noout", "-ext", "extendedKeyUsage"])
    if b"TLS Web Server Authentication" not in eku and b"serverAuth" not in eku:
        raise RuntimeError("server_auth_eku_required")

    cert_public_pem = _run(["x509", "-in", str(cert), "-pubkey", "-noout"])
    cert_public_der = _run(["pkey", "-pubin", "-outform", "DER"], input_bytes=cert_public_pem)
    key_public_der = _run(["pkey", "-in", str(key), "-pubout", "-outform", "DER"])
    if cert_public_der != key_public_der:
        raise RuntimeError("certificate_key_mismatch")

    pin = "sha256/" + base64.b64encode(hashlib.sha256(cert_public_der).digest()).decode("ascii")
    return pin


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ip", required=True, help="exact private LAN IP used by Android clients")
    parser.add_argument("--cert", required=True, help="public server certificate file")
    parser.add_argument("--key", required=True, help="private server key file; never upload it")
    args = parser.parse_args()
    try:
        pin = validate(args.cert, args.key, args.ip)
    except (ValueError, RuntimeError, OSError) as exc:
        print(f"BLOCKED: {exc}", file=sys.stderr)
        return 2
    print("PASS: certificate is current and matches the requested IP SAN")
    print("PASS: serverAuth EKU and certificate/private-key pair")
    print("PASS: private-key permissions checked where POSIX permissions apply")
    print(f"SERVER_SPKI_PIN={pin}")
    print("Read-only validation complete; no listener started and no port opened.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

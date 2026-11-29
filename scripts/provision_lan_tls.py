#!/usr/bin/env python3
"""Provision a short-lived self-signed TLS certificate for a private LAN IP.

This utility never starts a listener and never transmits certificate material.
The generated private key must remain on the server host and outside version control.
"""
import argparse
import base64
import hashlib
import ipaddress
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile


def validate_lan_ip(value: str) -> ipaddress.IPv4Address | ipaddress.IPv6Address:
    if not isinstance(value, str) or not value or value.strip() != value:
        raise ValueError("an explicit private/link-local IP address is required")
    try:
        address = ipaddress.ip_address(value)
    except ValueError as exc:
        raise ValueError("hostnames are not accepted; provide a literal private IP") from exc
    if (address.is_loopback or address.is_unspecified or address.is_multicast
            or address.is_reserved or not (address.is_private or address.is_link_local)):
        raise ValueError("IP must be a usable private or link-local address")
    return address


def run_openssl(args: list[str], *, input_bytes: bytes | None = None) -> bytes:
    try:
        completed = subprocess.run(
            ["openssl", *args], input=input_bytes, stdout=subprocess.PIPE,
            stderr=subprocess.PIPE, check=True,
        )
    except FileNotFoundError as exc:
        raise RuntimeError("OpenSSL is required but was not found in PATH") from exc
    except subprocess.CalledProcessError as exc:
        detail = exc.stderr.decode("utf-8", "replace").strip()
        raise RuntimeError("OpenSSL operation failed: " + detail[:500]) from exc
    return completed.stdout


def provision(address_text: str, output_dir: str) -> tuple[Path, Path, str]:
    address = validate_lan_ip(address_text)
    target = Path(output_dir).expanduser()
    target.mkdir(mode=0o700, parents=True, exist_ok=True)
    if target.is_symlink() or not target.is_dir():
        raise RuntimeError("output directory must be a real directory, not a symlink")
    target = target.resolve()
    key_path = target / "messenger-server.key"
    cert_path = target / "messenger-server.crt"
    if key_path.exists() or cert_path.exists():
        raise FileExistsError("certificate or key already exists; refusing to overwrite")

    openssl = shutil.which("openssl")
    if not openssl:
        raise RuntimeError("OpenSSL is required but was not found in PATH")

    with tempfile.TemporaryDirectory(prefix=".tls-provision-", dir=target) as temp:
        temp_dir = Path(temp)
        temp_key = temp_dir / "server.key"
        temp_cert = temp_dir / "server.crt"
        old_umask = os.umask(0o077)
        try:
            run_openssl([
                "req", "-x509", "-newkey", "rsa:3072", "-sha256", "-days", "90",
                "-nodes", "-keyout", str(temp_key), "-out", str(temp_cert),
                "-subj", f"/CN={address.compressed}",
                "-addext", f"subjectAltName=IP:{address.compressed}",
                "-addext", "extendedKeyUsage=serverAuth",
                "-addext", "keyUsage=digitalSignature,keyEncipherment",
            ])
        finally:
            os.umask(old_umask)
        if not temp_key.is_file() or not temp_cert.is_file():
            raise RuntimeError("OpenSSL did not produce both certificate files")
        os.chmod(temp_key, 0o600)
        os.chmod(temp_cert, 0o644)
        # Hard-link creation is atomic and fails rather than replacing an existing path.
        os.link(temp_key, key_path)
        try:
            os.link(temp_cert, cert_path)
        except Exception:
            key_path.unlink(missing_ok=True)
            raise

        public_key = run_openssl(
            ["x509", "-in", str(cert_path), "-pubkey", "-noout"]
        )
        der_key = run_openssl(
            ["pkey", "-pubin", "-outform", "DER"], input_bytes=public_key
        )
        pin = "sha256/" + base64.b64encode(hashlib.sha256(der_key).digest()).decode("ascii")
    return cert_path, key_path, pin


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ip", required=True, help="literal private/link-local LAN IP")
    parser.add_argument(
        "--output-dir", required=True,
        help="private local directory for the generated certificate and key",
    )
    args = parser.parse_args()
    try:
        cert, key, pin = provision(args.ip, args.output_dir)
    except (ValueError, RuntimeError, FileExistsError, OSError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 2
    print(f"TLS_CERT_FILE={cert}")
    print(f"TLS_KEY_FILE={key}")
    print(f"SERVER_SPKI_PIN={pin}")
    print("Private key permissions: 0600")
    print("Certificate validity: 90 days")
    print("No server was started and no network port was opened.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

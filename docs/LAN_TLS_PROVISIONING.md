# Private Wi-Fi TLS certificate provisioning

This is a local, zero-cost preparation step for the AI-01 / AI-02 Messenger LAN test.
It creates a short-lived self-signed server certificate for one explicit private IP.
It does **not** start the Messenger server, open a port, change router settings, or
configure either Android client.

## Requirements

- Python 3.10+ (the project runtime).
- OpenSSL available in PATH.
- Run on the machine that will host the Messenger server.
- Know that machine's private Wi-Fi IP address. Do not use a public IP, hostname,
  wildcard address, or loopback address.

## Generate local material

From the repository root, substitute the host's actual private IP:

```sh
python scripts/provision_lan_tls.py \
  --ip 192.168.1.20 \
  --output-dir ./local-state/messenger-tls
```

The command prints:
- `TLS_CERT_FILE`: public server certificate path.
- `TLS_KEY_FILE`: private key path (mode 0600).
- `SERVER_SPKI_PIN`: Android pin in `sha256/<base64>` form.

The certificate has a 90-day validity, an IP Subject Alternative Name, and the
serverAuth extended key usage. The key is RSA 3072-bit. Existing certificate/key
files are never overwritten. The output directory and local TLS files are ignored
by Git.

## Keep the private key private

- Keep `messenger-server.key` only on the server host.
- Never upload, paste, message, or commit the private key.
- Only the certificate and SPKI pin are public material; distribute them only
  through an approved setup process.
- Do not install a pin until the certificate and exact HTTPS URL/IP are confirmed.
- The Android client's default hostname verification remains enabled. The
  certificate SAN must match the exact IP used in the HTTPS URL.

## Current gate

After provisioning, a separate authorized step must configure the server with
`MESSENGER_TLS_CERT_FILE` and `MESSENGER_TLS_KEY_FILE`, bind only to the explicit
private IP, and configure the two clients with the HTTPS URL and matching SPKI pin.
The listener must remain off until that setup is reviewed. Physical Wi-Fi and
message exchange tests still require explicit user authorization.

No certificate or key has been generated on the user's hardware by this change.

## Automated validation evidence

- Provisioning input/overwrite checks and a real OpenSSL generation test are included in
  `server/test_provision_lan_tls.py`.
- Exact code/test commit
  `c5bcfe868521a7023aad2adafe4a24c76602dec8`: Messenger Backend Test run
  `46207892658`, job `141174690196` — SUCCESS; **287 tests passed in 11.201 seconds**.
- The generation test verifies the IP SAN, serverAuth EKU, RSA-3072 public-key size,
  SPKI pin encoding, and private-key mode 0600.
- Android Build run `46207829843` for the preceding code head
  `d8bc26a4ee96262f63a7367d3a981054de61a0b0` — SUCCESS; Android unit tests and
  debug APK build passed. The later commit changes only Python tests.

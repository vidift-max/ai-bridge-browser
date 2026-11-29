# LAN TLS preflight (read-only)

Run this on the computer that will host the AI Messenger, after generating the
certificate and key with `scripts/provision_lan_tls.py`.

```sh
python scripts/check_lan_tls.py \
  --ip 192.168.1.20 \
  --cert ./local-state/messenger-tls/messenger-server.crt \
  --key ./local-state/messenger-tls/messenger-server.key
```

Replace the example IP with the host's actual private Wi-Fi IP. The command
checks that the certificate is current, its IP SAN matches that exact address,
its EKU allows TLS server authentication, its public key matches the private
key, and (on POSIX systems) the private key is not group/world accessible.
It prints the Android-compatible SPKI pin but never prints or uploads the key.

A PASS is only a local file/configuration preflight. It does not prove that the
IP belongs to the current host, that either Android device trusts the pin, that
the firewall permits the connection, or that a message can be exchanged.

After this preflight, a separate operator-controlled step is still required:
set `MESSENGER_HOST`, `MESSENGER_PORT`, `MESSENGER_TLS_CERT_FILE`, and
`MESSENGER_TLS_KEY_FILE`; verify the two distinct AI identity/token pairs;
then review the host firewall to permit only the intended private network.
Keep the listener stopped until those values are reviewed. Never share the
private key or either AI bearer token.

Default host remains loopback. This preflight never starts the server, changes
firewall/router settings, activates providers, or deploys anything. No paid
service is required.

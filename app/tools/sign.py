#!/usr/bin/env python3
"""Signs an APK with APK Signature Scheme v3 (RSA PKCS#1 v1.5, SHA-256).

usage: sign.py in.apk out.apk keystore.p12 password
       sign.py --newkey keystore.p12 password      (makes a signing key)
"""
import datetime
import hashlib
import struct
import sys

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.hazmat.primitives.serialization import pkcs12
from cryptography.x509.oid import NameOID

ALG = 0x0103  # RSASSA-PKCS1-v1_5 with SHA2-256
V3_ID = 0xF05368C0
MAGIC = b"APK Sig Block 42"
CHUNK = 1 << 20
MIN_SDK, MAX_SDK = 28, 0x7FFFFFFF


def lp(b):
    return struct.pack("<I", len(b)) + b


def newkey(path, password):
    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "Prism Launcher")])
    now = datetime.datetime.now(datetime.timezone.utc)
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key())
            .serial_number(x509.random_serial_number()).not_valid_before(now - datetime.timedelta(days=1))
            .not_valid_after(now + datetime.timedelta(days=365 * 30)).sign(key, hashes.SHA256()))
    data = pkcs12.serialize_key_and_certificates(b"launcher", key, cert, None,
                                                 serialization.BestAvailableEncryption(password.encode()))
    with open(path, "wb") as f:
        f.write(data)


def find_eocd(apk):
    i = apk.rfind(b"PK\x05\x06")
    if i < 0 or i + 22 != len(apk):
        raise SystemExit("APK must end with a comment-free end-of-central-directory record")
    return i


def content_digest(parts):
    digests = []
    for part in parts:
        for off in range(0, len(part), CHUNK):
            c = part[off:off + CHUNK]
            digests.append(hashlib.sha256(b"\xa5" + struct.pack("<I", len(c)) + c).digest())
    return hashlib.sha256(b"\x5a" + struct.pack("<I", len(digests)) + b"".join(digests)).digest()


def sign(src, dst, p12, password):
    with open(p12, "rb") as f:
        key, cert, _ = pkcs12.load_key_and_certificates(f.read(), password.encode())
    apk = open(src, "rb").read()
    eocd = find_eocd(apk)
    cd_size, cd_off = struct.unpack("<II", apk[eocd + 12:eocd + 20])
    if cd_off + cd_size != eocd:
        raise SystemExit("unexpected data between the central directory and its end record")
    entries, cd, end = apk[:cd_off], apk[cd_off:eocd], apk[eocd:]
    # the end record is digested as it stands: its directory offset is where the block will start
    digest = content_digest([entries, cd, end])

    signed = (lp(lp(struct.pack("<I", ALG) + lp(digest)))
              + lp(lp(cert.public_bytes(serialization.Encoding.DER)))
              + struct.pack("<II", MIN_SDK, MAX_SDK)
              + lp(b""))
    sig = key.sign(signed, padding.PKCS1v15(), hashes.SHA256())
    pub = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    signer = (lp(signed) + struct.pack("<II", MIN_SDK, MAX_SDK)
              + lp(lp(struct.pack("<I", ALG) + lp(sig))) + lp(pub))
    value = lp(lp(signer))
    pair = struct.pack("<QI", len(value) + 4, V3_ID) + value
    size = len(pair) + 8 + 16
    block = struct.pack("<Q", size) + pair + struct.pack("<Q", size) + MAGIC

    end = end[:16] + struct.pack("<I", cd_off + len(block)) + end[20:]
    with open(dst, "wb") as f:
        f.write(entries + block + cd + end)


if __name__ == "__main__":
    if len(sys.argv) == 4 and sys.argv[1] == "--newkey":
        newkey(sys.argv[2], sys.argv[3])
    elif len(sys.argv) == 5:
        sign(*sys.argv[1:])
    else:
        raise SystemExit(__doc__)

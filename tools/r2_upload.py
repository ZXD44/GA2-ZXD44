#!/usr/bin/env python3
"""Upload web/game/ to Cloudflare R2 and configure CORS for HTTP Range (206).

Zero external dependencies (Python stdlib only). Never prints or hardcodes secrets.
Usage: python tools/r2_upload.py [--creds PATH] [--prefix ga2] [--source web/game]
"""
from __future__ import annotations

import argparse
import base64
import datetime as dt
import hashlib
import hmac
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")

DEFAULT_CREDS = r"C:\Users\ZirconX\Documents\Projects\SAMP\local\r2\credentials.json"
SINGLE_LIMIT = 40 * 1024 * 1024
PART_SIZE = 32 * 1024 * 1024

CONTENT_TYPES = {
    ".json": "application/json",
    ".txt": "text/plain; charset=utf-8",
    ".ogg": "audio/ogg",
    ".png": "image/png",
    ".jar": "application/java-archive",
    ".ttf": "font/ttf",
    ".ttc": "font/ttf",
}

CORS_XML = """<?xml version="1.0" encoding="UTF-8"?>
<CORSConfiguration>
  <CORSRule>
    <AllowedOrigin>*</AllowedOrigin>
    <AllowedMethod>GET</AllowedMethod>
    <AllowedMethod>HEAD</AllowedMethod>
    <AllowedHeader>Range</AllowedHeader>
    <AllowedHeader>If-Range</AllowedHeader>
    <AllowedHeader>Origin</AllowedHeader>
    <AllowedHeader>Content-Type</AllowedHeader>
    <ExposeHeader>Content-Range</ExposeHeader>
    <ExposeHeader>Content-Length</ExposeHeader>
    <ExposeHeader>Accept-Ranges</ExposeHeader>
    <ExposeHeader>ETag</ExposeHeader>
    <MaxAgeSeconds>86400</MaxAgeSeconds>
  </CORSRule>
</CORSConfiguration>""".encode("utf-8")


def _sign(key: bytes, msg: str) -> bytes:
    return hmac.new(key, msg.encode("utf-8"), hashlib.sha256).digest()


def _sigv4_headers(
    method: str,
    endpoint: str,
    path: str,
    query: dict[str, str],
    access_key: str,
    secret_key: str,
    payload_sha256: str,
    content_type: str | None = None,
    content_md5: str | None = None,
) -> tuple[str, dict[str, str]]:
    parsed = urllib.parse.urlparse(endpoint)
    host = parsed.netloc
    region = "auto"
    service = "s3"
    now = dt.datetime.now(dt.timezone.utc)
    amz_date = now.strftime("%Y%m%dT%H%M%SZ")
    date_stamp = now.strftime("%Y%m%d")

    canonical_query = "&".join(
        f"{urllib.parse.quote(k, safe='-_.~')}={urllib.parse.quote(v, safe='-_.~')}"
        for k, v in sorted(query.items())
    )
    canonical_uri = urllib.parse.quote(path, safe="/-_.~")

    headers_lower = {
        "host": host,
        "x-amz-content-sha256": payload_sha256,
        "x-amz-date": amz_date,
    }
    if content_type:
        headers_lower["content-type"] = content_type
    if content_md5:
        headers_lower["content-md5"] = content_md5
    sorted_keys = sorted(headers_lower.keys())
    canonical_headers = "".join(f"{k}:{headers_lower[k]}\n" for k in sorted_keys)
    signed_headers = ";".join(sorted_keys)

    canonical_req = "\n".join(
        [method, canonical_uri, canonical_query, canonical_headers, signed_headers, payload_sha256]
    )
    scope = f"{date_stamp}/{region}/{service}/aws4_request"
    string_to_sign = "\n".join(
        ["AWS4-HMAC-SHA256", amz_date, scope, hashlib.sha256(canonical_req.encode("utf-8")).hexdigest()]
    )

    k_date = _sign(("AWS4" + secret_key).encode("utf-8"), date_stamp)
    k_region = _sign(k_date, region)
    k_service = _sign(k_region, service)
    k_signing = _sign(k_service, "aws4_request")
    signature = hmac.new(k_signing, string_to_sign.encode("utf-8"), hashlib.sha256).hexdigest()

    headers = {
        "Host": host,
        "x-amz-date": amz_date,
        "x-amz-content-sha256": payload_sha256,
        "Authorization": f"AWS4-HMAC-SHA256 Credential={access_key}/{scope}, SignedHeaders={signed_headers}, Signature={signature}",
    }
    if content_type:
        headers["Content-Type"] = content_type
    if content_md5:
        headers["Content-MD5"] = content_md5

    url = f"{endpoint.rstrip('/')}{canonical_uri}"
    if canonical_query:
        url += f"?{canonical_query}"
    return url, headers


def r2_request(
    method: str,
    creds: dict,
    key: str,
    query: dict[str, str] | None = None,
    body: bytes = b"",
    content_type: str | None = None,
    content_md5: str | None = None,
) -> tuple[bytes, dict[str, str]]:
    path = f"/{creds['bucket']}/{key.lstrip('/')}" if key else f"/{creds['bucket']}"
    payload_hash = hashlib.sha256(body).hexdigest()
    url, headers = _sigv4_headers(
        method,
        creds["endpoint"],
        path,
        query or {},
        creds["accessKeyId"],
        creds["secretAccessKey"],
        payload_hash,
        content_type=content_type,
        content_md5=content_md5,
    )
    req = urllib.request.Request(
        url,
        data=body if method in ("PUT", "POST") else None,
        headers=headers,
        method=method,
    )
    try:
        with urllib.request.urlopen(req, timeout=300) as resp:
            return resp.read(), {k.lower(): v for k, v in resp.headers.items()}
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", errors="replace")[:400]
        raise RuntimeError(f"R2 HTTP {exc.code} ({method} {key or '<bucket>'}): {detail}") from exc


def remote_size(creds: dict, key: str) -> int | None:
    try:
        _, headers = r2_request("HEAD", creds, key)
        val = headers.get("content-length")
        return int(val) if val is not None else -1
    except RuntimeError as exc:
        if "R2 HTTP 404" in str(exc):
            return None
        raise


def upload_file(creds: dict, local_path: Path, key: str, content_type: str) -> None:
    size = local_path.stat().st_size
    if size <= SINGLE_LIMIT:
        r2_request("PUT", creds, key, body=local_path.read_bytes(), content_type=content_type)
        print(f"  [PUT] {key} ({size / 1048576:.1f} MB)", flush=True)
        return

    print(f"  [MP]  {key} ({size / 1048576:.1f} MB) starting...", flush=True)
    xml_bytes, _ = r2_request("POST", creds, key, query={"uploads": ""}, content_type=content_type)
    upload_id = ET.fromstring(xml_bytes).findtext(".//{*}UploadId")
    if not upload_id:
        raise RuntimeError(f"R2 did not return UploadId for {key}")

    etags: list[tuple[int, str]] = []
    started = time.time()
    sent = 0
    try:
        with local_path.open("rb") as fh:
            part_num = 1
            while True:
                chunk = fh.read(PART_SIZE)
                if not chunk:
                    break
                _, hdrs = r2_request(
                    "PUT",
                    creds,
                    key,
                    query={"partNumber": str(part_num), "uploadId": upload_id},
                    body=chunk,
                )
                etag = hdrs.get("etag", "")
                if not etag:
                    raise RuntimeError(f"Missing ETag for {key} part {part_num}")
                etags.append((part_num, etag))
                sent += len(chunk)
                print(f"        part {part_num}: {sent / 1048576:.1f}/{size / 1048576:.1f} MB ({time.time() - started:.0f}s)", flush=True)
                part_num += 1

        complete_parts = "".join(
            f"<Part><PartNumber>{num}</PartNumber><ETag>{etag}</ETag></Part>" for num, etag in etags
        )
        complete_xml = f"<CompleteMultipartUpload>{complete_parts}</CompleteMultipartUpload>".encode("utf-8")
        r2_request(
            "POST",
            creds,
            key,
            query={"uploadId": upload_id},
            body=complete_xml,
            content_type="application/xml",
        )
        print(f"  [OK]  {key} done in {time.time() - started:.0f}s", flush=True)
    except Exception:
        try:
            r2_request("DELETE", creds, key, query={"uploadId": upload_id})
        except Exception:
            pass
        raise


def set_cors(creds: dict) -> None:
    md5_b64 = base64.b64encode(hashlib.md5(CORS_XML).digest()).decode("ascii")
    try:
        r2_request(
            "PUT",
            creds,
            "",
            query={"cors": ""},
            body=CORS_XML,
            content_type="application/xml",
            content_md5=md5_b64,
        )
        print(f"[CORS] configured on bucket {creds['bucket']}", flush=True)
    except RuntimeError as exc:
        if "R2 HTTP 403" in str(exc):
            print("[CORS] skipped (token lacks bucket admin permission; configure CORS in Cloudflare Dashboard)", flush=True)
            return
        raise


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--creds", default=DEFAULT_CREDS)
    parser.add_argument("--prefix", default="ga2")
    parser.add_argument("--source", default="web/game")
    args = parser.parse_args()

    creds_path = Path(args.creds)
    if not creds_path.is_file():
        raise FileNotFoundError(f"Credentials file not found: {creds_path}")
    creds = json.loads(creds_path.read_text(encoding="utf-8"))
    for k in ("bucket", "endpoint", "accessKeyId", "secretAccessKey"):
        if not creds.get(k):
            raise ValueError(f"Missing required credential field: {k}")

    src = Path(args.source)
    if not src.is_dir():
        raise FileNotFoundError(f"Source directory not found: {src}")

    prefix = args.prefix.strip("/")
    files = sorted(p for p in src.rglob("*") if p.is_file())
    uploaded = skipped = 0
    total_bytes = sum(p.stat().st_size for p in files)
    print(f"[R2] bucket={creds['bucket']} prefix={prefix}/ files={len(files)} size={total_bytes / 1048576:.1f} MB", flush=True)

    for p in files:
        rel = p.relative_to(src).as_posix()
        key = f"{prefix}/{rel}" if prefix else rel
        local_size = p.stat().st_size
        existing = remote_size(creds, key)
        if existing == local_size:
            skipped += 1
            continue
        ctype = CONTENT_TYPES.get(p.suffix.lower(), "application/octet-stream")
        upload_file(creds, p, key, ctype)
        uploaded += 1

    set_cors(creds)
    public = creds.get("publicUrl", "").rstrip("/")
    print(f"[DONE] uploaded={uploaded} skipped={skipped} total={len(files)} url={public}/{prefix}/", flush=True)


if __name__ == "__main__":
    main()

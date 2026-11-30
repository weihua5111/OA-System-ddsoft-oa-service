#!/usr/bin/env bash
# 本地 WebTransport 自签证书生成：私钥不入库，换机或到期后重新执行本脚本。
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/certs/webtransport"

mkdir -p "$OUT"

openssl req -x509 -newkey rsa:2048 -sha256 -days 365 -nodes \
  -keyout "$OUT/localhost-key.pem" \
  -out "$OUT/localhost.pem" \
  -subj "/CN=localhost" \
  -addext "subjectAltName=DNS:localhost,IP:127.0.0.1"

cp "$OUT/localhost.pem" "$OUT/localhost.cer"
openssl pkcs12 -export \
  -in "$OUT/localhost.pem" \
  -inkey "$OUT/localhost-key.pem" \
  -out "$OUT/localhost.pfx" \
  -name localhost \
  -passout pass:changeit

chmod 600 "$OUT/localhost-key.pem" "$OUT/localhost.pfx"

echo "已生成：$OUT/localhost-key.pem、localhost.pem、localhost.cer、localhost.pfx"
echo "本机联调可用；生产使用正式证书，并配置 IM_WEBTRANSPORT_SSL_KEY_PATH / IM_WEBTRANSPORT_SSL_CERT_PATH。"

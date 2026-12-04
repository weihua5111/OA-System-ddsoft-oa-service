#!/usr/bin/env bash
# ============================================================
# 下载数据库基线 dump（不在版本库内，走 Release 附件）
#
# 背景：flowengine_baseline_20261201.dump 是 10MB 二进制，且含演示账号数据，
# 2026-12-04 起从版本库移除（见 .gitignore 末段说明）。缺少它时，
# 空库跑 Flyway 只能建出约 640/1236 张表，应用起不来 —— 所以新环境必须先拿到它。
#
# 用法：
#   ./fetch-baseline.sh                  # 从默认 Release 下载
#   BASELINE_URL=https://内网地址/xx ./fetch-baseline.sh   # 走内网制品库
#   ./fetch-baseline.sh --force          # 已存在也重新下载
# ============================================================
set -euo pipefail

FILE="flowengine_baseline_20261201.dump"
EXPECTED_SHA256="1a0075c0800e5c662e13a5a8403c379ff87eafd14c75497db3038210290338a7"
DEFAULT_BASE="https://github.com/llm52283/ddsoft-oa-service/releases/download/v6.0.0"
BASE_URL="${BASELINE_URL:-$DEFAULT_BASE}"
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TARGET="$DIR/$FILE"
FORCE="${1:-}"

if [[ -f "$TARGET" && "$FORCE" != "--force" ]]; then
  echo "[fetch-baseline] 已存在，跳过下载：$TARGET"
else
  echo "[fetch-baseline] 下载 $BASE_URL/$FILE"
  if ! curl -fL --retry 3 --connect-timeout 15 -o "$TARGET.part" "$BASE_URL/$FILE"; then
    rm -f "$TARGET.part"
    echo "[fetch-baseline] 下载失败。常见原因：" >&2
    echo "  1) Release 里还没有这个附件（发布流水线只自动产出 jar 与 migrations.zip，基线需人工上传）；" >&2
    echo "  2) 网络到 GitHub 不通，改用内网制品库：BASELINE_URL=https://内网地址/baseline ./fetch-baseline.sh" >&2
    echo "  3) 已有基线文件（可由 DBA 提供）时，直接放到 $DIR 并跳过本脚本。" >&2
    exit 1
  fi
  mv -f "$TARGET.part" "$TARGET"
fi

if command -v sha256sum >/dev/null 2>&1; then
  ACTUAL="$(sha256sum "$TARGET" | awk '{print $1}')"
else
  ACTUAL="$(shasum -a 256 "$TARGET" | awk '{print $1}')"
fi

if [[ "$ACTUAL" != "$EXPECTED_SHA256" ]]; then
  echo "[fetch-baseline] 校验失败：期望 $EXPECTED_SHA256，实际 $ACTUAL" >&2
  echo "[fetch-baseline] 文件可能损坏或来源不对，已保留待排查：$TARGET" >&2
  exit 1
fi

echo "[fetch-baseline] 校验通过，下一步："
echo "  pg_restore -h 127.0.0.1 -U postgres -d postgres --no-owner --no-acl -j 4 \\"
echo "    $TARGET"

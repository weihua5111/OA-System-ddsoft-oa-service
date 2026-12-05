#!/usr/bin/env python3
"""Fail if application-prod.yml ships a public secret default.

Production configuration must resolve secrets from environment variables only.
A public fallback value (e.g. ``${ENV:flowengine-dev-secret-key-...}``) means
anyone with source access can forge JWTs / download signatures.

Rule: a sensitive key whose ``${ENV:default}`` placeholder carries a NON-EMPTY
default is a violation. The check no longer depends on a list of known values:
enumerating public defaults can never be complete, which is exactly why the
previous version reported ``public_secret_defaults=0`` while application-prod.yml
shipped a database password, a Redis password and a scheduler token.

Placeholder-looking defaults (e.g. ``您的accessKey``) are NOT secrets and are
ignored — they tell the operator to fill the value in, they do not grant access.

Existing violations are frozen in ``scripts/security/prod-secret-baseline.txt``
(the source tree is public, so these values are already public and must be
rotated + blanked — see the deployment checklist). Any NEW violation fails.

Self-test:  python3 scripts/security/check_prod_secret_defaults.py --self-test
"""

from __future__ import annotations

import re
import sys
from collections import Counter
from pathlib import Path

# Keys whose value must never carry a source-distributed default.
SENSITIVE_KEY_RE = re.compile(
    r"(?i)(password|passwd|pwd|secret|token|jwt|access[-_]?key|api[-_]?key|credential|private[-_]?key)"
)

# Defaults that are placeholders rather than real secrets.
PLACEHOLDER_RE = re.compile(
    r"(?i)(您的|你的|请填写|示例|example|placeholder|change[-_]?me|changeme"
    r"|your[-_ ]?(key|token|secret|password)|x{3,}|<[^>]*>|\.\.\.)"
)

# Values that are known public defaults shipped with the source tree (kept for
# a clearer hint in the error message; the rule itself no longer needs them).
PUBLIC_DEFAULTS = (
    "flowengine-dev-secret-key",
    "prod-jwt-secret-key-change-in-production",
    "flowengine-preview-local-dev-only",
    "FlowEngine-OA-OnlyOffice-JWT-2026",
    "flowengine-onlyoffice-jwt-default-secret",
    "flowengine-default-oss-secret",
    "flowengine-actuator-local-dev-only",
)

SKIP_DIRS = {"target", ".git", "build", "node_modules", "kkfileview", ".idea", ".vscode"}


def find_prod_files(root: Path) -> list[Path]:
    files = sorted(root.rglob("application-prod.yml")) + sorted(root.rglob("application-production.yml"))
    return [f for f in files if not any(part in SKIP_DIRS for part in f.parts)]


def placeholders(text: str) -> list[str]:
    """Return the default part of every ${ENV:default} placeholder, innermost first."""
    found: list[str] = []
    idx = 0
    while True:
        start = text.find("${", idx)
        if start < 0:
            return found
        depth = 0
        end = start + 1
        while end < len(text):
            if text[end] == "{":
                depth += 1
            elif text[end] == "}":
                depth -= 1
                if depth == 0:
                    break
            end += 1
        inner = text[start + 2:end]
        if "${" in inner:
            idx = start + 2
            continue
        _, _, default = inner.partition(":")
        found.append(default)
        idx = end + 1


def is_placeholder(default: str) -> bool:
    return bool(PLACEHOLDER_RE.search(default))


def check_file(path: Path, root: Path) -> list[str]:
    violations: list[str] = []
    try:
        relative = path.relative_to(root).as_posix()
    except ValueError:
        relative = path.as_posix()
    for number, line in enumerate(path.read_text(encoding="utf-8", errors="ignore").splitlines(), 1):
        stripped = line.strip()
        if not stripped or stripped.startswith("#"):
            continue
        if ":" not in stripped or "${" not in stripped:
            continue
        key = stripped.split(":", 1)[0].strip()
        if not SENSITIVE_KEY_RE.search(key):
            continue
        for default in placeholders(stripped):
            default = default.strip()
            if not default or is_placeholder(default):
                continue
            violations.append(f"{relative}::{key}::{default}")
    return violations


def load_baseline(path: Path) -> Counter:
    if not path.exists():
        return Counter()
    counter: Counter = Counter()
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line and not line.startswith("#"):
            counter[line] += 1
    return counter


def self_test() -> int:
    import tempfile

    good = """sa-token:
  jwt-secret-key: ${SA_TOKEN_JWT_SECRET_KEY:}
flowengine:
  preview:
    token-secret: ${FLOWENGINE_PREVIEW_TOKEN_SECRET:}
"""
    bad = """sa-token:
  jwt-secret-key: ${SA_TOKEN_JWT_SECRET_KEY:flowengine-dev-secret-key-2026-at-least-32-chars-long}
"""
    nested_empty = """onlyoffice:
  jwt-secret: ${JWT_SECRET:${ONLYOFFICE_JWT_SECRET:}}
"""
    placeholder = """sms:
  access-key-id: ${SMS_ALI_ACCESS_KEY_ID:您的accessKey}
"""
    masked = """gitee:
  client-secret: ${GITEE_CLIENT_SECRET:02c6fcfd70**********e125f9ba915ac}
"""
    with tempfile.TemporaryDirectory() as tmp:
        f = Path(tmp) / "application-prod.yml"
        f.write_text(good, encoding="utf-8")
        assert check_file(f, Path(tmp)) == [], "self-test failed: empty default flagged"
        f.write_text(nested_empty, encoding="utf-8")
        assert check_file(f, Path(tmp)) == [], "self-test failed: nested empty default flagged"
        f.write_text(placeholder, encoding="utf-8")
        assert check_file(f, Path(tmp)) == [], "self-test failed: placeholder default flagged"
        f.write_text(bad, encoding="utf-8")
        found = check_file(f, Path(tmp))
        assert len(found) == 1, f"self-test failed: bad config not flagged -> {found}"
        f.write_text(masked, encoding="utf-8")
        found = check_file(f, Path(tmp))
        assert len(found) == 1, f"self-test failed: masked public default not flagged -> {found}"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    baseline = load_baseline(root / "scripts/security/prod-secret-baseline.txt")

    files = find_prod_files(root)
    current: Counter = Counter()
    for f in files:
        current.update(check_file(f, root))

    fresh = list((current - baseline).elements())
    stale = list((baseline - current).elements())

    print(
        f"scanned_prod_configs={len(files)} "
        f"public_secret_defaults={sum(current.values())} "
        f"baseline={sum(baseline.values())} "
        f"new={len(fresh)} stale={len(stale)}"
    )

    if fresh:
        print("ERROR: prod config must not ship public secret defaults:", file=sys.stderr)
        for item in fresh:
            print(f"  {item}", file=sys.stderr)
            if any(bad in item for bad in PUBLIC_DEFAULTS):
                print("    (known public default shipped with the source tree)", file=sys.stderr)
        print(
            "  Fix: replace ${ENV:public-value} with ${ENV:} (missing env -> fail-fast), "
            "and rotate the value if it was ever used.",
            file=sys.stderr,
        )
        return 1

    if stale:
        print(
            f"WARNING: {len(stale)} baseline entr"
            f"{'y is' if len(stale) == 1 else 'ies are'} stale "
            "(value already blanked); please prune the baseline."
        )
        for item in stale:
            print(f"  {item}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())

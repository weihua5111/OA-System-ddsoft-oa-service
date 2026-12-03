#!/usr/bin/env python3
"""Fail if application-prod.yml reintroduces a source-distributed secret default.

Production configuration must resolve secrets from environment variables only.
A public fallback value (e.g. ${ENV:flowengine-dev-secret-key-...}) means anyone
with source access can forge JWTs / download signatures.

Policy keys checked:
  sa-token.jwt-secret-key
  flowengine.preview.token-secret
  flowengine.onlyoffice.jwt-secret
  oss.access-secret / oss.secret-key
  spring.boot.admin.client.password

Self-test:  python3 scripts/security/check_prod_secret_defaults.py --self-test
"""

from __future__ import annotations

import sys
from pathlib import Path

SECRET_KEYS = (
    "jwt-secret-key",
    "token-secret",
    "jwt-secret",
    "access-secret",
    "client-password",
    "password",
)

# Values that are known public defaults shipped with the source tree.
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


def check_file(path: Path) -> list[str]:
    violations: list[str] = []
    for number, line in enumerate(path.read_text(encoding="utf-8", errors="ignore").splitlines(), 1):
        stripped = line.strip()
        if not stripped or stripped.startswith("#"):
            continue
        # Only inspect lines that use an env placeholder with a non-empty default.
        # Pattern: ${ENV_NAME:some-default}
        if "${" not in line or ":" not in line:
            continue
        if any(secret in line for secret in SECRET_KEYS) and any(
            bad in line for bad in PUBLIC_DEFAULTS
        ):
            violations.append(f"{path.as_posix()}:{number}: {stripped}")
    return violations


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
    with tempfile.TemporaryDirectory() as tmp:
        ok = Path(tmp) / "application-prod.yml"
        ok.write_text(good, encoding="utf-8")
        assert check_file(ok) == [], "self-test failed: good config flagged"
        ok.write_text(bad, encoding="utf-8")
        found = check_file(ok)
        assert len(found) == 1, f"self-test failed: bad config not flagged -> {found}"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    files = find_prod_files(root)
    violations: list[str] = []
    for f in files:
        violations.extend(check_file(f))
    print(f"scanned_prod_configs={len(files)} public_secret_defaults={len(violations)}")
    if violations:
        print("ERROR: prod config must not ship public secret defaults:", file=sys.stderr)
        for item in violations:
            print(f"  {item}", file=sys.stderr)
        print("  Fix: replace ${ENV:public-value} with ${ENV:} (missing env -> fail-fast)", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

# Install the pre-commit gate (Windows / PowerShell).
# Points Git's hooks directory at tools/hooks so the gate travels with the repo.
# Re-run once after cloning on a new machine.

git config core.hooksPath tools/hooks
$code = $LASTEXITCODE

git update-index --chmod=+x tools/hooks/pre-commit 2>$null

Write-Output "core.hooksPath = $(git config core.hooksPath)"
Write-Output "pre-commit runs tools/check_mapper_refs.py with baseline tools/mapper-refs-baseline.json"
Write-Output "Bypass once (not recommended): git commit --no-verify"
exit $code

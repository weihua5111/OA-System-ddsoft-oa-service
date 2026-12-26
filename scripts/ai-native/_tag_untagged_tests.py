#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""给无 @Tag 的测试类补 @Tag("local")。

背景：根 pom 的 surefire 用 <groups>${test.groups}</groups>（默认 local,dev）做 JUnit5 标签过滤，
没有任何 @Tag 的测试类会被整类过滤，表现为 “Tests run: 0 + BUILD SUCCESS” 的静默通过——
等于这些测试从未被执行过。本脚本把这类类补上 local 标签，使其真正进入默认与 CI 执行。

用法：py scripts/ai-native/_tag_untagged_tests.py [--dry-run]
"""
from __future__ import annotations

import io
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

TARGETS = [
    "flowengine-common/flowengine-common-result/src/test/java/org/flowengine/common/result/RCompatibilityTest.java",
    "flowengine-database/src/test/java/org/flowengine/database/service/impl/DatabaseConnTargetGuardTest.java",
    "flowengine-filemanager-application/src/test/java/org/flowengine/filemanager/application/filemanager/service/office/quire/OaQuireDocxParserTest.java",
    "flowengine-filemanager-application/src/test/java/org/flowengine/filemanager/application/filemanager/service/office/quire/OaQuireEditTokenServiceTest.java",
    "flowengine-filemanager-application/src/test/java/org/flowengine/filemanager/application/filemanager/service/office/quire/OaQuireValueCodecTest.java",
    "flowengine-server/src/test/java/org/flowengine/admin/config/FileStorageClusterGuardTest.java",
    "flowengine-workai-application/src/test/java/org/flowengine/workai/application/AiAgentSnapshotsTest.java",
    "flowengine-workai-application/src/test/java/org/flowengine/workai/application/AiRulesTest.java",
]

IMPORT_RE = re.compile(r"^import\s+org\.junit\.jupiter\.api\.(Test|Assertions|BeforeEach|AfterEach|Disabled)\s*;",
                       re.MULTILINE)
CLASS_RE = re.compile(r"^(?:public\s+|final\s+|abstract\s+)*class\s+\w+", re.MULTILINE)


def main() -> int:
    dry = "--dry-run" in sys.argv
    changed, skipped, missing = [], [], []

    for rel in TARGETS:
        path = ROOT / rel
        if not path.exists():
            missing.append(rel)
            continue
        text = io.open(str(path), encoding="utf-8").read()
        if "@Tag(" in text:
            skipped.append(rel)
            continue

        lines = text.split("\n")
        # 1) 在最后一个 org.junit.jupiter.api.* import 之后补 Tag import
        last_import = -1
        for i, line in enumerate(lines):
            if line.startswith("import org.junit.jupiter.api."):
                last_import = i
        if last_import < 0:
            print("[tag-tests] %s 找不到 org.junit.jupiter.api.* import，跳过" % rel)
            missing.append(rel)
            continue
        lines.insert(last_import + 1, "import org.junit.jupiter.api.Tag;")

        # 2) 在 class 声明行之前补 @Tag("local")
        out = []
        inserted = False
        for line in lines:
            if not inserted and CLASS_RE.match(line.strip()) and not line.strip().startswith("//"):
                indent = line[:len(line) - len(line.lstrip())]
                out.append('%s@Tag("local")' % indent)
                inserted = True
            out.append(line)
        if not inserted:
            print("[tag-tests] %s 找不到 class 声明，跳过" % rel)
            missing.append(rel)
            continue

        new_text = "\n".join(out)
        if dry:
            changed.append(rel)
            continue
        io.open(str(path), "w", encoding="utf-8", newline="").write(new_text)
        changed.append(rel)

    print("[tag-tests] changed=%d skipped=%d missing=%d%s"
          % (len(changed), len(skipped), len(missing), " (dry-run)" if dry else ""))
    for c in changed:
        print("  + %s" % c)
    for s in skipped:
        print("  = %s（已有 @Tag）" % s)
    for m in missing:
        print("  ! %s" % m)
    return 1 if missing else 0


if __name__ == "__main__":
    raise SystemExit(main())

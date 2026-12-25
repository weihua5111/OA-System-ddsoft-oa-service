#!/usr/bin/env python3
"""D9 后端能力独立编译与 JUnit 实测： javac 临时输出目录，不触碰并行线 target。"""
from __future__ import annotations

import argparse
import json
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SYS = ROOT / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
TEST = ROOT / "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"
OUT = Path(tempfile.gettempdir()) / "d9-harness"


def classpath() -> tuple[str, str]:
    args_text = (ROOT / ".audit_run.args").read_text(encoding="utf-8")
    m = re.search(r'-cp\s+"([^"]+)"', args_text)
    if not m:
        raise RuntimeError("无法从 .audit_run.args 解析 classpath")
    cp = m.group(1).replace("\\", "/")
    lombok = next((p for p in cp.split(";") if "lombok-" in p and p.endswith(".jar")), None)
    if not lombok:
        raise RuntimeError("classpath 中缺少 lombok jar")
    launcher = "D:/repositoryRuoYi/org/junit/platform/junit-platform-launcher/6.0.3/junit-platform-launcher-6.0.3.jar"
    return cp + ";" + launcher, lombok


def sources() -> list[Path]:
    files = sorted(SYS.rglob("*D9*.java")) + sorted(TEST.glob("D9*Test.java"))
    harness = ROOT / "scripts/ai-native/java/D9HttpHarness.java"
    if harness.exists():
        files.append(harness)
    return [f for f in files if "D9" in f.name]


def run_javac(cp: str, lombok: str, work: Path) -> tuple[int, str]:
    srcs = sources()
    if not srcs:
        return 1, "未发现 D9 Java 源文件"
    argfile = work / "javac.args"
    argfile.write_text(
        "-proc:full\n"
        f"-processorpath\n{lombok}\n"
        f"-cp\n{cp}\n"
        f"-d\n{work / 'classes'}\n"
        + "\n".join(str(p).replace("\\", "/") for p in srcs) + "\n",
        encoding="utf-8",
    )
    proc = subprocess.run(
        ["javac", f"@{argfile}"], cwd=str(ROOT), capture_output=True, text=True,
        encoding="utf-8", errors="replace", timeout=600,
    )
    return proc.returncode, (proc.stdout + "\n" + proc.stderr).strip()


def build_launcher_java() -> str:
    return r'''
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;
import org.junit.platform.launcher.listeners.*;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class D9JUnitRunner {
    public static void main(String[] args) throws Exception {
        LauncherDiscoveryRequestBuilder b = LauncherDiscoveryRequestBuilder.request();
        for (String cls : args) b.selectors(DiscoverySelectors.selectClass(cls));
        Launcher launcher = LauncherFactory.create();
        SummaryGeneratingListener listener = new SummaryGeneratingListener();
        launcher.registerTestExecutionListeners(listener);
        launcher.execute(b.build());
        TestExecutionSummary s = listener.getSummary();
        System.out.println("TESTS=" + s.getTestsFoundCount() + " PASSED=" + s.getTestsSucceededCount()
            + " FAILED=" + s.getTestsFailedCount() + " SKIPPED=" + s.getTestsSkippedCount());
        for (TestExecutionSummary.Failure f : s.getFailures()) {
            System.out.println("FAILURE: " + f.getTestIdentifier().getDisplayName() + " -> " + f.getException());
        }
        if (s.getTestsFailedCount() > 0 || s.getTestsFoundCount() == 0) System.exit(1);
    }
}
'''


def run_tests(cp: str, work: Path) -> tuple[int, str, dict]:
    runner_src = work / "D9JUnitRunner.java"
    runner_src.write_text(build_launcher_java(), encoding="utf-8")
    classes = work / "classes"
    compile_args = work / "launcher.args"
    compile_args.write_text(
        "-cp\n" + cp + "\n-d\n" + str(classes).replace("\\", "/") + "\n"
        + str(runner_src).replace("\\", "/") + "\n", encoding="utf-8",
    )
    proc = subprocess.run(
        ["javac", f"@{compile_args}"],
        cwd=str(ROOT), capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=180,
    )
    if proc.returncode != 0:
        return proc.returncode, proc.stdout + proc.stderr, {}
    test_classes = sorted(
        "org.flowengine.system.service.impl." + p.stem
        for p in TEST.glob("D9*Test.java")
    )
    if not test_classes:
        return 1, "未发现 D9 测试类", {}
    run_args = work / "java.args"
    run_args.write_text(
        "-cp\n" + str(classes).replace("\\", "/") + ";" + cp + "\nD9JUnitRunner\n"
        + "\n".join(test_classes) + "\n", encoding="utf-8",
    )
    proc = subprocess.run(
        ["java", f"@{run_args}"],
        cwd=str(ROOT), capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=600,
    )
    output = (proc.stdout + "\n" + proc.stderr).strip()
    m = re.search(r"TESTS=(\d+) PASSED=(\d+) FAILED=(\d+) SKIPPED=(\d+)", output)
    info = {"testClasses": test_classes}
    if m:
        info.update(tests=int(m.group(1)), passed=int(m.group(2)),
                    failed=int(m.group(3)), skipped=int(m.group(4)))
    return proc.returncode, output, info


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--keep", action="store_true")
    ap.add_argument("--out", default=None, help="保留编译产物到指定目录（供 HTTP Harness 启动）")
    args = ap.parse_args()
    cp, lombok = classpath()
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "classpath.txt").write_text(cp, encoding="utf-8")
    if args.out:
        work = Path(args.out).resolve()
        (work / "classes").mkdir(parents=True, exist_ok=True)
    else:
        work = Path(tempfile.mkdtemp(prefix="d9-javac-", dir="C:/Users/45113/AppData/Local/Temp"))
    try:
        rc, out = run_javac(cp, lombok, work)
        (OUT / "javac.log").write_text(out, encoding="utf-8")
        print("JAVAC_RC=", rc)
        if rc != 0:
            print(out[-4000:])
            return rc
        rc, out, info = run_tests(cp, work)
        (OUT / "junit.log").write_text(out, encoding="utf-8")
        info["javac"] = "PASS"
        info["junit"] = "PASS" if rc == 0 else "FAIL"
        info["sourceFiles"] = len(sources())
        (OUT / "unit.json").write_text(json.dumps(info, ensure_ascii=False, indent=2), encoding="utf-8")
        print("JUNIT_RC=", rc, json.dumps(info, ensure_ascii=False))
        if rc != 0:
            print(out[-4000:])
        return rc
    finally:
        if not args.keep and not args.out:
            shutil.rmtree(work, ignore_errors=True)


if __name__ == "__main__":
    raise SystemExit(main())

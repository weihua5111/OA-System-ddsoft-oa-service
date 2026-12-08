#!/usr/bin/env python3
"""Architecture debt ledger guard.

Rules:
  - Every @Disabled architecture test in flowengine-archtest must be registered
    in scripts/arch/arch-debt.json (by method name).
  - Every registered entry must still have a matching @Disabled test;
    a stale entry means the rule was silently dropped.
  - Entries past their due date fail the build (explicit延期 required: update due
    with a reason in git history).

Usage:
  python3 scripts/arch/check_arch_debt.py            # CI gate
  python3 scripts/arch/check_arch_debt.py --report   # print markdown table
  python3 scripts/arch/check_arch_debt.py --progress # print live progress vs baseline
  python3 scripts/arch/check_arch_debt.py --self-test
"""

from __future__ import annotations

import json
import re
import sys
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LEDGER = ROOT / "scripts/arch/arch-debt.json"
ARCHTEST_DIR = ROOT / "flowengine-archtest/src/test/java/org/flowengine/arch"

METHOD_RE = re.compile(r"\bvoid\s+(\w+)\s*\(")


def load_ledger() -> list[dict]:
    return json.loads(LEDGER.read_text(encoding="utf-8"))["entries"]


def progress(entries: list[dict], today: date) -> str:
    """Render live import count vs frozen baseline for every scoped debt entry.

    Gives the long-lived workflow debts a visible, reproducible progress signal:
    the frozen baseline is the gate, the live count shows whether it is trending down.
    M1 edge counts are intentionally absent here — they require an ArchUnit run;
    use the ModuleBoundaryRulesTests [M1] line for that.
    """
    from check_arch_violation_growth import count_imports

    lines = [
        "# 架构债务进度（实时复测）",
        "",
        "> import 数由 G7 同口径实时统计；基线冻结于 arch-debt.json，下降不自动放行（需同步收紧基线）。",
        "> M1 字节码边数需跑 `mvn -pl flowengine-archtest test -Dtest=ModuleBoundaryRulesTests` 查看 [M1] 行。",
        "",
        f"{'ID':<8}{'域':<12}{'基线':>6}{'当前':>6}{'变化':>8}{'到期日':>12}{'剩余天':>8}  状态",
    ]
    for e in entries:
        if e.get("trend") == "cleared":
            continue
        module = e.get("growth_check_module")
        baseline = e.get("remeasured_imports")
        if not module or not isinstance(baseline, int):
            lines.append(f"{e['id']:<8}{e.get('domain', ''):<12}{'—':>6}{'—':>6}{'—':>8}"
                         f"{e.get('due', ''):>12}{'—':>8}  口径缺失（G7 SKIPPED）")
            continue
        package = e.get("growth_check_package")
        total = 0
        missing = False
        for m in (x.strip() for x in module.split(",") if x.strip()):
            src = ROOT / m / "src" / "main" / "java"
            if not src.exists() or (package and not (src / package).exists()):
                missing = True
                break
            total += count_imports(src, package)
        if missing:
            lines.append(f"{e['id']:<8}{e.get('domain', ''):<12}{baseline:>6}{'?':>6}{'?':>8}"
                         f"{e.get('due', ''):>12}{'—':>8}  扫描路径缺失")
            continue
        delta = total - baseline
        remain = (date.fromisoformat(e["due"]) - today).days
        if delta > 0:
            status = "增长（门禁会失败）"
        elif delta < 0:
            status = "下降（可按实测收紧基线）"
        else:
            status = "持平"
        if remain < 0:
            status += " · 已逾期"
        change = f"{delta:+d}"
        lines.append(f"{e['id']:<8}{e.get('domain', ''):<12}{baseline:>6}{total:>6}{change:>8}"
                     f"{e.get('due', ''):>12}{remain:>8}  {status}")
    return "\n".join(lines)


def find_disabled_methods() -> set[str]:
    out: set[str] = set()
    if not ARCHTEST_DIR.exists():
        return out
    for path in ARCHTEST_DIR.glob("*.java"):
        lines = path.read_text(encoding="utf-8", errors="ignore").splitlines()
        for i, line in enumerate(lines):
            if not line.strip().startswith("@Disabled"):
                continue
            # Look ahead up to 8 lines for the test method name.
            window = "\n".join(lines[i : i + 8])
            m = METHOD_RE.search(window)
            if m:
                out.add(m.group(1))
    return out


def check(entries: list[dict], disabled: set[str], today: date) -> tuple[list[str], list[str], list[str]]:
    registered = {e["method"] for e in entries}
    unregistered = sorted(disabled - registered)
    # trend=cleared 的条目是已解除债务：规则已恢复启用，但保留条目与 0 基线，
    # 供 G7 增量门禁继续监控这两个模块，避免"解除后失去防反弹基线"。
    released = {e["method"] for e in entries if e.get("trend") == "cleared"}
    stale = sorted((registered - disabled) - released)
    overdue = []
    for e in entries:
        if e["method"] not in disabled:
            continue
        try:
            due = date.fromisoformat(e["due"])
        except ValueError:
            overdue.append(f"{e['id']} invalid due date: {e['due']}")
            continue
        if due < today:
            overdue.append(f"{e['id']} ({e['method']}) due {e['due']}, today {today.isoformat()}")
    return unregistered, stale, overdue


def violations_of(entry: dict) -> tuple[int | str, int | str]:
    """Return (registered count, remeasured count). New v2 schema uses explicit
    registered_violations / remeasured_imports; v1 had a single observed_violations."""
    registered = entry.get("registered_violations", entry.get("observed_violations", "n/a"))
    remeasured = entry.get("remeasured_imports", "—")
    return registered, remeasured


def report(entries: list[dict]) -> str:
    lines = [
        "# 架构债务登记册",
        "",
        "> 唯一事实来源：`scripts/arch/arch-debt.json`",
        "> 本文件由 `scripts/arch/check_arch_debt.py --report` 生成，勿手工编辑表格。",
        "",
        "## 说明",
        "",
        "每条被 `@Disabled` 的架构规则都必须在此登记，包含编号、实测违规数、解除条件、责任人与到期日。",
        "CI 在 verify 阶段执行到期检查：登记册中的条目若超过 due 仍未被移除，构建失败。",
        "",
        "**挂账不是免责。** 到期必须给出两种结果之一：规则恢复启用，或经显式审批延期（更新 due 并写明理由）。",
        "",
        "**复测口径**：登记违规是登记时架构测试统计的依赖边数（字节码级）；源码复测(import) 是 2026-12-08",
        "用 grep 统计的源码 import 行数。两者口径不同，不可直接相减；但 AD-005 / AD-006 的登记值与",
        "复测值使用同一口径（均为 import 行数）。AD-003 的 523 条边多为 converter 方法签名里的 PO 类型引用，",
        "其复测值 3 是该子包的 import 行数，仅作为挡增量的领先指标，与 523 不可换算。",
        "",
        "**增量门禁**：G7 以 `remeasured_imports` 冻结源码 import 基线，新增即失败、下降只报告；",
        "规则只覆盖部分包时用 `growth_check_package` 把统计收窄到子包；确实不可复现的规则必须显式标注",
        "`growth_check_module: null`，不得静默跳过。已解除条目同样保留 0 基线，防止规则恢复后反弹。",
        "",
    ]
    active = [e for e in entries if e.get("trend") != "cleared"]
    released = [e for e in entries if e.get("trend") == "cleared"]
    header = ("| ID | 规则方法 | 域 | 登记违规 | 源码复测(import) | 趋势 | 到期日 | 责任人 |",
              "| --- | --- | --- | --- | --- | --- | --- | --- |")
    lines.extend([f"## 当前挂账（{len(active)} 条）", "", *header])
    for e in active:
        registered, remeasured = violations_of(e)
        lines.append(
            f"| {e['id']} | `{e['method']}` | {e['domain']} | {registered} | {remeasured} "
            f"| {e.get('trend', '—')} | {e['due']} | {e['owner']} |"
        )
    released_header = ("| ID | 规则方法 | 域 | 登记违规 | 源码复测(import) | 趋势 | 解除日期 | 责任人 |",
                       "| --- | --- | --- | --- | --- | --- | --- | --- |")
    lines.extend(["", f"## 已解除并保留防反弹基线（{len(released)} 条）", "", *released_header])
    for e in released:
        registered, remeasured = violations_of(e)
        lines.append(
            f"| {e['id']} | `{e['method']}` | {e['domain']} | {registered} | {remeasured} "
            f"| {e.get('trend', '—')} | {e.get('released_on', '—')} | {e['owner']} |"
        )

    # 延期必须留痕：治理原则要求「到期只能显式延期并记录理由」，
    # 只改 JSON 里的 due 会让理由在人生成的报告里消失，等于静默延期。
    extended = [e for e in entries if e.get("extensions")]
    if extended:
        lines.extend([
            "",
            f"## 延期记录（{len(extended)} 条）",
            "",
            "延期不是免责：原到期日与理由都留在此处，理由不成立即应恢复启用规则。",
            "",
            "| ID | 原到期 | 新到期 | 延期日 | 理由 |",
            "| --- | --- | --- | --- | --- |",
        ])
        for e in extended:
            for x in e["extensions"]:
                lines.append(f"| {e['id']} | {x['from']} | {x['to']} | {x['on']} | {x['reason']} |")

    lines.extend([
        "",
        "## 模块维度基线（M1，不占本登记册编号）",
        "",
        "上表口径是 R4：按 `..infrastructure..` **包名**判定，所以只覆盖包名合规的类。"
        "`flowengine-archtest` 的 `ModuleBoundaryRulesTests`（M1）改用类的**来源 Maven 模块**判定，"
        "覆盖包名跑偏的那部分——编码规范 §2.1 写的是「分层靠 Maven 模块边界判定，不靠包名」，"
        "M1 才是按这句话执行的门禁，R1–R6 是历史实现。",
        "",
        "M1 的存量数字冻结在 `ModuleBoundaryRulesTests.BASELINE_EDGES`（键为域名，值为依赖边数），"
        "由 `py scripts/arch/check_arch_debt.py` 的兄弟门禁 `mvn -pl flowengine-archtest test` 直接拦截："
        "**只减不增，减了必须同步改小**。它不进本登记册的 `entries`，"
        "因为登记册的校验前提是一条 `@Disabled` 规则（`check_arch_debt.py` 双向核对），"
        "而 M1 对存量域是启用+棘轮，没有 `@Disabled` 可镜像——这是刻意选择："
        "挂 `@Disabled` 会让这 5 个域连「不许变差」都没有。",
        "",
        "2026-12-05 全量 `clean install` 后实测 32 域，第四批删除 7 个不运行的四件套域后剩 25 域，"
        "第五批给 monitor 补覆盖后共 26 域，第六批 community 归零后：22 个 0 边（严格守护）+ 4 个有存量。"
        "被删的 `dynamic` / `formtabledocument` / `portal` / `search` / `tool` 此前"
        "**根本不在 archtest 的 classpath 上**，任何分层规则都没看过它们；`studio` 仍在守护清单内。"
        "第五批 form 归位到标准四层后 M1 实测 329 边（与归位前基线持平，归位暴露的直连 Mapper 已改走仓储端口），"
        "monitor 三模块接入后 M1 实测 0 边（domain 单向依赖，无反向）。"
        "2026-12-07 全量 `clean install` 复测后 oaproject 由 3134 降至 3097（第四批清理其 PO 后自然收敛），"
        "基线同步收紧，其余域持平。"
        "2026-12-08 第七批把 oaproject 两个错放常量类 `OaTaskConstants` / `OaTaskStatus` "
        "从 infrastructure 物理迁入 domain（package 不变），M1 由 3097 降至 3076；"
        "其余 3076 边主体为 37 个 service 直连 82 个 PO + 72 个 Mapper，属大规模端口重构，待专项处理。",
        "",
        "**与本登记册口径冲突处（以 M1 实测为准）**：",
        "",
        "- AD-006 记 community「已归零」，包维度 2026-12-03 已解除，模块维度 251 条边曾长期未清"
        "（其中 228 条来自 `CommunityService`）。成因不是应用层乱 import，而是公共件被放错模块："
        "`CommunityCacheService`(141) / `CommunityBusinessException`(73) / "
        "`CommunityDistributedLockService`(21) / `CommunityConstants`(12) / `BatchValidationUtils`(4) "
        "住在 `flowengine-community-infrastructure`，包名却是 `org.flowengine.community.config` / `.common.*`，"
        "R4 看不见、M1 看得见。第六批已按真实职责归位：异常/常量/工具/锁 key 物理迁入 domain（package 不变），"
        "缓存/锁服务抽 domain 端口（`CommunityCachePort` / `CommunityDistributedLockPort`）、"
        "Redis 实现留在 infra，应用层改注入端口。M1 实测 251 → 0，AD-006 在模块维度也已解除。",
        "- AD-001 记 oaproject 1542 条（包维度），模块维度实测 3134 条，约为 2.0 倍；"
        "AD-002 workflow 7667 vs 模块维度 4415，方向相反。两套口径不可互相换算，"
        "只能各自棘轮，这也是 M1 单独建基线而不复用 `registered_violations` 的原因。",
        "- AD-007：im 基线 264 → 270。基线冻结于 2026-12-05，之后并行开发线合入 5 个 im 功能 commit"
        "（站内邮件发信通道、群邀请链接与二维码、黑名单与消息举报、会话 Redis 缓存、已读上报去重复 COUNT），"
        "新增 6 条 application → infrastructure 边（直连 infrastructure 的 Mapper / PO / RepositoryImpl / CacheService）。"
        "im 归位专项按指示回退、不做超范围重写，故按「改大需附债务编号并说明理由」以实测登记；"
        "解除条件为 im 服务层端口重构后按实测收紧。",
        "",
        "复现命令：`mvn -B -ntp -pl flowengine-archtest test -Dtest=ModuleBoundaryRulesTests`"
        "（测试会打印当前登记域的实时边数）；"
        "`python3 scripts/arch/check_arch_debt.py --progress` 打印每条挂账的 import 基线/当前值/到期剩余天数，"
        "供定期复测存量是否下降。",
        "",
        "## 治理原则",
        "",
        "1. **净增长为零**：整改期内违规数只减不增。AD-004 从 4919 升至 5574 属反例，必须纠正。",
        "2. **先易后难**：AD-005（28 → 18 → 0）、AD-006（25 → 15 → 0）已于 2026-12-03 经 P1→P2→P3 全部解除，ArchUnit 规则恢复启用。",
        "3. **到期不放水**：到期日只能显式延期并记录理由，不允许静默删除登记条目；解除条目保留 0 基线供 G7 监控。",
        "4. **新增即失败**：源码出现未登记的 `@Disabled` 架构规则，CI 立即失败。",
        "",
        "## 变更历史",
        "",
        "- 2026-12-03：建立登记册，从源码提取 6 条挂账规则（外部评价所称 14 条与实际不符，以源码为准）。",
        "- 2026-12-03：v2 增加源码复测字段。初次实测 AD-005 / AD-006 违规反弹；其余 4 条因统计口径不同不能直接比较。",
        "- 2026-12-03：P1（A 档 7 类）后 AD-005 28→18、AD-006 25→15；P2（B 档窄契约）+ P3（FeFileAuthShareService / CommunityService 专项）后两者均归零，ArchUnit 规则恢复启用，保留 0 基线进入 G7。",
        "- 2026-12-05：新增 M1（模块维度）门禁与其章节。同日实测发现 crm 一处 CI 全绿的真实假绿"
        "（`AttendanceGroupApplicationServiceImpl` 直连 Mapper/PO，因包名缺 `.application.` 段而躲过 R4），"
        "已改走既有 Repository 端口修复；另发现 6 个域从未进入 archtest classpath。",
        "- 2026-12-05：核对 AD-006 口径——包维度归零成立，模块维度仍有 251 条边（详见 M1 章节）。",
        "- 2026-12-05：AD-001～AD-004 到期处置。G7 复测 over=0 improved=0（四条挂账的源码 import 一条未降），"
        "而 M1 实测模块维度边数为 oaproject 3134 / workflow 4415，距原到期 2026-12-31 仅 26 天不可能清零；"
        "规则恢复启用会直接红掉 CI，故经显式指示延期至 2027-03-31 并逐条记录理由，"
        "期内由 M1 棘轮（只减不增）与 G7（import 不增长）双重约束。",
        "- 2026-12-07：第四批删除 7 个不运行的四件套域、4 个孤儿模块与 business 三模块；"
        "M1/M2 域清单与基线同步收缩，只减不增；note 四件套接入 server 运行时。",
        "- 2026-12-07：第五批 form 归位到标准四层（api 中的 application/domain/infrastructure 类物理迁移，"
        "不改 package 与 URL），两处直连 Mapper 改走仓储端口，M1 边数保持 329；"
        "monitor 三模块（历史命名 flowengine-application-monitor）补入 M1/M2 覆盖，实测 0 边。"
        "im 因归位后 M1 由 264 激增至 877（底层的 infrastructure 服务类被应用层直接注入），"
        "按指示回退归位、维持现状，留待后续专项重构服务层端口。",
        "- 2026-12-08：第六批 community 归零。异常/常量/校验工具/锁 key 物理迁入 domain（package 不变）；"
        "缓存与分布式锁服务抽 domain 端口，Redis/Caffeine 实现留在 infra，应用层改注入端口。"
        "M1 实测 251 → 0，基线移除 community 条目，AD-006 在模块维度解除。",
        "- 2026-12-08：第七批 oaproject 两个错放常量类（OaTaskConstants / OaTaskStatus）"
        "从 infrastructure 迁入 domain（package 不变），M1 实测 3097 → 3076，基线同步收紧。"
        "workflow 按指示只做只读审计、未改源码，改动清单见 docs/architecture/20261208-workflow-改动清单-待确认.md。",
    ])
    return "\n".join(lines)


def self_test() -> int:
    entries = [
        {"id": "T-1", "method": "rule_a", "domain": "x", "observed_violations": 1,
         "registered": "2026-01-01", "due": "2026-12-31", "owner": "t", "release_condition": "x"}
    ]
    unreg, stale, overdue = check(entries, {"rule_a", "rule_b"}, date(2026, 12, 3))
    assert unreg == ["rule_b"], unreg
    assert stale == [], stale
    assert overdue == [], overdue
    unreg, stale, overdue = check(entries, {"rule_a"}, date(2027, 1, 1))
    assert overdue, "self-test failed: overdue not detected"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    entries = load_ledger()
    if "--report" in sys.argv:
        print(report(entries))
        return 0
    if "--progress" in sys.argv:
        print(progress(entries, date.today()))
        return 0
    disabled = find_disabled_methods()
    unregistered, stale, overdue = check(entries, disabled, date.today())
    print(
        f"disabled_rules={len(disabled)} registered={len(entries)} "
        f"unregistered={len(unregistered)} stale={len(stale)} overdue={len(overdue)}"
    )
    failed = False
    if unregistered:
        print("ERROR: @Disabled rules missing from ledger:", file=sys.stderr)
        for m in unregistered:
            print(f"  {m}", file=sys.stderr)
        failed = True
    if stale:
        print("ERROR: ledger entries no longer disabled (remove or re-enable rule):", file=sys.stderr)
        for m in stale:
            print(f"  {m}", file=sys.stderr)
        failed = True
    if overdue:
        print("ERROR: architecture debt past due:", file=sys.stderr)
        for item in overdue:
            print(f"  {item}", file=sys.stderr)
        failed = True
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())

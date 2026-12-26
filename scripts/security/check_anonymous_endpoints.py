#!/usr/bin/env python3
"""匿名端点清单的门禁：新增 @SaIgnore 必须同步登记到 ANONYMOUS-ENDPOINTS.md。"""

import argparse
import os
import re
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "ANONYMOUS-ENDPOINTS.md"
REVIEW_DATE = "2026-12-25"
EXCLUDED_DIRS = {".git", "target", "node_modules", "kkfileview", ".workbuddy", "scripts"}

CLASS_NOTES = {
    "AdminSsoAuthController": ("后台单点登录入口", "登录前无法持有会话", "票据验签、凭据校验、刷新令牌轮换"),
    "DeviceAttestationController": ("设备证明挑战与环境登记", "设备 enrolment 发生在登录之前", "nonce 时效、时间戳偏移、设备指纹校验"),
    "RecruitPostController": ("公开招聘列表与详情", "招聘门户面向未登录访客", "只读数据、分页上限、字段白名单"),
    "SseController": ("关闭 SSE 连接", "连接可能先于会话失效而关闭", "仅按连接 ID 释放资源、不读取业务数据"),
    "DataQueryOpenController": ("开放数据查询配置与查询", "对外数据接口按接口码授权", "接口码鉴权、SQL 白名单、返回行数上限"),
    "FeFileManagerController": ("匿名分享信息、子项与下载", "分享链接供外部访问", "分享令牌校验、有效期、下载审计"),
    "OaOfficeCollabController": ("协同房间握手与快照", "relay 与前端进房时无登录态", "共享密钥、房间权限、短时效票据"),
    "OfficeEditorCallbackController": ("OnlyOffice 文档回调", "Document Server 无法登录 OA", "回调 JWT 验签、状态白名单、下载源校验"),
    "OfficeFileDownloadController": ("服务端文档下载", "OnlyOffice 服务端到服务端的通道", "HMAC 验签、时效限制、文件大小上限"),
    "ImTransportController": ("IM SSE 连接建立", "握手阶段尚未建立会话", "连接票据校验、来源白名单"),
    "MetaController": ("指标源连通性探针", "登录页需探测后端可用性", "只返回健康状态、不返回业务数据"),
    "SysLoginSettingsController": ("登录页模板与设置", "登录页渲染先于认证", "只读配置、不含凭据"),
    "AccessController": ("预约二维码、核销与结账", "被邀请人扫码前无 OA 会话", "动态 token、一次性核销、订单状态校验"),
    "ExternalController": ("访客/应聘人员发码、登录、下单", "外部人员在登录前完成流程", "发码频次限制、手机号脱敏、IP 维度限流"),
    "PortalController": ("预约门户配置与复制", "白标门户面向未登录访客", "只读配置、敏感字段过滤"),
    "AdminWebController": ("管理端系统信息", "登录页展示版本信息", "仅公开版本号、不含拓扑或凭据"),
    "AuthController": ("登录、绑定、登出、刷新、注册、租户列表", "这些操作发生在登录之前", "密码错误计数锁定、验证码、刷新令牌轮换"),
    "CaptchaController": ("短信、邮件、图形验证码", "取码发生在登录之前", "短信 1 分钟频次、邮件按邮箱分键、图形验证码校验"),
    "IndexController": ("首页静态入口", "首页对未登录访客开放", "不返回业务数据"),
    "SsoAuthController": ("SSO 登录、校验、登出、用户信息", "SSO 回调时无本地会话", "票据签名、state 校验、一次性票据"),
    "SsoTicketController": ("SSO 票据创建与交换", "未登录时换取本地会话", "短时效、一次性票据、签名校验"),
    "ExternalUseController": ("匿名流程申请与表单配置", "外部申请人在登录前提交", "表单字段白名单、频率限制、敏感字段过滤"),
    "StepSettingChangeStreamController": ("步骤设置变更推送", "前端监听配置变化", "仅推送状态、需复核是否可收窄为登录可见"),
    "WorkflowMiscController": ("流程服务健康检查", "登录前后均需探测可用性", "只返回健康状态、不暴露版本信息"),
    "AssetOpenV1Controller": ("资产对外开放 REST API（列表/详情/建单）", "外部系统使用 API Key 而非 OA 登录态调用", "X-Api-Key/X-Api-Secret 鉴权、scope 校验（asset.read / bill.write）、401 拒绝、全量调用审计、建单申请人取调用方兜底"),
    "AiOpenController": ("自动化 Webhook 触发入口", "外部系统回调无法持有 OA 登录态", "不可猜测 webhookKey 校验、仅已启用且 triggerType=WEBHOOK 的自动化可触发、input <= 4000 字、绑定 POST"),
    "ScanUploadController": ("表单附件扫码上传的手机端入口", "手机扫二维码时没有 OA 会话，也不依赖我们的 App", "一次性令牌（10 分钟、仅存 Redis）、令牌只能上传不能读文件、单会话 10 个文件、每令牌每分钟 20 次限流、与统一上传同一套文件安全校验、模块固定 form"),
}

# 方法级说明优先于类级说明：同一控制器里不同匿名端点的理由可能不同。
METHOD_NOTES = {
    "AuthController.loginByGet": (
        "GET 误用登录端点的明确提示",
        "前端/浏览器直接打开 GET /auth/login 时应得到明确提示而不是 401",
        "不执行登录、不读写任何业务数据，固定返回 405 提示",
    ),
    "AiOpenController.hook": (
        "自动化 Webhook 触发入口",
        "外部系统回调无法持有 OA 登录态，凭不可猜测的 webhookKey 触发",
        "webhookKey 校验、仅已启用且 triggerType=WEBHOOK 的自动化可触发、input <= 4000 字、绑定 POST",
    ),
    "SigninController.check": (
        "会议扫码签到链接校验",
        "扫码落地页手机端无 OA 会话",
        "签到码派生校验、状态门禁、只读会议摘要",
    ),
    "SigninController.signin": (
        "会议扫码签到提交",
        "扫码落地页手机端无 OA 会话",
        "匿名强制校验签到码、同名去重、状态门禁",
    ),
}

METHOD_PATTERN = re.compile(
    r"^\s*(?:@\w+(?:\([^)]*\))?\s+)*(?:public|protected|private|static|final|synchronized|\s)*"
    r"[\w<>\[\],.?\s]+?\s+(\w+)\s*\("
)
MAPPING_PATTERN = re.compile(
    r'@(?:Get|Post|Put|Delete|Patch|Request)Mapping\(\s*(?:value\s*=\s*)?(?:\{)?\s*["\']([^"\']+)'
)


def scan(root: Path = ROOT) -> list[tuple[str, str]]:
    items = []
    for directory, subdirs, files in os.walk(root):
        subdirs[:] = [d for d in subdirs if d not in EXCLUDED_DIRS]
        for name in files:
            if not name.endswith(".java"):
                continue
            path = Path(directory) / name
            rel = path.relative_to(root).as_posix()
            lines = path.read_text(encoding="utf-8", errors="ignore").splitlines()
            class_name = name[:-5]
            class_line = next((i for i, line in enumerate(lines)
                               if re.search(r"\b(?:class|interface)\s+" + re.escape(class_name) + r"\b", line)), -1)
            base = ""
            if class_line >= 0:
                for line in lines[max(0, class_line - 15):class_line]:
                    match = MAPPING_PATTERN.search(line)
                    if match:
                        base = match.group(1)
            counter = {}
            for index, line in enumerate(lines):
                if not line.strip().startswith("@SaIgnore"):
                    continue
                method = "(类级)"
                for ahead in lines[index + 1:index + 25]:
                    match = METHOD_PATTERN.match(ahead)
                    if match and match.group(1) not in ("if", "for", "while", "switch", "catch"):
                        method = match.group(1)
                        break
                endpoint = ""
                bare_mapping = False
                method_mapping = re.compile(
                    r'@(?:Get|Post|Put|Delete|Patch)Mapping\(\s*(?:value\s*=\s*)?(?:\{)?\s*["\']([^"\']+)')
                for window in (lines[index + 1:index + 8], lines[max(0, index - 8):index]):
                    for candidate in window:
                        match = method_mapping.search(candidate)
                        if match:
                            endpoint = match.group(1)
                            break
                        if re.search(r'@(?:Get|Post|Put|Delete|Patch)Mapping(?!\()', candidate):
                            bare_mapping = True
                    if endpoint:
                        break
                if not endpoint and bare_mapping:
                    endpoint = base
                if endpoint and base and not endpoint.startswith("${") and not endpoint.startswith(base):
                    endpoint = base + endpoint
                counter[method] = counter.get(method, 0) + 1
                key = f"{rel}#{class_name}.{method}"
                if counter[method] > 1:
                    key += f"@{counter[method]}"
                items.append((key, endpoint or "(见源码)"))
    return items


def describe(key):
    member = key.split("#", 1)[1].split("@", 1)[0]
    if member in METHOD_NOTES:
        return METHOD_NOTES[member]
    class_name = member.split(".", 1)[0]
    return CLASS_NOTES.get(class_name, ("待复核", "待复核匿名必要性", "待复核风险控制手段"))


def generate(items: list[tuple[str, str]], doc: Path = DOC) -> None:
    lines = [
        "# 匿名端点清单",
        "",
        "本清单覆盖源码中全部 `@SaIgnore` 端点。新增匿名端点必须同步登记，CI 会校验清单与源码一致。",
        "「风险控制手段」是代码已有或应当保持的约束；标记「待复核」的条目需在下一轮复核中补充业务结论。",
        "",
        "| 标识（文件#类.方法） | 路径 | 用途 | 匿名必要性 | 风险控制手段 | 最近复核日期 |",
        "| --- | --- | --- | --- | --- | --- |",
    ]
    for key, endpoint in items:
        purpose, necessity, risk = describe(key)
        lines.append(f"| `{key}` | `{endpoint}` | {purpose} | {necessity} | {risk} | {REVIEW_DATE} |")
    lines += [
        "",
        "## 复核要求",
        "",
        "- 每次修改鉴权规则时同步核对本清单，确认匿名端点仍有必要且控制手段有效。",
        "- 对外服务类端点（预约、访客、招聘、匿名流程）必须保持 IP / 手机号 / 邮箱维度的频次限制。",
        "- 新增 `@SaIgnore` 未登记时，`python3 scripts/security/check_anonymous_endpoints.py` 会失败。",
        "",
    ]
    doc.write_text("\n".join(lines), encoding="utf-8")


def _documented_rows(text: str) -> dict[str, list[str]]:
    rows: dict[str, list[str]] = {}
    for line in text.splitlines():
        match = re.match(r"^\| `([^`]+)` \|(.*)\|\s*$", line)
        if not match:
            continue
        rows[match.group(1)] = [cell.strip() for cell in match.group(2).split("|")]
    return rows


def check(items: list[tuple[str, str]], doc: Path = DOC) -> bool:
    if not doc.exists():
        print(f"缺少清单文件：{doc}")
        return False
    text = doc.read_text(encoding="utf-8")
    documented_rows = _documented_rows(text)
    documented = set(documented_rows)
    actual = {key for key, _ in items}
    missing = sorted(actual - documented)
    extra = sorted(documented - actual)
    incomplete = []
    for key in sorted(actual & documented):
        cells = documented_rows[key]
        # 列：端点 | 用途 | 匿名必要性 | 风险控制手段 | 最近复核日期
        if len(cells) < 5 or any(not cell or "待复核" in cell for cell in cells[1:4]):
            incomplete.append(key)
    print(f"匿名端点：源码 {len(actual)} 项，清单 {len(documented)} 项")
    for key in missing:
        print(f"未登记：{key}")
    for key in extra:
        print(f"清单多余：{key}")
    for key in incomplete:
        print(f"登记理由不完整（用途/匿名必要性/风险控制手段不得为空或待复核）：{key}")
    return not missing and not extra and not incomplete


def self_test() -> int:
    """Fixture asserts a newly added @SaIgnore is detected as unregistered."""
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        source = root / "demo" / "src" / "main" / "java" / "DemoController.java"
        source.parent.mkdir(parents=True)
        head = '@RestController\n@RequestMapping("/demo")\npublic class DemoController {\n'
        first = head + '    @SaIgnore\n    @GetMapping("/open")\n    public String open() { return "ok"; }\n}\n'
        second = head + (
            '    @SaIgnore\n    @GetMapping("/open")\n    public String open() { return "ok"; }\n'
            '    @SaIgnore\n    @PostMapping("/also-open")\n    public String alsoOpen() { return "ok"; }\n}\n'
        )
        doc = root / "ANONYMOUS-ENDPOINTS.md"
        source.write_text(first, encoding="utf-8")
        items = scan(root)
        assert len(items) == 1, items
        # 夹具补充说明，验证生成的清单含真实理由；同时验证「待复核」占位会被判失败
        CLASS_NOTES["DemoController"] = ("示例匿名入口", "登录前需访问", "仅测试用途、不读写业务数据")
        try:
            generate(items, doc)
            assert check(items, doc), "self-test failed: generated doc should match"
            placeholder = doc.read_text(encoding="utf-8").replace("登录前需访问", "待复核匿名必要性")
            doc.write_text(placeholder, encoding="utf-8")
            assert not check(items, doc), "self-test failed: placeholder rationale was accepted"
            generate(items, doc)
            source.write_text(second, encoding="utf-8")
            items = scan(root)
            assert len(items) == 2, items
            assert not check(items, doc), "self-test failed: new @SaIgnore was not detected"
        finally:
            CLASS_NOTES.pop("DemoController", None)
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    parser = argparse.ArgumentParser()
    parser.add_argument("--update", action="store_true", help="按源码重新生成清单")
    args = parser.parse_args()
    items = scan()
    if args.update:
        generate(items)
        print(f"已更新 {DOC}（{len(items)} 项）")
        return 0
    return 0 if check(items) else 1


if __name__ == "__main__":
    sys.exit(main())

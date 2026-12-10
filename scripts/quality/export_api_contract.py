#!/usr/bin/env python3
"""从 Controller 源码导出静态 OpenAPI 3.0 契约骨架。

20261208-chenweihua：运行时 springdoc 已按安全要求整体下线，/v3/api-docs 不再存在。
保留 swagger 注解仅作源码标注，因此契约产物改为构建期静态提取：只描述路径、HTTP 方法、
摘要、鉴权注解与响应信封（R/Result），不生成字段级 schema，也不启动应用。

Usage:
  python3 scripts/quality/export_api_contract.py            # 生成 contracts/openapi-static.json
  python3 scripts/quality/export_api_contract.py --check    # 校验仓库内产物是否最新
  python3 scripts/quality/export_api_contract.py --self-test
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import tempfile
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "contracts/openapi-static.json"
SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}

CONTROLLER_RE = re.compile(r"@(?:RestController|Controller)\b")
CLASS_RE = re.compile(r"^\s*(?:public\s+)?(?:final\s+)?class\s+(\w+)", re.M)
MAPPING_RE = re.compile(r"@(Get|Post|Put|Delete|Patch|Request)Mapping\s*\(([^)]*)\)", re.S)
STRING_RE = re.compile(r'"([^"]*)"')
OPERATION_RE = re.compile(r'@Operation\s*\([^)]*?summary\s*=\s*"([^"]*)"', re.S)
PERMISSION_RE = re.compile(r'@SaCheckPermission\s*\(\s*"([^"]+)"')
SIGNATURE_RE = re.compile(
    r"^\s*(?:public|protected|private)?\s*(?:static\s+)?([\w$<>\[\],.?\s]+?)\s+(\w+)\s*\("
)
HTTP_METHODS = {"get", "post", "put", "delete", "patch"}


def contract_version() -> str:
    """契约版本从根 pom 的 <revision> 派生，不再硬编码。

    为什么：原先固定写 1.0.0，契约没有版本演进语义，消费方无从判断兼容性，
    check_contract_compat.py 的「升 major 才放行破坏性变更」判据也就无从生效。
    取 revision 而非另立版本号，是为了让契约版本与构件版本同源，避免两处漂移。
    """
    pom = ROOT / "pom.xml"
    try:
        m = re.search(r"<revision>([^<]+)</revision>", pom.read_text(encoding="utf-8"))
        if m:
            return m.group(1).strip()
    except OSError:
        pass
    return "0.0.0"


def first_string(value: str) -> str:
    match = STRING_RE.search(value or "")
    return match.group(1) if match else ""


def normalize_path(prefix: str, suffix: str) -> str:
    parts = [part for part in (prefix.strip("/"), suffix.strip("/")) if part]
    return "/" + "/".join(parts) if parts else "/"


def parse_controller(path: Path, root: Path) -> list[dict]:
    text = path.read_text(encoding="utf-8", errors="ignore")
    if not CONTROLLER_RE.search(text):
        return []
    class_match = CLASS_RE.search(text)
    if not class_match:
        return []
    class_name = class_match.group(1)

    prefix = ""
    for mapping in MAPPING_RE.finditer(text[: class_match.start()]):
        prefix = first_string(mapping.group(2))
    if not prefix:
        for mapping in MAPPING_RE.finditer(text[: class_match.start()]):
            prefix = first_string(mapping.group(2))

    lines = text.splitlines()
    class_line_index = text[: class_match.start()].count("\n")
    endpoints: list[dict] = []
    index = class_line_index

    while index < len(lines):
        line = lines[index]
        if not MAPPING_RE.search(line):
            index += 1
            continue

        # @Operation / @SaCheckLogin / @SaCheckPermission 常写在 mapping 注解之前，
        # 因此向前回看紧邻的注解行，否则会漏掉摘要和鉴权信息。
        start = index
        while start - 1 > class_line_index and lines[start - 1].lstrip().startswith("@"):
            start -= 1
        segment_lines = lines[start : index + 1]
        cursor = index + 1
        while cursor < len(lines) and cursor - index < 40:
            current = lines[cursor]
            segment_lines.append(current)
            if re.match(r"^\s*(?:public|protected|private)\b.*\(", current):
                break
            cursor += 1

        segment = "\n".join(segment_lines)
        mapping = MAPPING_RE.search(segment)
        if not mapping:
            index = cursor + 1
            continue

        raw_method = mapping.group(1).lower()
        args = mapping.group(2)
        if raw_method == "request":
            if "RequestMethod.POST" in args:
                raw_method = "post"
            elif "RequestMethod.PUT" in args:
                raw_method = "put"
            elif "RequestMethod.DELETE" in args:
                raw_method = "delete"
            elif "RequestMethod.PATCH" in args:
                raw_method = "patch"
            elif "RequestMethod.GET" in args:
                raw_method = "get"
            else:
                raw_method = "any"

        path_value = first_string(args)
        full_path = normalize_path(prefix, path_value)

        summary_match = OPERATION_RE.search(segment)
        summary = summary_match.group(1) if summary_match else ""
        permissions = PERMISSION_RE.findall(segment)
        authenticated = "@SaCheckLogin" in segment or bool(permissions)

        signature_line = segment_lines[-1]
        signature = SIGNATURE_RE.match(signature_line)
        if signature:
            return_type = " ".join(signature.group(1).split())
            method_name = signature.group(2)
        else:
            return_type = ""
            method_name = ""

        endpoints.append(
            {
                "path": full_path,
                "method": raw_method,
                "summary": summary,
                "controller": class_name,
                "methodName": method_name,
                "responseType": return_type,
                "permissions": permissions,
                "authenticated": authenticated,
                "source": path.relative_to(root).as_posix(),
                "line": index + 1,
            }
        )
        index = cursor + 1

    return endpoints


DTO_EXCLUDE = {
    "R", "Result", "PageResult", "List", "Set", "Collection", "Map", "HashMap",
    "Void", "Object", "String", "Integer", "Long", "Short", "Byte", "Boolean",
    "Double", "Float", "BigDecimal", "BigInteger", "Date", "LocalDateTime",
    "LocalDate", "LocalTime", "Instant", "ResponseEntity", "IPage", "Page",
    "HttpStatus", "MultipartFile", "Serializable",
}
FIELD_RE = re.compile(
    r"^\s*(?:private|protected)\s+(?!static\b)([\w$<>\[\],.?\s]+?)\s+(\w+)\s*(?:=[^;]*)?;",
    re.M,
)
SCHEMA_DESC_RE = re.compile(r'@Schema\s*\([^)]*?description\s*=\s*"([^"]*)"', re.S)


def extract_dto_names(response_type: str) -> list[str]:
    if not response_type:
        return []
    tokens = re.findall(r"\b[A-Z][\w$]*\b", response_type)
    return [token for token in dict.fromkeys(tokens) if token not in DTO_EXCLUDE]


def index_java_sources(root: Path) -> dict[str, list[Path]]:
    index: dict[str, list[Path]] = defaultdict(list)
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        index[path.stem].append(path)
    return index


def schema_for_java_type(java_type: str, known: set[str]) -> dict:
    raw = " ".join(java_type.split())
    base = re.sub(r"<.*>", "", raw).strip()
    if base.endswith("[]") or base in {"List", "ArrayList", "Set", "HashSet", "Collection"}:
        inner_match = re.search(r"<([^,>]+)>", raw)
        inner = inner_match.group(1).strip() if inner_match else ""
        inner_schema = schema_for_java_type(inner, known) if inner else {"type": "object"}
        return {"type": "array", "items": inner_schema}
    if base in {"Map", "HashMap", "LinkedHashMap"}:
        return {"type": "object", "additionalProperties": True}
    if base in {"String", "CharSequence", "Character", "char"}:
        return {"type": "string"}
    if base in {"Integer", "int", "Long", "long", "Short", "short", "Byte", "byte"}:
        return {"type": "integer"}
    if base in {"BigDecimal", "BigInteger", "Double", "double", "Float", "float", "Number"}:
        return {"type": "number"}
    if base in {"Boolean", "boolean"}:
        return {"type": "boolean"}
    if base in {"LocalDateTime", "Instant", "Date", "Timestamp"}:
        return {"type": "string", "format": "date-time"}
    if base in {"LocalDate"}:
        return {"type": "string", "format": "date"}
    if base in {"LocalTime"}:
        return {"type": "string", "format": "time"}
    if base in known:
        return {"$ref": f"#/components/schemas/{base}"}
    return {"type": "object"}


def build_dto_schemas(root: Path, endpoints: list[dict]) -> dict[str, dict]:
    names: set[str] = set()
    for endpoint in endpoints:
        names.update(extract_dto_names(endpoint["responseType"]))
    index = index_java_sources(root)
    schemas: dict[str, dict] = {}
    for name in sorted(names):
        candidates = index.get(name, [])
        if not candidates:
            continue
        source = next((p for p in candidates if "src/main/java" in p.as_posix()), candidates[0])
        text = source.read_text(encoding="utf-8", errors="ignore")
        lines = text.splitlines()
        properties: dict[str, dict] = {}
        for match in FIELD_RE.finditer(text):
            java_type, field_name = match.group(1), match.group(2)
            line_number = text[: match.start()].count("\n")
            window = "\n".join(lines[max(0, line_number - 3) : line_number + 1])
            description_match = SCHEMA_DESC_RE.search(window)
            schema = schema_for_java_type(java_type, names)
            if description_match:
                schema["description"] = description_match.group(1)
            properties[field_name] = schema
        if properties:
            schemas[name] = {
                "type": "object",
                "description": f"静态提取自 {source.relative_to(root).as_posix()}",
                "properties": properties,
            }
    return schemas


def build_contract(root: Path) -> dict:
    endpoints: list[dict] = []
    skipped_methods = 0
    for path in sorted(root.rglob("*.java")):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        endpoints.extend(parse_controller(path, root))

    paths: dict[str, dict] = {}
    duplicate_keys = 0
    for endpoint in endpoints:
        method = endpoint["method"]
        if method not in HTTP_METHODS:
            skipped_methods += 1
            continue
        path_item = paths.setdefault(endpoint["path"], {})
        if method in path_item:
            duplicate_keys += 1
            continue
        operation = {
            "summary": endpoint["summary"],
            "tags": [endpoint["controller"]],
            "security": [{"SaToken": []}] if endpoint["authenticated"] else [],
            "responses": {
                "200": {
                    "description": "OK",
                    "content": {
                        "application/json": {
                            "schema": {"$ref": "#/components/schemas/ApiResponse"}
                        }
                    },
                }
            },
            "x-source": f'{endpoint["source"]}:{endpoint["line"]}',
            "x-java-method": endpoint["methodName"],
            "x-response-type": endpoint["responseType"],
            "x-permissions": endpoint["permissions"],
        }
        path_item[method] = operation

    dto_schemas = build_dto_schemas(root, endpoints)
    for path_item in paths.values():
        for operation in path_item.values():
            candidates = extract_dto_names(operation.get("x-response-type", ""))
            matched = next((name for name in candidates if name in dto_schemas), None)
            if matched:
                operation["responses"]["200"]["content"]["application/json"]["schema"] = {
                    "$ref": f"#/components/schemas/{matched}"
                }
                operation["x-response-schema-ref"] = matched

    return {
        "openapi": "3.0.3",
        "info": {
            "title": "FlowEngine 静态接口契约骨架",
            "version": contract_version(),
            "description": (
                "构建期从 Controller 注解提取；运行时 springdoc 已按安全要求下线。"
                "本产物包含路径/方法/鉴权注解/响应信封，以及返回类型直接引用的 DTO/VO 字段级 schema；"
                "静态提取不能替代运行时 OpenAPI 文档。"
            ),
        },
        "components": {
            "securitySchemes": {
                "SaToken": {"type": "http", "scheme": "bearer", "bearerFormat": "Sa-Token"}
            },
            "schemas": {
                "ApiResponse": {
                    "type": "object",
                    "description": "统一响应信封；两套 R 迁移期序列化形状一致。",
                    "properties": {
                        "code": {"type": "integer"},
                        "msg": {"type": "string"},
                        "data": {"description": "业务数据，类型由具体端点决定", "nullable": True},
                        "success": {
                            "type": "boolean",
                            "description": "由 R.isSuccess() 序列化；两套 R 统一后均包含此字段",
                        },
                    },
                    "required": ["code", "msg"],
                },
                **dto_schemas,
            },
        },
        "paths": {key: paths[key] for key in sorted(paths)},
        "x-stats": {
            "controller_endpoints_found": len(endpoints),
            "documented_operations": sum(len(item) for item in paths.values()),
            "duplicate_path_method_keys": duplicate_keys,
            "skipped_non_standard_methods": skipped_methods,
            "dto_schemas_generated": len(dto_schemas),
        },
    }


def render(contract: dict) -> str:
    return json.dumps(contract, ensure_ascii=False, indent=2, sort_keys=True) + "\n"


def self_test() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        src = root / "DemoController.java"
        src.write_text(
            "package demo;\n"
            "import org.springframework.web.bind.annotation.*;\n"
            "@RestController\n@RequestMapping(\"/demo\")\n"
            "public class DemoController {\n"
            "  @Operation(summary = \"列表\")\n"
            "  @GetMapping(\"/list\")\n"
            "  @SaCheckPermission(\"demo:list\")\n"
            "  public R<DemoVO> list() { return null; }\n"
            "}\n",
            encoding="utf-8",
        )
        (root / "DemoVO.java").write_text(
            "package demo;\n"
            "public class DemoVO {\n"
            "  private String name;\n"
            "  private Integer age;\n"
            "  @Schema(description = \"创建时间\")\n"
            "  private LocalDateTime createdAt;\n"
            "}\n",
            encoding="utf-8",
        )
        endpoints = parse_controller(src, root)
        assert len(endpoints) == 1, endpoints
        endpoint = endpoints[0]
        assert endpoint["path"] == "/demo/list", endpoint
        assert endpoint["summary"] == "列表", endpoint
        assert endpoint["permissions"] == ["demo:list"], endpoint
        assert endpoint["authenticated"] is True, endpoint

        contract = build_contract(root)
        schemas = contract["components"]["schemas"]
        assert "DemoVO" in schemas, sorted(schemas)
        assert schemas["DemoVO"]["properties"]["name"] == {"type": "string"}, schemas["DemoVO"]
        assert schemas["DemoVO"]["properties"]["age"] == {"type": "integer"}, schemas["DemoVO"]
        assert schemas["DemoVO"]["properties"]["createdAt"]["description"] == "创建时间", schemas["DemoVO"]
        operation = contract["paths"]["/demo/list"]["get"]
        assert operation["x-response-schema-ref"] == "DemoVO", operation
        assert operation["responses"]["200"]["content"]["application/json"]["schema"] == {
            "$ref": "#/components/schemas/DemoVO"
        }, operation
    print("self-test ok")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()

    if args.self_test:
        return self_test()

    rendered = render(build_contract(ROOT))
    if args.check:
        if not OUTPUT.exists():
            print(f"ERROR: contract artifact missing: {OUTPUT}", file=sys.stderr)
            return 1
        if OUTPUT.read_text(encoding="utf-8") != rendered:
            print("ERROR: static OpenAPI contract is stale; run export_api_contract.py", file=sys.stderr)
            return 1
        stats = json.loads(rendered)["x-stats"]
        print("static contract up-to-date", json.dumps(stats, ensure_ascii=False, sort_keys=True))
        return 0

    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(rendered, encoding="utf-8")
    stats = json.loads(rendered)["x-stats"]
    print(f"wrote {OUTPUT.relative_to(ROOT).as_posix()}", json.dumps(stats, ensure_ascii=False, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

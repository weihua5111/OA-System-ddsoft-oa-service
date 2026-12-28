# Studio 生成提示词版本化契约（STUDIO-AI-13 WP2）

目录结构：

```
spec/prompts/studio-generation/
  README.md
  v1/
    system.json          id=studio.generation.system
    user.json            id=studio.generation.user
    repair.json          id=studio.generation.repair
    json-constraint.json id=studio.generation.json-constraint
```

## 文件契约

每个 `*.json` 为一条版本化提示词模板：

| 字段 | 说明 |
| --- | --- |
| `id` | 全局唯一模板标识（`studio.generation.*`） |
| `version` | 必须与所在版本目录名一致（如 `v1`） |
| `description` | 用途说明与占位符清单 |
| `template` | 模板正文，占位符为 `{{name}}` |
| `sha256` | `template` 字符串 UTF-8 字节的 SHA-256（小写 hex） |

## 校验与可追溯

- 后端 `PromptVersionRegistry` 从 `spec/prompts/studio-generation/<version>/`（或
  `studio.ai.prompts-path` / `STUDIO_PROMPTS_PATH` 指定目录）加载全部 `*.json`，逐条校验字段齐全、
  `version` 与目录一致、`sha256` 与 `template` 实际哈希一致、`id` 唯一；任一不满足 fail-fast。
- 工具/日志/摘要只记录 `id@version#sha前8位`（`PromptVersion.tag()`）或 `revisionTag()`（版本@集合指纹前12位），
  不落模板全文；模板内容变化必须同步更新 `sha256`（同版本内修订）或新增版本目录（不兼容变更，如 `v2/`）。
- 手动复算哈希（仓库根执行）：

```
py -c "import json,hashlib,glob; [print(f, hashlib.sha256((d:=json.load(open(f,encoding='utf-8')))['template'].encode('utf-8')).hexdigest(), d['sha256']) for f in sorted(glob.glob('spec/prompts/studio-generation/v1/*.json'))]"
```

## 槽位说明

- `studio.generation.system`：`catalogIndex` / `catalogDetail` / `designSystem` / `pageSummary` /
  `blockSummary` / `maxNodes` / `jsonConstraint`。
- `studio.generation.user`：`intent` / `prompt` / `pageSummary` / `selectionSummary`。
- `studio.generation.repair`：`errors` / `previousOutput` / `prompt`。
- `studio.generation.json-constraint`：`maxNodes`；由 `JsonOutputConstraintAssembler` 渲染并注入 system prompt，
  明确解析失败进入修复轮兜底（不静默丢弃）。

> 本目录为契约文件，不参与 `scripts/ai-native/spec_lint.py` 的既有 schema 集合（lint 不扫描 `spec/prompts`）。

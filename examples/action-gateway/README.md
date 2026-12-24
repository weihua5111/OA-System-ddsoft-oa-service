# Action Gateway 接入示例与 Conformance

## 快速开始（30 分钟）

1. 启动后端与前端，使用管理员账号登录，从浏览器请求头取得 `Authorization`。
2. 调用只读示例：

```bash
DDSOFT_BASE_URL=http://localhost:8083 DDSOFT_TOKEN="$TOKEN" \
  node examples/action-gateway/call_d8_list.mjs
```

3. 写操作参考 `examples/action-gateway/sdk/ActionGatewayClient.java` 与 `examples/action-gateway/sdk/actionGateway.ts`：必须携带 `request_key` 幂等键，L3/L4 风险动作返回确认卡并等待人工确认，不得绕过 HITL 闸门。

## Conformance 自检

- 契约一致性：`python3 scripts/ai-native/spec_lint.py`
- 可执行评测：`python3 scripts/ai-native/eval_d8.py --task D8-01-01`
- 双轨 UI Parity：`python3 scripts/ai-native/ui_parity_check.py`
- 文档站与 SDK 入口：`python3 scripts/ai-native/d10_docs_gate.py --write`

所有示例禁止硬编码令牌；失败以非零退出码返回，不静默降级为空结果。

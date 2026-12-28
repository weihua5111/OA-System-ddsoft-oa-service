package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3WfAiOrchestration;
import org.flowengine.system.service.D3WfAiOrchestrationActionPort;
import org.flowengine.system.service.impl.D3ActionSupport;
import org.flowengine.system.service.impl.D3AuditTrailService;
import org.flowengine.system.service.impl.D3ClassicRestAudit;
import org.flowengine.system.service.impl.D3ConfirmationStore;
import org.flowengine.system.service.impl.D3SecuritySupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 流程 AI 节点、自然语言编排与仿真 API：入参校验 + 服务端 HITL 确认签发。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d3/wf-ai-orch")
public class D3WfAiOrchestrationGovernanceController {

    private static final int MAX_PAYLOAD = 65536;

    private final D3WfAiOrchestrationActionPort port;
    private final D3ActionSupport support;
    private final D3SecuritySupport security;
    private final D3ConfirmationStore confirmations;

    /** 经典 REST 渠道审计账本（同事务写入；单测直接 new 时为空则跳过）。 */
    @Autowired(required = false)
    private D3AuditTrailService auditTrail;

    public void setAuditTrail(D3AuditTrailService auditTrail) {
        this.auditTrail = auditTrail;
    }

    @SaCheckPermission("ai:workflow:list")
    @GetMapping("/list")
    public R<List<D3WfAiOrchestration>> list(@RequestParam(required = false) String status,
                               @RequestParam(required = false) String bizKey) {
        return R.ok(port.query(limit(status, 64), limit(bizKey, 128)));
    }

    @SaCheckPermission("ai:workflow:add")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        require(body);
        long start = System.nanoTime();
        String bizKey = limit(str(body.get("bizKey")), 128);
        String payload = limit(str(body.get("payloadJson")), MAX_PAYLOAD);
        String requestKey = limit(str(body.get("requestKey")), 128);
        if (bizKey == null || bizKey.isBlank()) {
            throw new ServiceException("[D3_PARAM_INVALID] bizKey 不能为空");
        }
        Map<String, Object> result = port.save(bizKey, payload, requestKey,
                Boolean.TRUE.equals(body.get("aiOriginated")));
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30103.save", "L1", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    /** 人工签发一次性确认令牌；令牌与操作+资源+payload 摘要绑定，AI 不可代签。 */
    @SaCheckPermission("ai:workflow:publish")
    @PostMapping("/confirm")
    public R<Map<String, Object>> confirm(@RequestBody Map<String, Object> body) {
        require(body);
        String tenantId = support.requirePermission("ai:workflow:publish");
        String action = limit(str(body.get("action")), 64);
        String id = limit(str(body.get("id")), 32);
        String payload = limit(str(body.get("payloadJson")), MAX_PAYLOAD);
        if (action == null || id == null) {
            throw new ServiceException("[D3_PARAM_INVALID] action 与 id 不能为空");
        }
        String digest = security.confirmDigest(action, "D3WfAiOrchestration", id, payload);
        org.flowengine.system.domain.SysD3Confirmation c = confirmations.issue(
                tenantId, action, "D3WfAiOrchestration", id, digest, support.actorId(), null);
        return R.ok(Map.of("confirmToken", c.getToken(), "expiresAt", String.valueOf(c.getExpiresAt()),
                "payloadDigest", digest));
    }

    @SaCheckPermission("ai:workflow:publish")
    @Transactional(rollbackFor = Exception.class)
    @PostMapping("/act")
    public R<Map<String, Object>> act(@RequestBody Map<String, Object> body) {
        require(body);
        long start = System.nanoTime();
        Object id = body.get("id");
        Long bizId = parseId(id);
        String action = limit(str(body.get("action")), 64);
        String payload = limit(str(body.get("payloadJson")), MAX_PAYLOAD);
        String requestKey = str(body.get("requestKey"));
        if (bizId == null || action == null || action.isBlank()) {
            throw new ServiceException("[D3_PARAM_INVALID] id 与 action 不能为空");
        }
        Map<String, Object> result = port.act(bizId, action, payload);
        D3ClassicRestAudit.recordSuccess(auditTrail, "d30103.act", "L3", "COMMAND", requestKey, body,
                result, (System.nanoTime() - start) / 1_000_000L);
        return R.ok(result);
    }

    private void require(Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            throw new ServiceException("[D3_PARAM_INVALID] 请求体不能为空");
        }
    }

    private Long parseId(Object id) {
        if (id == null) return null;
        try {
            return Long.valueOf(String.valueOf(id));
        } catch (NumberFormatException e) {
            throw new ServiceException("[D3_PARAM_INVALID] id 必须为数字");
        }
    }

    private String limit(String value, int max) {
        if (value == null) return null;
        if (value.length() > max) throw new ServiceException("[D3_PARAM_TOO_LONG] 入参超过长度上限 " + max);
        return value;
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}

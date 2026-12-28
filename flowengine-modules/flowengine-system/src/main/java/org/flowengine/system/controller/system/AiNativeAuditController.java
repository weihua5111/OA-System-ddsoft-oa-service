package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.impl.D3AuditTrailService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * AI 原生审计账本按 traceId 串联查询（D-03 / §9.3）。
 *
 * <p>GET /workai/admin/ai-native/audit/{traceId}：租户取自当前登录上下文（fail-closed），
 * 经 audit_operation_log.biz_code=traceId 串联 run → step → approval → action 调用单 →
 * outbox 事件 → 审计账本与 fe_ai_audit_log 行。Controller 只转发，查询与组装在服务层完成。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/workai/admin/ai-native")
public class AiNativeAuditController {

    private final D3AuditTrailService auditTrailService;

    @SaCheckPermission("system:config:list")
    @GetMapping("/audit/{traceId}")
    public R<Map<String, Object>> audit(@PathVariable String traceId) {
        return R.ok(auditTrailService.traceChain(traceId));
    }
}

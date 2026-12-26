package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.service.impl.OaAiNativeGovernanceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * OA 六模块 AI 原生写入分级 / 灰度 / 一键关闭运维端点（20261227-chenweihua，v5 9.5）。
 *
 * <p>依赖：OaAiNativeGovernanceService；被依赖：运维人员与 -06 兜底演练脚本。
 * 约束：Controller 只转发，判定与状态维护全部在服务层；切换需 system:config:edit 权限并留审计。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/action/ai-native")
public class OaAiNativeGovernanceController {

    private final OaAiNativeGovernanceService governanceService;

    @SaCheckPermission("system:config:list")
    @GetMapping("/governance")
    public R<Map<String, Object>> state() {
        return R.ok(governanceService.state());
    }

    /** 20261227-chenweihua：运行时切换（一键关闭 / G0~G2 降级 / 灰度 / 单动作收回写权限），立即生效。 */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/governance")
    public R<Map<String, Object>> update(@RequestBody Map<String, Object> body) {
        Long actorId = null;
        try {
            actorId = LoginHelper.getUserId();
        } catch (Exception ignored) {
            // 未登录场景由 @SaCheckPermission 拦截，这里仅取审计操作人
        }
        return R.ok(governanceService.update(body == null ? Map.of() : body, actorId));
    }
}

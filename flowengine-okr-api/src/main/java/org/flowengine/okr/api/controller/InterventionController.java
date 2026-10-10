package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.application.service.MidTermInterventionService;
import org.flowengine.okr.domain.enums.InterventionTypeEnum;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 中期干预接口（方案 §4 M5）。
 * 20261010-chenweihua：本控制器只暴露四个端点，且「决策」端点刻意不提供通用状态修改——
 * 三选一是封闭集合，任何额外选项都会让强制干预退化为可绕过的提醒。
 *
 * <p>操作人取自 {@code LoginHelper}，<b>取不到时不做静默回退</b>（规范硬约束）：
 * 强制干预是追责性操作，把「谁做的决策」写成某个默认用户会让复盘彻底失真。
 */
@Slf4j
@RestController("okrInterventionController")
@RequestMapping("/okr/intervention")
@RequiredArgsConstructor
public class InterventionController {

    private final MidTermInterventionService interventionService;

    /**
     * 强制干预清单（第 6 周健康检查结果）。
     * 20261010-chenweihua：只返回 CRITICAL 且未决策的 KR——
     * 已决策的留在 /decisions 里，让看板上的「待办」始终是真正待办。
     */
    @SaCheckPermission("okr:intervention:list")
    @GetMapping("/scan")
    public R<List<MidTermInterventionService.InterventionItem>> scan(@RequestParam Long cycleId,
                                                                    @RequestParam(required = false) Integer cycleWeek) {
        return R.ok(interventionService.scanCritical(cycleId, cycleWeek));
    }

    /** 某 KR 的干预决策（未决策返回 null） */
    @SaCheckPermission("okr:intervention:list")
    @GetMapping("/decision/{keyResultId}")
    public R<MidTermInterventionService.Decision> decision(@PathVariable Long keyResultId) {
        return R.ok(interventionService.findDecision(keyResultId).orElse(null));
    }

    /** 某周期的全部干预决策（复盘用） */
    @SaCheckPermission("okr:intervention:list")
    @GetMapping("/decisions")
    public R<List<MidTermInterventionService.Decision>> decisions(@RequestParam Long cycleId) {
        return R.ok(interventionService.listDecisionsByCycle(cycleId));
    }

    /**
     * 提交三选一强制决策。
     *
     * @param type 决策类型（adjust_target / adjust_resource / abandon）
     * @param reason 决策原因（必填）
     */
    @SaCheckPermission("okr:intervention:edit")
    @PostMapping("/decide/{keyResultId}")
    public R<Void> decide(@PathVariable Long keyResultId,
                          @RequestParam String type,
                          @RequestParam String reason) {
        InterventionTypeEnum typeEnum = InterventionTypeEnum.ofCode(type);
        if (typeEnum == null) {
            // 在 API 边界拦非法枚举值：让错误信息直接列出合法取值，而不是等到 service 里报「类型为空」
            throw new org.flowengine.common.core.exception.ServiceException(
                    "非法干预决策类型：" + type + "（可选 adjust_target / adjust_resource / abandon）");
        }
        interventionService.decide(keyResultId, typeEnum, reason,
                LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok();
    }
}

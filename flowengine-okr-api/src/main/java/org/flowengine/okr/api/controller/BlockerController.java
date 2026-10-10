package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.application.service.BlockerApplicationService;
import org.flowengine.okr.domain.entity.FeOkrBlocker;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 阻塞项接口（方案 §4 M5）。
 * 20261010-chenweihua：升级/解决/关闭各自独立端点而非通用状态变更接口——
 * 每种动作的前置校验与必填说明不同，合成一个接口会让校验退化成 if-else 堆叠。
 */
@Slf4j
@RestController("okrBlockerController")
@RequestMapping("/okr/blocker")
@RequiredArgsConstructor
public class BlockerController {

    private final BlockerApplicationService blockerService;

    /** 某 KR 的阻塞项列表 */
    @SaCheckPermission("okr:blocker:list")
    @GetMapping("/list/{keyResultId}")
    public R<List<FeOkrBlocker>> list(@PathVariable Long keyResultId) {
        return R.ok(blockerService.listByKeyResult(keyResultId));
    }

    /** 风险看板：周期内未了结的阻塞项 */
    @SaCheckPermission("okr:blocker:list")
    @GetMapping("/open")
    public R<List<FeOkrBlocker>> listOpen(@RequestParam Long cycleId,
                                          @RequestParam(required = false) Long deptId) {
        return R.ok(blockerService.listOpen(cycleId, deptId));
    }

    /** 登记阻塞项 */
    @SaCheckPermission("okr:blocker:add")
    @PostMapping
    public R<Long> raise(@RequestBody FeOkrBlocker blocker) {
        return R.ok(blockerService.raise(blocker));
    }

    /** 标记处理中 */
    @SaCheckPermission("okr:blocker:edit")
    @PostMapping("/{id}/resolving")
    public R<Void> markResolving(@PathVariable Long id) {
        blockerService.markResolving(id);
        return R.ok();
    }

    /** 升级到上级 */
    @SaCheckPermission("okr:blocker:edit")
    @PostMapping("/{id}/escalate")
    public R<Void> escalate(@PathVariable Long id, @RequestParam Long escalateTo) {
        blockerService.escalate(id, escalateTo);
        return R.ok();
    }

    /** 撤回升级（escalated 历史标记保留） */
    @SaCheckPermission("okr:blocker:edit")
    @PostMapping("/{id}/escalate/withdraw")
    public R<Void> withdrawEscalation(@PathVariable Long id) {
        blockerService.withdrawEscalation(id);
        return R.ok();
    }

    /** 解决阻塞项（解决说明必填） */
    @SaCheckPermission("okr:blocker:edit")
    @PostMapping("/{id}/resolve")
    public R<Void> resolve(@PathVariable Long id, @RequestParam String resolveDesc) {
        blockerService.resolve(id, resolveDesc);
        return R.ok();
    }

    /** 关闭阻塞项（承认不解决，原因必填） */
    @SaCheckPermission("okr:blocker:edit")
    @PostMapping("/{id}/close")
    public R<Void> close(@PathVariable Long id, @RequestParam String reason) {
        blockerService.close(id, reason);
        return R.ok();
    }

    /** 删除阻塞项 */
    @SaCheckPermission("okr:blocker:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        blockerService.remove(id);
        return R.ok();
    }
}

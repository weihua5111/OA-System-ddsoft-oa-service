package org.flowengine.avue.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.avue.application.freeflow.AvueFreeFlowApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Avue 自由流 REST 接口（计划 D2，契约=实施计划 3.9 自由流段，逐字对齐）
 * 20261003-chenweihua：路径全在 /avue/freeflow 命名空间下（自由流是 Avue 能力，
 * 不是流程引擎能力，0.5.1/决策 B）；id 一律 String 进出防雪花精度丢失（口径同
 * AvueConfigController）；权限 avue:freeflow:use 覆盖参与人场景（待办/办理/轨迹
 * 的合法用户是收件人与抄送人，不能用 avue:config:* 这类配置者权限）。
 */
@RestController
@RequestMapping("/avue/freeflow")
@RequiredArgsConstructor
public class AvueFreeFlowController {

    private final AvueFreeFlowApplicationService freeFlowService;

    /** apply 请求体：configId 必传，bizTable/bizId 定位业务行，收件人 1..N 串行、抄送人知会 */
    public record ApplyReq(Long configId, String bizTable, String bizId, String title,
                           List<String> targetUsers, List<String> ccUsers) {}

    /** handle 请求体：action=approved|transferred|rejected|returned；transferred 必带
     *  nextTargetUsers（returned 接班人恒为发起人，无需携带），转交/退回均可带
     *  nextCcUsers 追加实例级抄送（契约 3.9 逐字对齐） */
    public record HandleReq(String action, String opinion, List<String> nextTargetUsers, List<String> nextCcUsers) {}

    /** 发起：建实例+首棒队列+抄送；业务行由数据执行器先写，本端点只建流转 */
    @SaCheckPermission("avue:freeflow:use")
    @PostMapping("/apply")
    public R<Map<String, Object>> apply(@RequestBody ApplyReq req) {
        return R.ok(freeFlowService.apply(req.configId(), req.bizTable(), req.bizId(),
            req.title(), req.targetUsers(), req.ccUsers()));
    }

    /** 我的待办：type=task（默认）| cc（抄送我的） */
    @SaCheckPermission("avue:freeflow:use")
    @GetMapping("/todo")
    public R<Map<String, Object>> todo(@RequestParam(defaultValue = "task") String type,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "20") int limit) {
        return R.ok(freeFlowService.todo(type, Math.max(page, 1), Math.min(Math.max(limit, 1), 200)));
    }

    /** 办理本棒（同意/转交/拒绝/退回），服务端校验处理人身份与棒次指针，不信任前端 */
    @SaCheckPermission("avue:freeflow:use")
    @PostMapping("/{taskId}/handle")
    public R<Map<String, Object>> handle(@PathVariable String taskId, @RequestBody HandleReq req) {
        return R.ok(freeFlowService.handle(parseId(taskId), req.action(), req.opinion(),
            req.nextTargetUsers(), req.nextCcUsers()));
    }

    /** 实例轨迹（参与人可见） */
    @SaCheckPermission("avue:freeflow:use")
    @GetMapping("/{instId}/trace")
    public R<List<Map<String, Object>>> trace(@PathVariable String instId) {
        return R.ok(freeFlowService.trace(parseId(instId)));
    }

    /**
     * G5 撤回：发起人撤回尚未被处理的流程整单。
     * 实例→recalled、指针清空、剩余 pending 待办→cancelled；已处理/已结束不可撤（服务端校验）。
     */
    @SaCheckPermission("avue:freeflow:use")
    @PostMapping("/{instId}/recall")
    public R<Map<String, Object>> recall(@PathVariable String instId) {
        return R.ok(freeFlowService.recall(parseId(instId)));
    }

    /**
     * G5 催办：发起人/相关人（处理人/抄送人）对当前待办催办，次数+1 并记录时间，仅落库。
     */
    @SaCheckPermission("avue:freeflow:use")
    @PostMapping("/{taskId}/urge")
    public R<Map<String, Object>> urge(@PathVariable String taskId) {
        return R.ok(freeFlowService.urge(parseId(taskId)));
    }

    /**
     * G5 超时扫描：手动触发一次超时标定（超时待办 timeout_flag=1，只标记不阻塞处理路由）。
     * 标记 CAS 幂等可重复扫描；后续可由调度侧挂定时任务复用本入口。
     */
    @SaCheckPermission("avue:freeflow:use")
    @PostMapping("/timeout-scan")
    public R<Map<String, Object>> timeoutScan() {
        return R.ok(freeFlowService.timeoutScan());
    }

    /** String→Long：非法格式直接可读报错，不吞（口径同 AvueConfigController.parseIdSafely） */
    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID 格式错误: " + raw);
        }
    }
}

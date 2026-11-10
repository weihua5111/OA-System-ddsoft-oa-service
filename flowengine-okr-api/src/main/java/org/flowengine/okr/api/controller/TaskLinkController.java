package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.application.service.TaskLinkApplicationService;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 任务关联接口（方案 §4 M9）。
 * 20261010-chenweihua：<b>本控制器刻意不提供「把任务完成度同步到 KR 进度」的端点</b>。
 * 任务完成情况只以信号形式返回（/signal），是否更新 KR 由人经打卡决定。
 */
@Slf4j
@RestController("okrTaskLinkController")
@RequestMapping("/okr/link")
@RequiredArgsConstructor
public class TaskLinkController {

    private final TaskLinkApplicationService taskLinkService;

    /** 某 KR 关联任务的只读视图（含完成状态信号） */
    @SaCheckPermission("okr:link:list")
    @GetMapping("/tasks/{keyResultId}")
    public R<List<OkrTaskBriefDTO>> listTasks(@PathVariable Long keyResultId) {
        return R.ok(taskLinkService.listTaskBriefs(keyResultId));
    }

    /**
     * 关联任务完成情况信号：{关联任务总数, 已完成数}。
     * 20261010-chenweihua：命名与语义都刻意避开「进度」二字——
     * 一旦叫 progress，就会有人把它填进 KR 的 progress 字段，红线失守。
     */
    @SaCheckPermission("okr:link:list")
    @GetMapping("/signal/{keyResultId}")
    public R<int[]> taskSignal(@PathVariable Long keyResultId) {
        return R.ok(taskLinkService.countTaskSignal(keyResultId));
    }

    /**
     * 防误判联动提示（M11）。
     * 20261010-chenweihua：文案由后端生成，前端不得自行拼接——
     * 否则「什么算完成」「何时该催打卡」这两条红线口径会在各页面各写一遍。
     * 本端点<b>只读</b>，不会改 KR 的任何字段，也没有「同步进度」这类兄弟端点。
     */
    @SaCheckPermission("okr:link:list")
    @GetMapping("/suggestion/{keyResultId}")
    public R<TaskLinkApplicationService.LinkSuggestion> suggestion(@PathVariable Long keyResultId) {
        return R.ok(taskLinkService.suggest(keyResultId));
    }

    /** 关联画像：支撑度 / 里程碑 / 逾期分布（M11） */
    @SaCheckPermission("okr:link:list")
    @GetMapping("/profile/{keyResultId}")
    public R<TaskLinkApplicationService.LinkProfile> profile(@PathVariable Long keyResultId) {
        return R.ok(taskLinkService.profile(keyResultId));
    }

    /** 某任务被哪些 KR 关联（任务侧反向查看） */
    @SaCheckPermission("okr:link:list")
    @GetMapping("/keyResults")
    public R<List<FeOkrTaskLink>> listByTask(@RequestParam Long taskId) {
        return R.ok(taskLinkService.listByTask(taskId));
    }

    /** 挂载任务到 KR */
    @SaCheckPermission("okr:link:link")
    @PostMapping
    public R<Long> link(@RequestBody FeOkrTaskLink link) {
        return R.ok(taskLinkService.link(link));
    }

    /** 批量挂载任务 */
    @SaCheckPermission("okr:link:link")
    @PostMapping("/batch")
    public R<List<Long>> linkBatch(@RequestParam Long keyResultId,
                                   @RequestBody List<Long> taskIds) {
        return R.ok(taskLinkService.linkBatch(keyResultId, taskIds));
    }

    /** 解绑任务（只删关联行，不删任务） */
    @SaCheckPermission("okr:link:link")
    @PostMapping("/unlink")
    public R<Void> unlink(@RequestParam Long keyResultId, @RequestParam Long taskId) {
        taskLinkService.unlink(keyResultId, taskId);
        return R.ok();
    }

    /**
     * 一键拆解：把 KR 拆成若干任务，建在任务域并自动挂回本 KR（M11）。
     * 20261010-chenweihua：这是 OKR 侧唯一向任务域写入的端点，因此单独用 :link 权限
     * （不是 :list）——能看不能建的角色不应拿到它。
     *
     * <p>20261110-chenweihua：planId 可选——给了就把任务建在该计划下（关联行写 plan_id），
     * 不传即老口径「任务只挂 KR」，历史页面与定时任务一行都不用改；
     * 给了但不属于本 KR 时由服务层拒绝，否则任务会落到另一棵计划树的分支里。
     */
    @SaCheckPermission("okr:link:link")
    @PostMapping("/decompose")
    public R<List<Long>> decompose(@RequestParam Long keyResultId,
                                   @RequestParam(required = false) Long planId,
                                   @RequestBody List<OkrTaskCreateCmd> cmds) {
        return R.ok(taskLinkService.decompose(keyResultId, planId, cmds));
    }

    /**
     * 挂载任务并校验周期一致性（M11「周期任务」）。
     * 20261010-chenweihua：taskCycleId 允许不传——任务域不保证每个任务都有周期，
     * 缺失放行、不一致才拒绝。
     */
    @SaCheckPermission("okr:link:link")
    @PostMapping("/linkChecked")
    public R<Long> linkChecked(@RequestParam Long keyResultId,
                               @RequestParam Long taskId,
                               @RequestParam(required = false) Long taskCycleId) {
        return R.ok(taskLinkService.linkWithCycleCheck(keyResultId, taskId, taskCycleId));
    }
}

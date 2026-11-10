package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.application.cmd.OkrPlanCmd;
import org.flowengine.okr.application.service.PlanApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * OKR 计划接口（五级结构「周期 → 目标 → KR → 计划 → 任务」的第四层）。
 *
 * <p>开发时间：2026-11-10 作者：chenweihua
 *
 * <p>背景：产品要求「每个 kr 都要有具体计划、每个计划要有具体的支撑任务」，
 * 并给前端一次性拉整棵树的聚合读接口（此前要发 4 个请求再自己拼）。
 *
 * <p>三条刻意：
 * <ol>
 *   <li><b>只有读树、没有写树</b>：树是派生视图，写仍按单层接口走，
 *       否则一次提交要同时改五层，事务边界与留痕都说不清。</li>
 *   <li><b>计划状态不在本层维护</b>：返回的 status 由服务按该计划下任务完成情况派生，
 *       库里没有这一列，因此也没有「改计划状态」的端点。</li>
 *   <li><b>删除走路径变量、修改走 body 的 id</b>：与既有 KR 接口同形
 *       （{@code POST /okr/plan/update} + {@code POST /okr/plan/{id}/remove}），
 *       前端两套页面不用各写一种调法。</li>
 * </ol>
 *
 * <p>与 OKR 其余控制器一致，不加 {@code @Log}：本模块的操作留痕走
 * {@code OkrChangeRecorder}（字段级、可回溯到具体计划），比通用请求日志更细。
 */
@Slf4j
@RestController("okrPlanController")
@RequestMapping("/okr/plan")
@RequiredArgsConstructor
public class PlanController {

    private final PlanApplicationService planService;

    /**
     * 一次性返回 周期 → 目标 → KR → 计划 → 任务 五级树。
     *
     * <p>可见性与目标列表页同源（服务内复用 listByCycle 的六档判定），
     * 这里不再判一次——多判一次就多一份会漂移的口径。
     *
     * @param cycleId 为空返回全部周期
     * @param keyword 大小写不敏感，命中目标名/KR 名/计划名/任务名；命中节点保留祖先链
     */
    @SaCheckPermission("okr:plan:list")
    @GetMapping("/tree")
    public R<PlanApplicationService.OkrPlanTreeView> tree(@RequestParam(required = false) Long cycleId,
                                                           @RequestParam(required = false) String keyword) {
        return R.ok(planService.tree(cycleId, keyword));
    }

    /** 某 KR 下的计划列表（含派生状态与该计划下的支撑任务） */
    @SaCheckPermission("okr:plan:list")
    @GetMapping("/list/{krId}")
    public R<List<PlanApplicationService.OkrPlanNode>> listByKr(@PathVariable Long krId) {
        return R.ok(planService.listByKr(krId));
    }

    /**
     * 新建单条计划（body 里的 {@code krId} 必填、{@code tasks} 至少一条）。
     *
     * <p>20261110-chenweihua：与 {@code /okr/keyResult/createWithPlan} 同一条服务链路，
     * 因此同样受「每个计划要有具体的支撑任务」约束——计划建出来却没有任务，
     * 树上就是一个点不开的空分支，产品规则明确不允许这种状态存在。
     * 后续给已有计划补任务走 {@code POST /okr/link/decompose?planId=}。
     */
    @SaCheckPermission("okr:plan:save")
    @PostMapping
    public R<Long> create(@RequestBody @Valid OkrPlanCmd cmd) {
        return R.ok(planService.create(cmd));
    }

    /** 修改计划（id 取自 body，与 KR 的 /update 同形） */
    @SaCheckPermission("okr:plan:save")
    @PostMapping("/update")
    public R<Void> update(@RequestBody @Valid OkrPlanCmd cmd) {
        planService.update(cmd.getId(), cmd);
        return R.ok();
    }

    /** 删除计划（计划下还挂着支撑任务时由服务拒绝，避免任务变成无归属孤儿） */
    @SaCheckPermission("okr:plan:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        planService.remove(id);
        return R.ok();
    }
}

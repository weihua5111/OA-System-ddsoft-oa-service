package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.api.vo.PageResultVO;
import org.flowengine.okr.application.cmd.KeyResultCmd;
import org.flowengine.okr.application.service.KeyResultApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 关键结果接口（方案 §4 M3）。
 * 20261010-chenweihua：入参 KeyResultCmd 刻意不含 currentValue/progress，
 * 让「进度只能由打卡写入」这条红线在契约层面就成立。
 */
@Slf4j
@RestController("okrKeyResultController")
@RequestMapping("/okr/keyResult")
@RequiredArgsConstructor
public class KeyResultController {

    private final KeyResultApplicationService keyResultService;

    /** KR 分页列表 */
    @SaCheckPermission("okr:keyResult:list")
    @GetMapping("/page")
    public R<PageResultVO<FeOkrKeyResult>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                @RequestParam(required = false) Long cycleId,
                                                @RequestParam(required = false) Long objectiveId,
                                                @RequestParam(required = false) Long ownerId,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String keyword) {
        PageResult<FeOkrKeyResult> result = keyResultService.page(pageNum, pageSize, cycleId, objectiveId, ownerId, status, keyword);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 某目标下全部 KR */
    @SaCheckPermission("okr:keyResult:list")
    @GetMapping("/list")
    public R<List<FeOkrKeyResult>> list(@RequestParam Long objectiveId) {
        return R.ok(keyResultService.listByObjective(objectiveId));
    }

    /**
     * 某目标下全部 KR（路径参数版本，对齐前端 by-objective 调用）。
     * 20261104-chenweihua：与 {@link #list(Long)} 同口径，仅路径形状不同，
     * 供前端 /okr/key-result/by-objective/{objectiveId} 直接对接。
     */
    @SaCheckPermission("okr:keyResult:list")
    @GetMapping("/by-objective/{objectiveId}")
    public R<List<FeOkrKeyResult>> listByObjective(@PathVariable Long objectiveId) {
        return R.ok(keyResultService.listByObjective(objectiveId));
    }

    /** KR 详情 */
    @SaCheckPermission("okr:keyResult:query")
    @GetMapping("/{id}")
    public R<FeOkrKeyResult> detail(@PathVariable Long id) {
        return R.ok(keyResultService.detail(id));
    }

    /** 新建 KR */
    @SaCheckPermission("okr:keyResult:add")
    @PostMapping
    public R<Long> create(@RequestBody KeyResultCmd cmd) {
        return R.ok(keyResultService.create(toEntity(cmd)));
    }

    /**
     * KR 带计划原子创建（五级结构「周期 → 目标 → KR → 计划 → 任务」的整树写入入口）。
     *
     * <p>20261110-chenweihua：body 就是普通 KeyResultCmd，额外带 plans[]，
     * 每条计划再自带 tasks[]（至少一条）。计划里的 krId 不用传——由刚落库的这条 KR 决定，
     * 传了也被忽略，免得前端拼出一条和 KR 不同周期/不同目标的计划，
     * 那种数据在树上按 kr_id 聚合时会显示成另一条 KR 的分支。
     *
     * <p>权限沿用 okr:keyResult:add：这是 KR 的创建入口之一，
     * 单独发一个 plan 权限会让「能建 KR 的人建不出合规的 KR」。
     * 老 /create 一字未改：目标内联建 KR、复制周期等既有链路仍按「只建 KR」用。
     */
    @SaCheckPermission("okr:keyResult:add")
    @PostMapping("/createWithPlan")
    public R<Long> createWithPlan(@RequestBody KeyResultCmd cmd) {
        return R.ok(keyResultService.createWithPlans(toEntity(cmd), cmd.getPlans()));
    }

    /** 修改 KR */
    @SaCheckPermission("okr:keyResult:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody KeyResultCmd cmd) {
        keyResultService.update(toEntity(cmd));
        return R.ok();
    }

    /** 删除 KR */
    @SaCheckPermission("okr:keyResult:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        keyResultService.remove(id);
        return R.ok();
    }

    /** 命令对象 → 领域实体（不含 currentValue/progress，它们由打卡链路写入） */
    private FeOkrKeyResult toEntity(KeyResultCmd cmd) {
        FeOkrKeyResult kr = new FeOkrKeyResult();
        kr.setId(cmd.getId());
        kr.setObjectiveId(cmd.getObjectiveId());
        kr.setTitle(cmd.getTitle());
        kr.setDescription(cmd.getDescription());
        kr.setAttachJson(cmd.getAttachJson());
        kr.setMetricType(cmd.getMetricType());
        kr.setKrType(cmd.getKrType());
        kr.setDirection(cmd.getDirection());
        kr.setUnit(cmd.getUnit());
        kr.setStartValue(cmd.getStartValue());
        kr.setTargetValue(cmd.getTargetValue());
        kr.setOwnerId(cmd.getOwnerId());
        kr.setDeptId(cmd.getDeptId());
        kr.setWeight(cmd.getWeight());
        kr.setSortOrder(cmd.getSortOrder());
        return kr;
    }
}

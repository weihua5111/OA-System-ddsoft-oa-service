package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.MaintPlanSaveDTO;
import org.flowengine.asset.application.dto.StatusDTO;
import org.flowengine.asset.application.vo.MaintPlanVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetMaintPlan;
import org.flowengine.asset.domain.model.query.MaintPlanQuery;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.AssetMaintPlanRepository;
import org.flowengine.asset.domain.service.MaintPlanPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 维保计划编排。为什么手动触发写事件流水而不是新建工单表：M2 表清单锁定 9 张，
 * 事件流水已能承载「某资产在某时刻被某计划触发」的不可变记录，工单引擎留到 M3。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class MaintPlanAppService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AssetMaintPlanRepository planRepository;
    private final AssetInfoRepository infoRepository;
    private final AssetLogWriter logWriter;
    private final M2EventWriter eventWriter;

    public PageResult<MaintPlanVO> page(AssetContext ctx, int pageNum, int pageSize, MaintPlanQuery query) {
        int size = checkPageSize(pageSize);
        PageResult<AssetMaintPlan> page = planRepository.selectPage(ctx.tenantId(), pageNum, size, query);
        return PageResult.of(page.getRows().stream().map(M2Assembler::maintPlan).toList(),
                page.getTotal(), pageNum, size);
    }

    public MaintPlanVO create(AssetContext ctx, MaintPlanSaveDTO dto) {
        requireText(dto.name(), "计划名称");
        String trigger = MaintPlanPolicy.assertTrigger(dto.triggerType());
        MaintPlanPolicy.assertInterval(dto.intervalValue(), dto.intervalUnit(), trigger);
        String basis = MaintPlanPolicy.assertBasis(dto.basis());
        String planNo = M2EventWriter.nextNo("MP");
        AssetMaintPlan plan = new AssetMaintPlan();
        plan.setTenantId(ctx.tenantId());
        plan.setPlanNo(planNo);
        fill(plan, dto);
        plan.setTriggerType(trigger);
        plan.setBasis(basis);
        plan.setStatus("ACTIVE");
        plan.setNextDue(dto.nextDue() != null ? M2Assembler.date(dto.nextDue())
                : MaintPlanPolicy.nextDue(LocalDate.now(), dto.intervalValue(), dto.intervalUnit(), trigger));
        plan.setCreateBy(ctx.userId());
        plan.setCreateTime(LocalDateTime.now());
        AssetMaintPlan saved = planRepository.save(plan);
        logWriter.audit(ctx, "fe_asset_maint_plan", saved.getId(), "ADD", Map.of(), fields(saved));
        return M2Assembler.maintPlan(saved);
    }

    public MaintPlanVO update(AssetContext ctx, String id, MaintPlanSaveDTO dto) {
        AssetMaintPlan plan = require(ctx, AssetIds.parse(id));
        String trigger = MaintPlanPolicy.assertTrigger(dto.triggerType());
        MaintPlanPolicy.assertInterval(dto.intervalValue(), dto.intervalUnit(), trigger);
        Map<String, Object> before = fields(plan);
        fill(plan, dto);
        plan.setTriggerType(trigger);
        plan.setBasis(MaintPlanPolicy.assertBasis(dto.basis()));
        if (dto.nextDue() != null) {
            plan.setNextDue(M2Assembler.date(dto.nextDue()));
        }
        if (dto.revision() != null) {
            plan.setRevision(dto.revision());
        }
        plan.setUpdateBy(ctx.userId());
        plan.setUpdateTime(LocalDateTime.now());
        AssetMaintPlan saved = planRepository.save(plan);
        logWriter.audit(ctx, "fe_asset_maint_plan", saved.getId(), "UPDATE", before, fields(saved));
        return M2Assembler.maintPlan(saved);
    }

    public MaintPlanVO status(AssetContext ctx, String id, StatusDTO dto) {
        AssetMaintPlan plan = require(ctx, AssetIds.parse(id));
        String status = MaintPlanPolicy.assertStatus(dto.status());
        Map<String, Object> before = fields(plan);
        plan.setStatus(status);
        plan.setUpdateBy(ctx.userId());
        plan.setUpdateTime(LocalDateTime.now());
        AssetMaintPlan saved = planRepository.save(plan);
        logWriter.audit(ctx, "fe_asset_maint_plan", saved.getId(), "STATUS", before, fields(saved));
        return M2Assembler.maintPlan(saved);
    }

    public Map<String, Object> trigger(AssetContext ctx, String id) {
        AssetMaintPlan plan = require(ctx, AssetIds.parse(id));
        if (!"ACTIVE".equals(plan.getStatus())) {
            throw new ServiceException("[ASSET_004] 仅启用中的维保计划可以触发");
        }
        Map<String, Object> before = fields(plan);
        List<String> workOrderNos = new ArrayList<>();
        for (Long assetId : assetIds(plan.getAssetIds())) {
            AssetInfo info = infoRepository.findById(assetId)
                    .orElseThrow(() -> new ServiceException("[ASSET_002] 维保计划引用的资产不存在"));
            if (!ctx.tenantId().equals(info.getTenantId())) {
                throw new ServiceException("[ASSET_002] 维保计划引用的资产不属于当前租户");
            }
            String remark = "维保计划触发：" + plan.getPlanNo() + " " + plan.getName()
                    + (plan.getSopCode() == null ? "" : " SOP=" + plan.getSopCode());
            workOrderNos.add(eventWriter.write(ctx, info, EventType.PM_TRIGGERED.code(), null,
                    plan.getNextDue() == null ? null : plan.getNextDue().toString(),
                    null, plan.getPlanNo(), remark));
        }
        plan.setLastDone(LocalDate.now());
        plan.setNextDue(MaintPlanPolicy.nextDue(LocalDate.now(), plan.getIntervalValue(),
                plan.getIntervalUnit(), plan.getTriggerType()));
        plan.setUpdateBy(ctx.userId());
        plan.setUpdateTime(LocalDateTime.now());
        AssetMaintPlan saved = planRepository.save(plan);
        logWriter.audit(ctx, "fe_asset_maint_plan", saved.getId(), "TRIGGER", before, fields(saved));
        Map<String, Object> result = new HashMap<>();
        result.put("planId", String.valueOf(saved.getId()));
        result.put("planNo", saved.getPlanNo());
        result.put("workOrderNos", workOrderNos);
        result.put("triggeredAt", LocalDateTime.now().toString());
        return result;
    }

    private void fill(AssetMaintPlan plan, MaintPlanSaveDTO dto) {
        plan.setName(dto.name());
        plan.setIntervalValue(dto.intervalValue());
        plan.setIntervalUnit(dto.intervalUnit());
        plan.setScopeText(dto.scopeText());
        plan.setAssetIds(dto.assetIds());
        plan.setLeadDays(dto.leadDays() == null ? 0 : dto.leadDays());
        plan.setAssigneeId(AssetIds.parseOptional(dto.assigneeId()));
        plan.setAssigneeName(dto.assigneeName());
        plan.setSopCode(dto.sopCode());
        plan.setSopVersion(dto.sopVersion());
        plan.setRemark(dto.remark());
    }

    private List<Long> assetIds(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<Long> ids = JsonUtils.parseArray(json, Long.class);
            return ids == null ? List.of() : ids;
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] assetIds 必须是 JSON 数组");
        }
    }

    private AssetMaintPlan require(AssetContext ctx, Long id) {
        AssetMaintPlan plan = planRepository.findById(ctx.tenantId(), id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 维保计划不存在或已删除"));
        if (!ctx.tenantId().equals(plan.getTenantId())) {
            throw new ServiceException("[ASSET_002] 维保计划不属于当前租户");
        }
        return plan;
    }

    private Map<String, Object> fields(AssetMaintPlan plan) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("planNo", plan.getPlanNo());
        fields.put("name", plan.getName());
        fields.put("triggerType", plan.getTriggerType());
        fields.put("intervalValue", plan.getIntervalValue());
        fields.put("basis", plan.getBasis());
        fields.put("status", plan.getStatus());
        return fields;
    }

    private void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] " + name + "不能为空");
        }
    }

    private int checkPageSize(int pageSize) {
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new ServiceException("[ASSET_001] pageSize 必须在 1~200 之间");
        }
        return pageSize;
    }
}

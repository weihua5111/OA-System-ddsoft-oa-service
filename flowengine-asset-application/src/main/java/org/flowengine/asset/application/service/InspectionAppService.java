package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F0OperationDTOs.AbnormalToWoDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.InspectionPlanDTO;
import org.flowengine.asset.application.dto.InspectionRecordSaveDTO;
import org.flowengine.asset.application.vo.InspectionPlanVO;
import org.flowengine.asset.application.vo.InspectionRecordVO;
import org.flowengine.asset.application.vo.InspectionTaskVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetInspectionPlan;
import org.flowengine.asset.domain.model.entity.AssetInspectionRecord;
import org.flowengine.asset.domain.model.entity.AssetInspectionTask;
import org.flowengine.asset.domain.model.query.InspectionRecordQuery;
import org.flowengine.asset.domain.model.query.InspectionTaskQuery;
import org.flowengine.asset.domain.model.repository.AssetInspectionPlanRepository;
import org.flowengine.asset.domain.model.repository.AssetInspectionRecordRepository;
import org.flowengine.asset.domain.model.repository.AssetInspectionTaskRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F0-4 点检执行编排。为什么「异常转工单」必须与执行记录同事务：
 * 工单号要回写记录并写事件流水，分成两次写会出现「工单建了但记录没关联」。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class InspectionAppService {

    private final AssetInspectionPlanRepository planRepository;
    private final AssetInspectionTaskRepository taskRepository;
    private final AssetInspectionRecordRepository recordRepository;
    private final AssetLogWriter logWriter;
    private final M2EventWriter eventWriter;

    // ---------- 计划 ----------
    public PageResult<InspectionPlanVO> planPage(AssetContext ctx, int pageNum, int pageSize,
                                                  org.flowengine.asset.domain.model.query.InspectionPlanQuery query) {
        return F0Page.map(planRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F0Assembler::inspectionPlan);
    }

    public InspectionPlanVO createPlan(AssetContext ctx, InspectionPlanDTO dto) {
        if (dto.name() == null || dto.name().isBlank()) {
            throw new ServiceException("[ASSET_001] 点检计划名称不能为空");
        }
        AssetInspectionPlan plan = new AssetInspectionPlan();
        plan.setTenantId(ctx.tenantId());
        plan.setPlanNo(M2EventWriter.nextNo("IP"));
        plan.setName(dto.name());
        plan.setAssetIds(dto.assetIds());
        plan.setCycleValue(dto.cycleValue());
        plan.setCycleUnit(dto.cycleUnit());
        plan.setAssigneeId(AssetIds.parseOptional(dto.assigneeId()));
        plan.setAssigneeName(dto.assigneeName());
        plan.setSopCode(dto.sopCode());
        plan.setSopVersion(dto.sopVersion());
        plan.setNextDue(parseDate(dto.nextDue()));
        plan.setStatus("ACTIVE");
        plan.setRemark(dto.remark());
        plan.setCreateBy(ctx.userId());
        plan.setCreateTime(LocalDateTime.now());
        AssetInspectionPlan saved = planRepository.save(plan);
        logWriter.audit(ctx, "fe_asset_inspection_plan", saved.getId(), "ADD", Map.of(), Map.of("name", saved.getName()));
        return F0Assembler.inspectionPlan(saved);
    }

    /** 由计划生成点检任务：按资产范围 JSON 拆成多条，逐条落库。 */
    public int generateTasks(AssetContext ctx, String planId) {
        AssetInspectionPlan plan = planRepository.findById(ctx.tenantId(), AssetIds.parse(planId))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 点检计划不存在"));
        List<Long> assetIds = parseIds(plan.getAssetIds());
        if (assetIds.isEmpty()) {
            throw new ServiceException("[ASSET_001] 计划未配置资产范围，无法生成任务");
        }
        int created = 0;
        for (Long assetId : assetIds) {
            AssetInspectionTask task = new AssetInspectionTask();
            task.setTenantId(ctx.tenantId());
            task.setTaskNo(M2EventWriter.nextNo("IT"));
            task.setPlanId(plan.getId());
            task.setPlanName(plan.getName());
            task.setAssetId(assetId);
            task.setAssigneeId(plan.getAssigneeId());
            task.setAssigneeName(plan.getAssigneeName());
            task.setDueDate(plan.getNextDue());
            task.setStatus(F0Policies.INSP_PENDING);
            task.setCreateBy(ctx.userId());
            task.setCreateTime(LocalDateTime.now());
            taskRepository.save(task);
            created++;
        }
        logWriter.audit(ctx, "fe_asset_inspection_plan", plan.getId(), "GEN_TASK", Map.of(),
                Map.of("created", created));
        return created;
    }

    public PageResult<InspectionTaskVO> taskPage(AssetContext ctx, int pageNum, int pageSize, InspectionTaskQuery query) {
        return F0Page.map(taskRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F0Assembler::inspectionTask);
    }

    /** 执行录入：定位、照片、读数与结果留痕；异常时同步把任务置为 ABNORMAL。 */
    public InspectionRecordVO record(AssetContext ctx, InspectionRecordSaveDTO dto) {
        F0Policies.assertInspectionResult(dto.result());
        AssetInspectionTask task = taskRepository.findById(ctx.tenantId(), AssetIds.parse(dto.taskId()))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 点检任务不存在"));
        Map<String, Object> before = Map.of("status", task.getStatus() == null ? "" : task.getStatus());
        AssetInspectionRecord rec = new AssetInspectionRecord();
        rec.setTenantId(ctx.tenantId());
        rec.setTaskId(task.getId());
        rec.setTaskNo(task.getTaskNo());
        rec.setAssetId(task.getAssetId());
        rec.setOperatorId(ctx.userId());
        rec.setOperatorName(String.valueOf(ctx.userId()));
        rec.setRecordTime(LocalDateTime.now());
        rec.setLatitude(dto.latitude());
        rec.setLongitude(dto.longitude());
        rec.setPhotoFileIds(dto.photoFileIds());
        rec.setReadings(dto.readings());
        rec.setResult(dto.result());
        rec.setAbnormalDesc(dto.abnormalDesc());
        rec.setRemark(dto.remark());
        rec.setCreateBy(ctx.userId());
        rec.setCreateTime(LocalDateTime.now());
        AssetInspectionRecord saved = recordRepository.save(rec);
        task.setStatus(F0Policies.INSP_ABNORMAL.equals(dto.result()) ? F0Policies.INSP_ABNORMAL : F0Policies.INSP_DONE);
        task.setUpdateBy(ctx.userId());
        task.setUpdateTime(LocalDateTime.now());
        taskRepository.save(task);
        logWriter.audit(ctx, "fe_asset_inspection_record", saved.getId(), "ADD", Map.of(),
                Map.of("taskNo", saved.getTaskNo(), "result", saved.getResult()));
        return F0Assembler.inspectionRecord(saved);
    }

    /**
     * 异常转工单：本系统工单以事件流水承载（与 M2 维保触发一致），
     * 把工单号回写记录并在资产事件流水中留痕，避免引入新工单表破坏基线。
     */
    public InspectionRecordVO abnormalToWo(AssetContext ctx, AbnormalToWoDTO dto) {
        AssetInspectionRecord rec = recordRepository.findById(ctx.tenantId(), AssetIds.parse(dto.recordId()))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 点检记录不存在"));
        F0Policies.assertCanConvertToWo(rec.getResult(), rec.getWorkOrderNo());
        String woNo = dto.woNo() == null || dto.woNo().isBlank() ? M2EventWriter.nextNo("WO") : dto.woNo();
        Map<String, Object> before = Map.of("workOrderNo", rec.getWorkOrderNo() == null ? "" : rec.getWorkOrderNo());
        rec.setWorkOrderNo(woNo);
        rec.setRemark(dto.remark());
        rec.setUpdateBy(ctx.userId());
        rec.setUpdateTime(LocalDateTime.now());
        AssetInspectionRecord saved = recordRepository.save(rec);
        if (rec.getAssetId() != null) {
            eventWriter.write(ctx, assetStub(rec),
                    EventType.INSPECTION_TO_WO.code(), null, woNo, null, woNo,
                    "点检异常转工单：" + rec.getAbnormalDesc());
        }
        logWriter.audit(ctx, "fe_asset_inspection_record", saved.getId(), "TO_WO", before,
                Map.of("workOrderNo", woNo));
        return F0Assembler.inspectionRecord(saved);
    }

    public PageResult<InspectionRecordVO> recordPage(AssetContext ctx, int pageNum, int pageSize, InspectionRecordQuery query) {
        return F0Page.map(recordRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F0Assembler::inspectionRecord);
    }

    private org.flowengine.asset.domain.model.entity.AssetInfo assetStub(AssetInspectionRecord rec) {
        org.flowengine.asset.domain.model.entity.AssetInfo info = new org.flowengine.asset.domain.model.entity.AssetInfo();
        info.setId(rec.getAssetId());
        info.setTenantId(rec.getTenantId());
        return info;
    }

    private List<Long> parseIds(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return org.flowengine.common.json.utils.JsonUtils.parseArray(json, Long.class);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 资产范围 JSON 格式错误");
        }
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 日期格式应为 YYYY-MM-DD：" + value);
        }
    }
}

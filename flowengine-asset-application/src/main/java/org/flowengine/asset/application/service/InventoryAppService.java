package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F0OperationDTOs.DiffConfirmDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.InventoryTaskDTO;
import org.flowengine.asset.application.vo.F0OperationVOs.Completion;
import org.flowengine.asset.application.vo.F0OperationVOs.DiffRow;
import org.flowengine.asset.application.vo.F0OperationVOs.InventoryListsVO;
import org.flowengine.asset.application.vo.F0OperationVOs.LocationRow;
import org.flowengine.asset.application.vo.InventoryTaskVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetInventoryTask;
import org.flowengine.asset.domain.model.query.InventoryTaskQuery;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.AssetInventoryTaskRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F0-8 盘点反写编排。为什么差异确认必须走建卡服务同款口径：位置/状态/责任人是台账关键字段，
 * 回写必须带审计与事件流水且在一个事务内，绝不允许「盘点改了但台账没变」。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class InventoryAppService {

    private final AssetInventoryTaskRepository taskRepository;
    private final AssetInfoRepository infoRepository;
    private final AssetLogWriter logWriter;
    private final M2EventWriter eventWriter;

    public PageResult<InventoryTaskVO> taskPage(AssetContext ctx, int pageNum, int pageSize, InventoryTaskQuery query) {
        return F0Page.map(taskRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F0Assembler::inventoryTask);
    }

    public InventoryTaskVO createTask(AssetContext ctx, InventoryTaskDTO dto) {
        AssetInventoryTask task = new AssetInventoryTask();
        task.setTenantId(ctx.tenantId());
        task.setTaskNo(dto.taskNo() == null || dto.taskNo().isBlank() ? M2EventWriter.nextNo("IV") : dto.taskNo());
        task.setPlanNo(dto.planNo());
        task.setPlanName(dto.planName());
        task.setOwnerId(AssetIds.parseOptional(dto.ownerId()));
        task.setOwnerName(dto.ownerName());
        task.setScopeText(dto.scopeText());
        task.setAssetIds(dto.assetIds());
        task.setMethod(dto.method());
        task.setDueDate(dto.dueDate() == null || dto.dueDate().isBlank() ? null : java.time.LocalDate.parse(dto.dueDate()));
        task.setStatus(F0Policies.INV_PENDING);
        task.setCheckCount(0);
        task.setDiffCount(0);
        task.setLocationAbnormalCount(0);
        task.setRemark(dto.remark());
        task.setCreateBy(ctx.userId());
        task.setCreateTime(LocalDateTime.now());
        AssetInventoryTask saved = taskRepository.save(task);
        logWriter.audit(ctx, "fe_asset_inventory_task", saved.getId(), "ADD", Map.of(),
                Map.of("taskNo", saved.getTaskNo(), "planNo", saved.getPlanNo()));
        return F0Assembler.inventoryTask(saved);
    }

    /**
     * 三类清单：完成比例、盘盈盘亏、位置异常。
     * 为什么差异/位置异常从资产实际值与任务范围比对得出：数据只有一份，清单是派生视图，
     * 避免维护一份会过期的差异快照。
     */
    public InventoryListsVO lists(AssetContext ctx, String taskId, int pageNum, int pageSize) {
        AssetInventoryTask task = require(ctx, taskId);
        List<Long> assetIds = parseIds(task.getAssetIds());
        List<AssetInfo> assets = infoRepository.findByIds(ctx.tenantId(), assetIds);
        InventoryListsVO vo = new InventoryListsVO();

        Completion completion = new Completion();
        completion.setTotal(assets.size());
        int checked = task.getCheckCount() == null ? 0 : task.getCheckCount();
        completion.setChecked(checked);
        completion.setRatio(assets.isEmpty() ? BigDecimal.ZERO
                : BigDecimal.valueOf(checked).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(assets.size()), 2, RoundingMode.HALF_UP));
        vo.setCompletion(completion);

        // 盘盈盘亏/位置异常：以盘点发现的差异记录为准（由差异确认接口写入任务统计），
        // 明细从任务备注中的差异JSON解析，无则空列表。
        List<DiffRow> diffs = new ArrayList<>();
        List<LocationRow> locationRows = new ArrayList<>();
        List<DiffRecord> records = parseDiffRecords(task.getDiffDetail());
        for (DiffRecord record : records) {
            AssetInfo info = assets.stream().filter(a -> a.getId() != null && a.getId().equals(record.assetId)).findFirst().orElse(null);
            String assetNo = info == null ? "" : info.getAssetNo();
            String assetName = info == null ? "" : info.getAssetName();
            if (F0Policies.DIFF_LOCATION.equals(record.diffType)) {
                LocationRow row = new LocationRow();
                row.setAssetId(String.valueOf(record.assetId));
                row.setAssetNo(assetNo);
                row.setAssetName(assetName);
                row.setPlanLocation(record.planLocation);
                row.setActualLocation(record.actualLocation);
                locationRows.add(row);
            } else {
                DiffRow row = new DiffRow();
                row.setAssetId(String.valueOf(record.assetId));
                row.setAssetNo(assetNo);
                row.setAssetName(assetName);
                row.setDiffType(record.diffType);
                diffs.add(row);
            }
        }
        vo.setDifferences(diffs);
        vo.setLocationAbnormal(locationRows);
        return vo;
    }

    /** 差异确认回写台账：更新位置/状态/责任人并写审计与事件，全程事务。 */
    public InventoryTaskVO diffConfirm(AssetContext ctx, DiffConfirmDTO dto) {
        AssetInventoryTask task = require(ctx, dto.taskId());
        F0Policies.assertDiffType(dto.diffType());
        Long assetId = AssetIds.parse(dto.assetId());
        AssetInfo info = infoRepository.findById(assetId)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 资产不存在"));
        if (!ctx.tenantId().equals(info.getTenantId())) {
            throw new ServiceException("[ASSET_002] 资产不属于当前租户");
        }
        Map<String, Object> before = new HashMap<>();
        before.put("locationId", info.getLocationId() == null ? "" : String.valueOf(info.getLocationId()));
        before.put("status", info.getStatus() == null ? "" : info.getStatus());
        before.put("ownerUserId", info.getOwnerUserId() == null ? "" : String.valueOf(info.getOwnerUserId()));

        if (dto.toLocationId() != null && !dto.toLocationId().isBlank()) {
            info.setLocationId(AssetIds.parse(dto.toLocationId()));
        }
        if (dto.toStatus() != null && !dto.toStatus().isBlank()) {
            info.setStatus(dto.toStatus());
        }
        if (dto.toOwnerUserId() != null && !dto.toOwnerUserId().isBlank()) {
            Long owner = AssetIds.parse(dto.toOwnerUserId());
            info.setOwnerUserId(owner);
            info.setUserId(owner);
        }
        info.setUpdateBy(ctx.userId());
        info.setUpdateTime(LocalDateTime.now());
        AssetInfo saved = infoRepository.save(info);

        Map<String, Object> after = new HashMap<>();
        after.put("locationId", saved.getLocationId() == null ? "" : String.valueOf(saved.getLocationId()));
        after.put("status", saved.getStatus() == null ? "" : saved.getStatus());
        after.put("ownerUserId", saved.getOwnerUserId() == null ? "" : String.valueOf(saved.getOwnerUserId()));
        logWriter.audit(ctx, "fe_asset_info", saved.getId(), "INVENTORY_WRITEBACK", before, after);
        eventWriter.write(ctx, saved, EventType.INVENTORY_WRITEBACK.code(),
                before.toString(), after.toString(), null, task.getTaskNo(),
                "盘点差异回写：" + dto.diffType() + (dto.remark() == null ? "" : "；" + dto.remark()));

        // 更新任务统计并持久化差异明细（复用 remark 承载差异JSON，避免新增第 25 张表）
        task.setCheckCount((task.getCheckCount() == null ? 0 : task.getCheckCount()) + 1);
        if (!F0Policies.DIFF_LOCATION.equals(dto.diffType())) {
            task.setDiffCount((task.getDiffCount() == null ? 0 : task.getDiffCount()) + 1);
        } else {
            task.setLocationAbnormalCount((task.getLocationAbnormalCount() == null ? 0 : task.getLocationAbnormalCount()) + 1);
        }
        List<DiffRecord> records = parseDiffRecords(task.getDiffDetail());
        records.add(new DiffRecord(assetId, dto.diffType(),
                String.valueOf(before.get("locationId")), String.valueOf(after.get("locationId"))));
        task.setDiffDetail(JsonUtils.toJsonString(records));
        task.setStatus(F0Policies.INV_DONE);
        task.setUpdateBy(ctx.userId());
        task.setUpdateTime(LocalDateTime.now());
        AssetInventoryTask savedTask = taskRepository.save(task);
        logWriter.audit(ctx, "fe_asset_inventory_task", savedTask.getId(), "DIFF_CONFIRM", Map.of(),
                Map.of("assetId", String.valueOf(assetId), "diffType", dto.diffType()));
        return F0Assembler.inventoryTask(savedTask);
    }

    // ---------- 内部 ----------
    private AssetInventoryTask require(AssetContext ctx, String id) {
        return taskRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 盘点任务不存在"));
    }

    private List<Long> parseIds(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return JsonUtils.parseArray(json, Long.class);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 资产范围 JSON 格式错误");
        }
    }

    private List<DiffRecord> parseDiffRecords(String json) {
        if (json == null || !json.trim().startsWith("[")) {
            return new ArrayList<>();
        }
        try {
            List<DiffRecord> list = JsonUtils.parseArray(json, DiffRecord.class);
            return list == null ? new ArrayList<>() : new ArrayList<>(list);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** 差异明细载体；用普通类而非 record 便于 Jackson 反序列化。 */
    public static class DiffRecord {
        private Long assetId;
        private String diffType;
        private String planLocation;
        private String actualLocation;

        public DiffRecord() {
        }

        public DiffRecord(Long assetId, String diffType, String planLocation, String actualLocation) {
            this.assetId = assetId;
            this.diffType = diffType;
            this.planLocation = planLocation;
            this.actualLocation = actualLocation;
        }

        public Long getAssetId() { return assetId; }
        public void setAssetId(Long assetId) { this.assetId = assetId; }
        public String getDiffType() { return diffType; }
        public void setDiffType(String diffType) { this.diffType = diffType; }
        public String getPlanLocation() { return planLocation; }
        public void setPlanLocation(String planLocation) { this.planLocation = planLocation; }
        public String getActualLocation() { return actualLocation; }
        public void setActualLocation(String actualLocation) { this.actualLocation = actualLocation; }
    }
}

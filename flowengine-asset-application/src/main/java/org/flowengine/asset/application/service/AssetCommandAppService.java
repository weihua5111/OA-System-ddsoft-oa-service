package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.AssetInfoEditDTO;
import org.flowengine.asset.application.vo.AssetDetailVO;
import org.flowengine.asset.application.vo.BatchResultVO;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.service.AssetEditPolicy;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 台账写入编排。20261219-chenweihua：请求体按 Map 接，先逐字段白名单校验，
 * 避免 Jackson 默认忽略未知字段把关键字段修改请求悄悄吞掉。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class AssetCommandAppService {

    private final AssetInfoRepository infoRepository;
    private final AssetAccessGuard accessGuard;
    private final AssetLogWriter logWriter;
    private final AssetQueryAppService queryAppService;

    public AssetDetailVO edit(AssetContext ctx, String id, Map<String, Object> body) {
        AssetInfoEditDTO dto = validate(body);
        AssetInfo info = accessGuard.require(ctx, AssetIds.parse(id));
        if (dto.revision() == null || !dto.revision().equals(info.getRevision())) {
            throw new ServiceException("[ASSET_005] 数据已被他人修改，请刷新后重试");
        }
        Map<String, Object> before = fields(info);
        apply(info, dto);
        info.setRevision(dto.revision());
        info.setUpdateBy(ctx.userId());
        info.setUpdateTime(LocalDateTime.now());
        AssetInfo saved = infoRepository.save(info);
        logWriter.audit(ctx, "fe_asset_info", saved.getId(), "EDIT", before, fields(saved));
        logWriter.event(ctx, saved, EventType.EDITED.code(), before.toString(), fields(saved).toString(), null);
        return queryAppService.detail(ctx, String.valueOf(saved.getId()));
    }

    /**
     * 由资产负责人/保管人更新状态、使用状态、存放位置与备注（AI 能力 asset.info.update 的领域写入口）。
     * <p>
     * 语义对齐能力原 SQL：空串不覆盖原值；授权条件为负责人、保管人或创建人；
     * 与 {@link #edit(AssetContext, String, Map)} 的区别是这几类字段不在 AssetEditPolicy
     * 可编辑白名单内，且不要求调用方传 revision（走仓储乐观锁的当前版本）。
     *
     * @return 更新后的资产实体
     */
    public AssetInfo updateOwnedInfo(String tenantId, Long userId, Long id, String status, String useStatus,
                                     String locationPath, String remark) {
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId,
                "AssetCommandAppService.updateOwnedInfo");
        if (userId == null) {
            throw new ServiceException("[ASSET_001] 缺少当前员工身份");
        }
        if (id == null) {
            throw new ServiceException("[ASSET_001] 资产ID不能为空");
        }
        String newStatus = bounded(status, 64, "status");
        String newUseStatus = bounded(useStatus, 64, "useStatus");
        String newLocation = bounded(locationPath, 300, "locationPath");
        String newRemark = bounded(remark, 1000, "remark");
        AssetContext ctx = AssetContext.of(tenant, userId, false);
        AssetInfo info = accessGuard.require(ctx, id);
        String uidText = String.valueOf(userId);
        boolean allowed = Objects.equals(info.getOwnerUserId(), userId)
                || Objects.equals(info.getKeeperUserId(), userId)
                || (info.getCreateBy() != null && uidText.equals(String.valueOf(info.getCreateBy())));
        if (!allowed) {
            throw new ServiceException("[ASSET_002] 资产不存在或仅负责人/保管人可更新：" + id);
        }
        Map<String, Object> before = ownedFields(info);
        if (!newStatus.isEmpty()) {
            info.setStatus(newStatus);
        }
        if (!newUseStatus.isEmpty()) {
            info.setUseStatus(newUseStatus);
        }
        if (!newLocation.isEmpty()) {
            info.setLocationPath(newLocation);
        }
        if (!newRemark.isEmpty()) {
            info.setRemark(newRemark);
        }
        info.setUpdateBy(userId);
        info.setUpdateTime(LocalDateTime.now());
        AssetInfo saved = infoRepository.save(info);
        logWriter.audit(ctx, "fe_asset_info", saved.getId(), "EDIT", before, ownedFields(saved));
        logWriter.event(ctx, saved, EventType.EDITED.code(), before.toString(),
                ownedFields(saved).toString(), null);
        return saved;
    }

    private static String bounded(String value, int max, String field) {
        String text = value == null ? "" : value.trim();
        if (text.length() > max) {
            throw new ServiceException("[ASSET_001] " + field + " 长度不能超过 " + max);
        }
        return text;
    }

    private static Map<String, Object> ownedFields(AssetInfo info) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("status", info.getStatus());
        fields.put("useStatus", info.getUseStatus());
        fields.put("locationPath", info.getLocationPath());
        fields.put("remark", info.getRemark());
        return fields;
    }

    public BatchResultVO batchUpdate(AssetContext ctx, List<String> ids, Map<String, Object> patch) {
        AssetInfoEditDTO dto = validate(patch);
        if (ids == null) {
            throw new ServiceException("[ASSET_001] 资产 ID 列表不能为空");
        }
        AssetEditPolicy.assertBatchSize(ids.size());
        int success = 0;
        List<Map<String, String>> failed = new ArrayList<>();
        for (String id : ids) {
            try {
                edit(ctx, id, patch);
                success++;
            } catch (ServiceException e) {
                Map<String, String> item = new LinkedHashMap<>();
                item.put("assetId", id);
                item.put("reason", e.getMessage());
                failed.add(item);
            }
        }
        BatchResultVO result = new BatchResultVO();
        result.setSuccessCount(success);
        result.setFailedCount(failed.size());
        result.setFailedItems(failed);
        return result;
    }

    private AssetInfoEditDTO validate(Map<String, Object> body) {
        if (body == null || body.isEmpty()) {
            throw new ServiceException("[ASSET_001] 请求体不能为空");
        }
        AssetEditPolicy.assertNoCriticalField(body.keySet());
        for (String key : body.keySet()) {
            if (!AssetEditPolicy.editableFieldNames().contains(key)) {
                throw new ServiceException("[ASSET_001] 不允许修改的字段：" + key);
            }
        }
        if (!body.containsKey("revision") || body.get("revision") == null) {
            throw new ServiceException("[ASSET_001] revision 必填，乐观锁不能省略");
        }
        AssetInfoEditDTO dto = JsonUtils.parseObject(JsonUtils.toJsonString(body), AssetInfoEditDTO.class);
        if (dto == null) {
            throw new ServiceException("[ASSET_001] 请求体解析失败");
        }
        return dto;
    }

    private void apply(AssetInfo info, AssetInfoEditDTO dto) {
        if (dto.assetName() != null) {
            info.setAssetName(dto.assetName());
        }
        if (dto.serialNo() != null) {
            info.setSerialNo(dto.serialNo());
        }
        if (dto.rfidNo() != null) {
            info.setRfidNo(dto.rfidNo());
        }
        if (dto.externalSystem() != null) {
            info.setExternalSystem(dto.externalSystem());
        }
        if (dto.externalNo() != null) {
            info.setExternalNo(dto.externalNo());
        }
        if (dto.brandId() != null) {
            info.setBrandId(AssetIds.parse(dto.brandId()));
        }
        if (dto.model() != null) {
            info.setModel(dto.model());
        }
        if (dto.unit() != null) {
            info.setUnit(dto.unit());
        }
        if (dto.extJson() != null) {
            info.setExtJson(dto.extJson());
        }
        if (dto.remark() != null) {
            info.setRemark(dto.remark());
        }
        if (dto.warrantyTerms() != null) {
            info.setWarrantyTerms(dto.warrantyTerms());
        }
        if (dto.meterValue() != null) {
            info.setMeterValue(dto.meterValueAmount());
        }
        if (dto.meterUnit() != null) {
            info.setMeterUnit(dto.meterUnit());
        }
        if (dto.mainImageFileId() != null) {
            info.setMainImageFileId(dto.mainImageFileIdValue());
        }
    }

    private Map<String, Object> fields(AssetInfo info) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("assetName", info.getAssetName());
        fields.put("serialNo", info.getSerialNo());
        fields.put("rfidNo", info.getRfidNo());
        fields.put("model", info.getModel());
        fields.put("unit", info.getUnit());
        fields.put("extJson", info.getExtJson());
        fields.put("remark", info.getRemark());
        fields.put("warrantyTerms", info.getWarrantyTerms());
        fields.put("meterValue", info.getMeterValue());
        fields.put("meterUnit", info.getMeterUnit());
        fields.put("revision", info.getRevision());
        return fields;
    }
}

package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.BomItemDTO;
import org.flowengine.asset.application.dto.BomSaveDTO;
import org.flowengine.asset.application.vo.BomItemVO;
import org.flowengine.asset.application.vo.BomVO;
import org.flowengine.asset.domain.model.entity.AssetBom;
import org.flowengine.asset.domain.model.entity.AssetBomItem;
import org.flowengine.asset.domain.model.repository.AssetBomRepository;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.service.BomPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * BOM 版本编排。为什么发布要在一个事务：同一资产只能有一个 PUBLISHED 版本，
 * 旧版本置 OBSOLETE 与新版本置 PUBLISHED 必须原子完成，否则会出现双生效版本。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class BomAppService {

    private final AssetBomRepository bomRepository;
    private final AssetInfoRepository infoRepository;
    private final AssetLogWriter logWriter;

    public List<BomVO> listByAsset(AssetContext ctx, String assetId) {
        Long id = AssetIds.parse(assetId);
        requireAsset(ctx, id);
        return bomRepository.findByAssetId(ctx.tenantId(), id).stream()
                .map(bom -> M2Assembler.bom(bom, items(ctx, bom))).toList();
    }

    public BomVO detail(AssetContext ctx, String id) {
        AssetBom bom = require(ctx, AssetIds.parse(id));
        return M2Assembler.bom(bom, items(ctx, bom));
    }

    public BomVO create(AssetContext ctx, String assetId, BomSaveDTO dto) {
        Long id = AssetIds.parse(assetId);
        requireAsset(ctx, id);
        Integer latest = bomRepository.findLatest(ctx.tenantId(), id)
                .map(AssetBom::getRevisionNo).orElse(0);
        AssetBom bom = new AssetBom();
        bom.setTenantId(ctx.tenantId());
        bom.setAssetId(id);
        bom.setAssetNo(assetNo(ctx, id));
        bom.setRevisionNo(latest == 0 ? 1 : BomPolicy.nextRevisionNo(latest));
        bom.setStatus(BomPolicy.DRAFT);
        bom.setChangeReason(dto.changeReason());
        bom.setEffectiveDate(M2Assembler.date(dto.effectiveDate()));
        bom.setCreateBy(ctx.userId());
        bom.setCreateTime(LocalDateTime.now());
        AssetBom saved = bomRepository.save(bom);
        replaceItems(ctx, saved.getId(), dto.items());
        logWriter.audit(ctx, "fe_asset_bom", saved.getId(), "ADD", Map.of(), fields(saved));
        return M2Assembler.bom(saved, items(ctx, saved));
    }

    public BomVO publish(AssetContext ctx, String id) {
        AssetBom bom = require(ctx, AssetIds.parse(id));
        BomPolicy.assertPublishable(bom.getStatus());
        Map<String, Object> before = fields(bom);
        for (AssetBom old : bomRepository.findByAssetId(ctx.tenantId(), bom.getAssetId())) {
            if (!old.getId().equals(bom.getId()) && BomPolicy.PUBLISHED.equals(old.getStatus())) {
                Map<String, Object> oldBefore = fields(old);
                old.setStatus(BomPolicy.OBSOLETE);
                old.setUpdateBy(ctx.userId());
                old.setUpdateTime(LocalDateTime.now());
                AssetBom obsolete = bomRepository.save(old);
                logWriter.audit(ctx, "fe_asset_bom", obsolete.getId(), "OBSOLETE", oldBefore, fields(obsolete));
            }
        }
        bom.setStatus(BomPolicy.PUBLISHED);
        bom.setUpdateBy(ctx.userId());
        bom.setUpdateTime(LocalDateTime.now());
        AssetBom saved = bomRepository.save(bom);
        logWriter.audit(ctx, "fe_asset_bom", saved.getId(), "PUBLISH", before, fields(saved));
        return M2Assembler.bom(saved, items(ctx, saved));
    }

    public BomVO update(AssetContext ctx, String id, BomSaveDTO dto) {
        AssetBom bom = require(ctx, AssetIds.parse(id));
        BomPolicy.assertEditable(bom.getStatus());
        Map<String, Object> before = fields(bom);
        bom.setChangeReason(dto.changeReason());
        bom.setEffectiveDate(M2Assembler.date(dto.effectiveDate()));
        bom.setUpdateBy(ctx.userId());
        bom.setUpdateTime(LocalDateTime.now());
        AssetBom saved = bomRepository.save(bom);
        replaceItems(ctx, saved.getId(), dto.items());
        logWriter.audit(ctx, "fe_asset_bom", saved.getId(), "UPDATE", before, fields(saved));
        return M2Assembler.bom(saved, items(ctx, saved));
    }

    public void remove(AssetContext ctx, String id) {
        AssetBom bom = require(ctx, AssetIds.parse(id));
        BomPolicy.assertEditable(bom.getStatus());
        bomRepository.logicalDeleteItems(ctx.tenantId(), bom.getId());
        bomRepository.logicalDeleteById(ctx.tenantId(), bom.getId());
        logWriter.audit(ctx, "fe_asset_bom", bom.getId(), "REMOVE", fields(bom), Map.of());
    }

    private void replaceItems(AssetContext ctx, Long bomId, List<BomItemDTO> items) {
        if (items == null) {
            return;
        }
        bomRepository.logicalDeleteItems(ctx.tenantId(), bomId);
        for (BomItemDTO item : items) {
            AssetBomItem row = new AssetBomItem();
            row.setTenantId(ctx.tenantId());
            row.setBomId(bomId);
            row.setAssetId(bomId == null ? null : assetIdOf(ctx, bomId));
            row.setLevel(item.level() == null ? 0 : item.level());
            row.setPartNo(item.partNo());
            row.setPartName(item.partName());
            row.setQtyPerParent(item.qtyPerParent() == null ? 1 : item.qtyPerParent());
            row.setUnit(item.unit());
            row.setMakeBuy(item.makeBuy());
            row.setIsCritical(item.isCritical() == null ? "0" : item.isCritical());
            row.setCriticality(item.criticality());
            row.setSupplier(item.supplier());
            row.setLeadTimeDays(item.leadTimeDays());
            row.setSubstitute(item.substitute());
            row.setRemark(item.remark());
            row.setSortOrder(item.sortOrder() == null ? 0 : item.sortOrder());
            row.setCreateBy(ctx.userId());
            row.setCreateTime(LocalDateTime.now());
            bomRepository.saveItem(row);
        }
    }

    /** BOM 明细的 asset_id 从所属 BOM 取，前端无需重复传，避免父子不一致 */
    private Long assetIdOf(AssetContext ctx, Long bomId) {
        return bomRepository.findById(ctx.tenantId(), bomId)
                .map(AssetBom::getAssetId)
                .orElseThrow(() -> new ServiceException("[ASSET_007] BOM 不存在"));
    }

    private String assetNo(AssetContext ctx, Long assetId) {
        return infoRepository.findById(assetId).map(info -> info.getAssetNo()).orElse(null);
    }

    private void requireAsset(AssetContext ctx, Long assetId) {
        var info = infoRepository.findById(assetId)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 资产不存在或已删除"));
        if (!ctx.tenantId().equals(info.getTenantId())) {
            throw new ServiceException("[ASSET_002] 资产不属于当前租户");
        }
    }

    private AssetBom require(AssetContext ctx, Long id) {
        AssetBom bom = bomRepository.findById(ctx.tenantId(), id)
                .orElseThrow(() -> new ServiceException("[ASSET_007] BOM 不存在或已删除"));
        if (!ctx.tenantId().equals(bom.getTenantId())) {
            throw new ServiceException("[ASSET_007] BOM 不属于当前租户");
        }
        return bom;
    }

    private List<BomItemVO> items(AssetContext ctx, AssetBom bom) {
        return bomRepository.findItems(ctx.tenantId(), bom.getId()).stream()
                .map(M2Assembler::bomItem).toList();
    }

    private Map<String, Object> fields(AssetBom bom) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("assetId", bom.getAssetId());
        fields.put("revisionNo", bom.getRevisionNo());
        fields.put("status", bom.getStatus());
        fields.put("changeReason", bom.getChangeReason());
        return fields;
    }
}

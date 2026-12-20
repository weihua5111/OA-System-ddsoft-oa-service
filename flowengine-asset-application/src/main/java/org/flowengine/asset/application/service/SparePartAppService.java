package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.SparePartSaveDTO;
import org.flowengine.asset.application.vo.SparePartVO;
import org.flowengine.asset.application.vo.SpareTxnVO;
import org.flowengine.asset.domain.model.entity.AssetSparePart;
import org.flowengine.asset.domain.model.query.SparePartQuery;
import org.flowengine.asset.domain.model.repository.AssetSparePartRepository;
import org.flowengine.asset.domain.model.repository.AssetSpareTxnRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 备件主数据编排。为什么入参不含 on_hand/reserved：库存只能由入库过账与出库流水驱动，
 * 开放编辑会让盘点数与流水对不上。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class SparePartAppService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AssetSparePartRepository partRepository;
    private final AssetSpareTxnRepository txnRepository;
    private final AssetLogWriter logWriter;

    public PageResult<SparePartVO> page(AssetContext ctx, int pageNum, int pageSize, SparePartQuery query) {
        int size = checkPageSize(pageSize);
        PageResult<AssetSparePart> page = partRepository.selectPage(ctx.tenantId(), pageNum, size, query);
        return PageResult.of(page.getRows().stream().map(M2Assembler::sparePart).toList(),
                page.getTotal(), pageNum, size);
    }

    public SparePartVO create(AssetContext ctx, SparePartSaveDTO dto) {
        requireText(dto.partCode(), "备件编码");
        requireText(dto.partName(), "备件名称");
        if (partRepository.findByPartCode(ctx.tenantId(), dto.partCode()).isPresent()) {
            throw new ServiceException("[ASSET_009] 备件编码已存在：" + dto.partCode());
        }
        AssetSparePart part = new AssetSparePart();
        part.setTenantId(ctx.tenantId());
        fill(part, dto);
        part.setOnHand(0);
        part.setReserved(0);
        part.setCreateBy(ctx.userId());
        part.setCreateTime(LocalDateTime.now());
        AssetSparePart saved = partRepository.save(part);
        logWriter.audit(ctx, "fe_asset_spare_part", saved.getId(), "ADD", Map.of(), fields(saved));
        return M2Assembler.sparePart(saved);
    }

    public SparePartVO update(AssetContext ctx, String id, SparePartSaveDTO dto) {
        AssetSparePart part = require(ctx, AssetIds.parse(id));
        Map<String, Object> before = fields(part);
        fill(part, dto);
        if (dto.revision() != null) {
            part.setRevision(dto.revision());
        }
        part.setUpdateBy(ctx.userId());
        part.setUpdateTime(LocalDateTime.now());
        AssetSparePart saved = partRepository.save(part);
        logWriter.audit(ctx, "fe_asset_spare_part", saved.getId(), "UPDATE", before, fields(saved));
        return M2Assembler.sparePart(saved);
    }

    public List<SpareTxnVO> txns(AssetContext ctx, String id) {
        AssetSparePart part = require(ctx, AssetIds.parse(id));
        return txnRepository.findRecent(ctx.tenantId(), part.getPartCode(), 200).stream()
                .map(M2Assembler::spareTxn).toList();
    }

    private void fill(AssetSparePart part, SparePartSaveDTO dto) {
        part.setPartCode(dto.partCode());
        part.setPartName(dto.partName());
        part.setSpec(dto.spec());
        part.setUnit(dto.unit());
        part.setCategory(dto.category());
        part.setAbc(dto.abc());
        part.setIsCritical(dto.isCritical() == null ? "0" : dto.isCritical());
        part.setPrice(dto.price());
        part.setLeadTimeDays(dto.leadTimeDays());
        part.setSafetyStock(dto.safetyStock());
        part.setReorderPoint(dto.reorderPoint());
        part.setLocation(dto.location());
    }

    private AssetSparePart require(AssetContext ctx, Long id) {
        AssetSparePart part = partRepository.findById(ctx.tenantId(), id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 备件不存在或已删除"));
        if (!ctx.tenantId().equals(part.getTenantId())) {
            throw new ServiceException("[ASSET_002] 备件不属于当前租户");
        }
        return part;
    }

    private Map<String, Object> fields(AssetSparePart part) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("partCode", part.getPartCode());
        fields.put("partName", part.getPartName());
        fields.put("category", part.getCategory());
        fields.put("abc", part.getAbc());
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

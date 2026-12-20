package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.StatusDTO;
import org.flowengine.asset.application.dto.SupplierSaveDTO;
import org.flowengine.asset.application.vo.SupplierVO;
import org.flowengine.asset.domain.enums.SupplierType;
import org.flowengine.asset.domain.model.entity.Supplier;
import org.flowengine.asset.domain.model.query.SupplierQuery;
import org.flowengine.asset.domain.model.repository.SupplierRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class SupplierAppService {

    private static final int MAX_PAGE_SIZE = 200;

    private final SupplierRepository repository;
    private final AssetLogWriter logWriter;

    public PageResult<SupplierVO> page(AssetContext ctx, int pageNum, int pageSize, SupplierQuery query) {
        return mapPage(ctx, pageNum, checkPageSize(pageSize), query);
    }

    public SupplierVO add(AssetContext ctx, SupplierSaveDTO dto) {
        requireText(dto.supplierCode(), "供应商编码");
        requireText(dto.supplierName(), "供应商名称");
        SupplierType type = dto.supplierType() == null || dto.supplierType().isBlank()
                ? null : parseType(dto.supplierType());
        Supplier supplier = new Supplier();
        supplier.setTenantId(ctx.tenantId());
        supplier.setSupplierCode(dto.supplierCode());
        supplier.setSupplierName(dto.supplierName());
        supplier.setCreditCode(dto.creditCode());
        supplier.setSupplierType(type == null ? "service" : type.code());
        supplier.setContactName(dto.contactName());
        supplier.setContactPhone(dto.contactPhone());
        supplier.setContactEmail(dto.contactEmail());
        supplier.setIsMaintProvider(dto.isMaintProvider() == null ? "0" : dto.isMaintProvider());
        supplier.setServiceLevel(dto.serviceLevel());
        supplier.setBankAccount(dto.bankAccount());
        supplier.setStatus("0");
        supplier.setRemark(dto.remark());
        supplier.setCreateBy(ctx.userId());
        supplier.setCreateTime(LocalDateTime.now());
        Supplier saved = repository.save(supplier);
        logWriter.audit(ctx, "fe_asset_supplier", saved.getId(), "ADD", Map.of(), fields(saved));
        return MasterDataAssembler.supplier(saved, ctx.sensitive());
    }

    public SupplierVO update(AssetContext ctx, String id, SupplierSaveDTO dto) {
        Supplier supplier = require(AssetIds.parse(id));
        if (dto.supplierCode() != null && !dto.supplierCode().equals(supplier.getSupplierCode())) {
            throw new ServiceException("[ASSET_008] 供应商编码创建后不可修改");
        }
        Map<String, Object> before = fields(supplier);
        supplier.setSupplierName(dto.supplierName());
        supplier.setCreditCode(dto.creditCode());
        if (dto.supplierType() != null && !dto.supplierType().isBlank()) {
            supplier.setSupplierType(parseType(dto.supplierType()).code());
        }
        supplier.setContactName(dto.contactName());
        supplier.setContactPhone(dto.contactPhone());
        supplier.setContactEmail(dto.contactEmail());
        supplier.setIsMaintProvider(dto.isMaintProvider() == null ? supplier.getIsMaintProvider() : dto.isMaintProvider());
        supplier.setServiceLevel(dto.serviceLevel());
        supplier.setBankAccount(dto.bankAccount());
        supplier.setRemark(dto.remark());
        supplier.setRevision(dto.revision());
        supplier.setUpdateBy(ctx.userId());
        supplier.setUpdateTime(LocalDateTime.now());
        Supplier saved = repository.save(supplier);
        logWriter.audit(ctx, "fe_asset_supplier", saved.getId(), "UPDATE", before, fields(saved));
        return MasterDataAssembler.supplier(saved, ctx.sensitive());
    }

    public SupplierVO status(AssetContext ctx, String id, StatusDTO dto) {
        Supplier supplier = require(AssetIds.parse(id));
        String status = dto.status();
        if (!"0".equals(status) && !"1".equals(status)) {
            throw new ServiceException("[ASSET_001] 状态只能是 0（正常）或 1（停用）");
        }
        Map<String, Object> before = fields(supplier);
        supplier.setStatus(status);
        supplier.setUpdateBy(ctx.userId());
        supplier.setUpdateTime(LocalDateTime.now());
        Supplier saved = repository.save(supplier);
        logWriter.audit(ctx, "fe_asset_supplier", saved.getId(), "STATUS", before, fields(saved));
        return MasterDataAssembler.supplier(saved, ctx.sensitive());
    }

    private PageResult<SupplierVO> mapPage(AssetContext ctx, int pageNum, int pageSize, SupplierQuery query) {
        PageResult<Supplier> page = repository.selectPage(ctx.tenantId(), pageNum, pageSize, query);
        return PageResult.of(page.getRows().stream()
                .map(s -> MasterDataAssembler.supplier(s, ctx.sensitive())).toList(),
                page.getTotal(), pageNum, pageSize);
    }

    private int checkPageSize(int pageSize) {
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new ServiceException("[ASSET_001] pageSize 必须在 1~200 之间");
        }
        return pageSize;
    }

    private Supplier require(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 供应商不存在或已删除"));
    }

    private SupplierType parseType(String value) {
        try {
            return SupplierType.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ServiceException("[ASSET_001] 供应商类型非法");
        }
    }

    private void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] " + name + "不能为空");
        }
    }

    private Map<String, Object> fields(Supplier supplier) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("supplierCode", supplier.getSupplierCode());
        fields.put("supplierName", supplier.getSupplierName());
        fields.put("supplierType", supplier.getSupplierType());
        fields.put("status", supplier.getStatus());
        return fields;
    }
}

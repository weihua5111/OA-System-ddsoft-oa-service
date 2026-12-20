package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.StockInItemDTO;
import org.flowengine.asset.application.dto.StockInSaveDTO;
import org.flowengine.asset.application.vo.StockInItemVO;
import org.flowengine.asset.application.vo.StockInVO;
import org.flowengine.asset.domain.model.entity.AssetSparePart;
import org.flowengine.asset.domain.model.entity.AssetSpareTxn;
import org.flowengine.asset.domain.model.entity.AssetStockIn;
import org.flowengine.asset.domain.model.entity.AssetStockInItem;
import org.flowengine.asset.domain.model.query.StockInQuery;
import org.flowengine.asset.domain.model.repository.AssetSparePartRepository;
import org.flowengine.asset.domain.model.repository.AssetSpareTxnRepository;
import org.flowengine.asset.domain.model.repository.AssetStockInRepository;
import org.flowengine.asset.domain.service.StockInPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 采购入库编排。为什么过账必须在一个事务：库存数量与流水是一对一的会计恒等式，
 * 分开提交会出现「库存加了但流水丢了」或相反，盘点与追溯都会失真。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class StockInAppService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AssetStockInRepository stockInRepository;
    private final AssetSparePartRepository partRepository;
    private final AssetSpareTxnRepository txnRepository;
    private final AssetLogWriter logWriter;

    public PageResult<StockInVO> page(AssetContext ctx, int pageNum, int pageSize, StockInQuery query) {
        int size = checkPageSize(pageSize);
        PageResult<AssetStockIn> page = stockInRepository.selectPage(ctx.tenantId(), pageNum, size, query);
        return PageResult.of(page.getRows().stream()
                .map(stockIn -> M2Assembler.stockIn(stockIn, items(ctx, stockIn))).toList(),
                page.getTotal(), pageNum, size);
    }

    public StockInVO detail(AssetContext ctx, String id) {
        AssetStockIn stockIn = require(ctx, AssetIds.parse(id));
        return M2Assembler.stockIn(stockIn, items(ctx, stockIn));
    }

    public StockInVO create(AssetContext ctx, StockInSaveDTO dto) {
        String no = dto.stockInNo() == null || dto.stockInNo().isBlank()
                ? M2EventWriter.nextNo("SI") : dto.stockInNo();
        if (stockInRepository.findByStockInNo(ctx.tenantId(), no).isPresent()) {
            throw new ServiceException("[ASSET_009] 入库单号已存在：" + no);
        }
        if (dto.items() == null || dto.items().isEmpty()) {
            throw new ServiceException("[ASSET_001] 入库单至少需要一条明细");
        }
        AssetStockIn stockIn = new AssetStockIn();
        stockIn.setTenantId(ctx.tenantId());
        stockIn.setStockInNo(no);
        stockIn.setSupplierId(AssetIds.parseOptional(dto.supplierId()));
        stockIn.setSupplierName(dto.supplierName());
        stockIn.setPurchaseOrderNo(dto.purchaseOrderNo());
        stockIn.setWarehouse(dto.warehouse());
        stockIn.setLocation(dto.location());
        stockIn.setStatus(StockInPolicy.DRAFT);
        stockIn.setRemark(dto.remark());
        stockIn.setCreateBy(ctx.userId());
        stockIn.setCreateTime(LocalDateTime.now());
        int totalQty = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (StockInItemDTO item : dto.items()) {
            int quantity = StockInPolicy.assertQuantity(item.quantity());
            BigDecimal amount = StockInPolicy.amount(quantity, item.unitPrice());
            totalQty += quantity;
            totalAmount = totalAmount.add(amount);
        }
        stockIn.setTotalQty(totalQty);
        stockIn.setTotalAmount(totalAmount);
        AssetStockIn saved = stockInRepository.save(stockIn);
        for (StockInItemDTO item : dto.items()) {
            AssetStockInItem row = new AssetStockInItem();
            row.setTenantId(ctx.tenantId());
            row.setStockInId(saved.getId());
            row.setStockInNo(saved.getStockInNo());
            row.setPartCode(item.partCode());
            row.setPartName(item.partName());
            row.setSpec(item.spec());
            row.setUnit(item.unit());
            row.setQuantity(StockInPolicy.assertQuantity(item.quantity()));
            row.setUnitPrice(item.unitPrice());
            row.setAmount(StockInPolicy.amount(row.getQuantity(), item.unitPrice()));
            row.setBatchNo(item.batchNo());
            row.setLocation(item.location());
            row.setCreateBy(ctx.userId());
            row.setCreateTime(LocalDateTime.now());
            stockInRepository.saveItem(row);
        }
        logWriter.audit(ctx, "fe_asset_stock_in", saved.getId(), "ADD", Map.of(), fields(saved));
        return M2Assembler.stockIn(saved, items(ctx, saved));
    }

    public StockInVO post(AssetContext ctx, String id) {
        AssetStockIn stockIn = require(ctx, AssetIds.parse(id));
        StockInPolicy.assertPostable(stockIn.getStatus());
        Map<String, Object> before = fields(stockIn);
        List<AssetStockInItem> rows = stockInRepository.findItems(ctx.tenantId(), stockIn.getId());
        if (rows.isEmpty()) {
            throw new ServiceException("[ASSET_001] 入库单没有明细，不能过账");
        }
        for (AssetStockInItem row : rows) {
            requireText(row.getPartCode(), "备件编码");
            AssetSparePart part = partRepository.findByPartCode(ctx.tenantId(), row.getPartCode())
                    .orElseGet(() -> newPart(ctx, row));
            if (!ctx.tenantId().equals(part.getTenantId())) {
                throw new ServiceException("[ASSET_002] 备件不属于当前租户");
            }
            Map<String, Object> partBefore = Map.of("onHand", part.getOnHand() == null ? 0 : part.getOnHand());
            int current = part.getOnHand() == null ? 0 : part.getOnHand();
            part.setOnHand(current + row.getQuantity());
            part.setLastTxnDate(LocalDate.now());
            part.setUpdateBy(ctx.userId());
            part.setUpdateTime(LocalDateTime.now());
            partRepository.save(part);
            logWriter.audit(ctx, "fe_asset_spare_part", part.getId(), "PURCHASE_IN",
                    partBefore, Map.of("onHand", part.getOnHand()));

            AssetSpareTxn txn = new AssetSpareTxn();
            txn.setTenantId(ctx.tenantId());
            txn.setDelFlag("0");
            txn.setPartCode(row.getPartCode());
            txn.setPartName(row.getPartName());
            txn.setTxnType(StockInPolicy.PURCHASE_IN);
            txn.setQuantity(row.getQuantity());
            txn.setLocation(row.getLocation());
            txn.setBatchNo(row.getBatchNo());
            txn.setRefNo(stockIn.getStockInNo());
            txn.setOperatorId(ctx.userId());
            txn.setOperatorName(String.valueOf(ctx.userId()));
            txn.setTxnTime(LocalDateTime.now());
            txn.setCreateBy(ctx.userId());
            txn.setCreateTime(LocalDateTime.now());
            txnRepository.save(txn);
        }
        stockIn.setStatus(StockInPolicy.POSTED);
        stockIn.setPostTime(LocalDateTime.now());
        stockIn.setOperatorId(ctx.userId());
        stockIn.setOperatorName(String.valueOf(ctx.userId()));
        stockIn.setUpdateBy(ctx.userId());
        stockIn.setUpdateTime(LocalDateTime.now());
        stockInRepository.save(stockIn);
        logWriter.audit(ctx, "fe_asset_stock_in", stockIn.getId(), "POST", before, fields(stockIn));
        return M2Assembler.stockIn(stockIn, items(ctx, stockIn));
    }

    private AssetSparePart newPart(AssetContext ctx, AssetStockInItem row) {
        AssetSparePart part = new AssetSparePart();
        part.setTenantId(ctx.tenantId());
        part.setPartCode(row.getPartCode());
        part.setPartName(row.getPartName() == null ? row.getPartCode() : row.getPartName());
        part.setSpec(row.getSpec());
        part.setUnit(row.getUnit());
        part.setIsCritical("0");
        part.setOnHand(0);
        part.setReserved(0);
        part.setLocation(row.getLocation());
        part.setCreateBy(ctx.userId());
        part.setCreateTime(LocalDateTime.now());
        return part;
    }

    private AssetStockIn require(AssetContext ctx, Long id) {
        AssetStockIn stockIn = stockInRepository.findById(ctx.tenantId(), id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 入库单不存在或已删除"));
        if (!ctx.tenantId().equals(stockIn.getTenantId())) {
            throw new ServiceException("[ASSET_002] 入库单不属于当前租户");
        }
        return stockIn;
    }

    private List<StockInItemVO> items(AssetContext ctx, AssetStockIn stockIn) {
        return stockInRepository.findItems(ctx.tenantId(), stockIn.getId()).stream()
                .map(M2Assembler::stockInItem).toList();
    }

    private Map<String, Object> fields(AssetStockIn stockIn) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("stockInNo", stockIn.getStockInNo());
        fields.put("supplierName", stockIn.getSupplierName());
        fields.put("totalQty", stockIn.getTotalQty());
        fields.put("status", stockIn.getStatus());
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

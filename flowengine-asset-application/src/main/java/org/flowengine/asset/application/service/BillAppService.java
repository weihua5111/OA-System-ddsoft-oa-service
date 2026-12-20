package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.ActionDTO;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.BillItemDTO;
import org.flowengine.asset.application.dto.BillSaveDTO;
import org.flowengine.asset.application.vo.BillItemVO;
import org.flowengine.asset.application.vo.BillVO;
import org.flowengine.asset.domain.enums.AssetStatus;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetBill;
import org.flowengine.asset.domain.model.entity.AssetBillItem;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.query.BillQuery;
import org.flowengine.asset.domain.model.repository.AssetBillRepository;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.service.BillPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 单据编排。为什么生效/冲销放在同一个事务：资产状态、事件流水、单据状态
 * 三者必须同时成功或同时回滚，否则会出现「单据说生效了但资产没变」。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class BillAppService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AssetBillRepository billRepository;
    private final AssetInfoRepository infoRepository;
    private final AssetLogWriter logWriter;
    private final M2EventWriter eventWriter;

    public PageResult<BillVO> page(AssetContext ctx, int pageNum, int pageSize, BillQuery query) {
        int size = checkPageSize(pageSize);
        PageResult<AssetBill> page = billRepository.selectPage(ctx.tenantId(), pageNum, size, query);
        List<BillVO> rows = page.getRows().stream()
                .map(bill -> M2Assembler.bill(bill, items(ctx, bill))).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, size);
    }

    public BillVO detail(AssetContext ctx, String id) {
        AssetBill bill = require(ctx, AssetIds.parse(id));
        return M2Assembler.bill(bill, items(ctx, bill));
    }

    public BillVO create(AssetContext ctx, BillSaveDTO dto) {
        requireText(dto.billType(), "单据类型");
        requireText(dto.title(), "单据标题");
        String billNo = dto.billNo() == null || dto.billNo().isBlank()
                ? M2EventWriter.nextNo("BD") : dto.billNo();
        if (billRepository.findByBillNo(ctx.tenantId(), billNo).isPresent()) {
            throw new ServiceException("[ASSET_009] 单据编号已存在：" + billNo);
        }
        AssetBill bill = new AssetBill();
        bill.setTenantId(ctx.tenantId());
        bill.setBillNo(billNo);
        bill.setBillType(dto.billType());
        bill.setTitle(dto.title());
        bill.setApplicantId(AssetIds.parseOptional(dto.applicantId()));
        bill.setApplicantName(dto.applicantName());
        bill.setDeptId(AssetIds.parseOptional(dto.deptId()));
        bill.setDeptName(dto.deptName());
        bill.setReason(dto.reason());
        bill.setApplyTime(LocalDateTime.now());
        bill.setExpectedDate(M2Assembler.date(dto.expectedDate()));
        bill.setApproveStatus(BillPolicy.DRAFT);
        bill.setEffectStatus(BillPolicy.NONE);
        bill.setAmount(sumAmount(dto.items()));
        bill.setRemark(dto.remark());
        bill.setCreateBy(ctx.userId());
        bill.setCreateTime(LocalDateTime.now());
        AssetBill saved = billRepository.save(bill);
        if (dto.items() != null) {
            for (BillItemDTO item : dto.items()) {
                AssetBillItem row = new AssetBillItem();
                row.setTenantId(ctx.tenantId());
                row.setBillId(saved.getId());
                row.setBillNo(saved.getBillNo());
                row.setAssetId(AssetIds.parseOptional(item.assetId()));
                row.setAssetNo(item.assetNo());
                row.setAssetName(item.assetName());
                row.setQuantity(item.quantity() == null ? 1 : item.quantity());
                row.setUnit(item.unit());
                row.setUnitPrice(item.unitPrice());
                row.setBeforeValue(item.beforeValue());
                row.setAfterValue(item.afterValue());
                row.setItemStatus("PENDING");
                row.setSortOrder(item.sortOrder() == null ? 0 : item.sortOrder());
                row.setCreateBy(ctx.userId());
                row.setCreateTime(LocalDateTime.now());
                billRepository.saveItem(row);
            }
        }
        logWriter.audit(ctx, "fe_asset_bill", saved.getId(), "ADD", Map.of(), fields(saved));
        return M2Assembler.bill(saved, items(ctx, saved));
    }

    public BillVO submit(AssetContext ctx, String id, ActionDTO dto) {
        return transition(ctx, id, "SUBMIT", BillPolicy.APPROVING, dto);
    }

    public BillVO approve(AssetContext ctx, String id, ActionDTO dto) {
        return transition(ctx, id, "APPROVE", BillPolicy.APPROVED, dto);
    }

    public BillVO effect(AssetContext ctx, String id, ActionDTO dto) {
        AssetBill bill = require(ctx, AssetIds.parse(id));
        BillPolicy.assertTransition(bill.getApproveStatus(), BillPolicy.EFFECTIVE);
        Map<String, Object> before = fields(bill);
        for (AssetBillItem item : billRepository.findItems(ctx.tenantId(), bill.getId())) {
            if (item.getAssetId() == null) {
                continue;
            }
            AssetInfo info = infoRepository.findById(item.getAssetId())
                    .orElseThrow(() -> new ServiceException("[ASSET_002] 单据明细引用的资产不存在"));
            requireTenant(ctx, info.getTenantId());
            String target = normalizeAssetStatus(item.getAfterValue(), "IDLE");
            String from = info.getStatus();
            info.setStatus(target);
            info.setUpdateBy(ctx.userId());
            info.setUpdateTime(LocalDateTime.now());
            infoRepository.save(info);
            eventWriter.write(ctx, info, EventType.BILL_EFFECTED.code(), from, target,
                    bill.getId(), bill.getBillNo(), "单据生效：" + bill.getTitle());
            item.setItemStatus("DONE");
            item.setFailReason(null);
            billRepository.saveItem(item);
        }
        bill.setApproveStatus(BillPolicy.EFFECTIVE);
        bill.setEffectStatus(BillPolicy.EFFECTED);
        bill.setEffectTime(LocalDateTime.now());
        bill.setUpdateBy(ctx.userId());
        bill.setUpdateTime(LocalDateTime.now());
        applyRevision(bill, dto);
        billRepository.save(bill);
        logWriter.audit(ctx, "fe_asset_bill", bill.getId(), "EFFECT", before, fields(bill));
        return M2Assembler.bill(bill, items(ctx, bill));
    }

    public BillVO reverse(AssetContext ctx, String id, ActionDTO dto) {
        AssetBill bill = require(ctx, AssetIds.parse(id));
        BillPolicy.assertTransition(bill.getApproveStatus(), BillPolicy.REVERSED);
        Map<String, Object> before = fields(bill);
        for (AssetBillItem item : billRepository.findItems(ctx.tenantId(), bill.getId())) {
            if (item.getAssetId() == null) {
                continue;
            }
            AssetInfo info = infoRepository.findById(item.getAssetId())
                    .orElseThrow(() -> new ServiceException("[ASSET_002] 单据明细引用的资产不存在"));
            requireTenant(ctx, info.getTenantId());
            String target = normalizeAssetStatus(item.getBeforeValue(), "IDLE");
            String from = info.getStatus();
            info.setStatus(target);
            info.setUpdateBy(ctx.userId());
            info.setUpdateTime(LocalDateTime.now());
            infoRepository.save(info);
            eventWriter.write(ctx, info, EventType.BILL_REVERSED.code(), from, target,
                    bill.getId(), bill.getBillNo(), "单据冲销：" + bill.getTitle());
            item.setItemStatus("REVERSED");
            billRepository.saveItem(item);
        }
        bill.setApproveStatus(BillPolicy.REVERSED);
        bill.setEffectStatus(BillPolicy.REVERSED);
        bill.setUpdateBy(ctx.userId());
        bill.setUpdateTime(LocalDateTime.now());
        applyRevision(bill, dto);
        billRepository.save(bill);
        logWriter.audit(ctx, "fe_asset_bill", bill.getId(), "REVERSE", before, fields(bill));
        return M2Assembler.bill(bill, items(ctx, bill));
    }

    public BillVO cancel(AssetContext ctx, String id, ActionDTO dto) {
        return transition(ctx, id, "CANCEL", BillPolicy.CANCELLED, dto);
    }

    private BillVO transition(AssetContext ctx, String id, String action, String target, ActionDTO dto) {
        AssetBill bill = require(ctx, AssetIds.parse(id));
        BillPolicy.assertTransition(bill.getApproveStatus(), target);
        Map<String, Object> before = fields(bill);
        bill.setApproveStatus(target);
        if (BillPolicy.APPROVED.equals(target)) {
            bill.setApproveTime(LocalDateTime.now());
            bill.setApproverId(ctx.userId());
        }
        bill.setUpdateBy(ctx.userId());
        bill.setUpdateTime(LocalDateTime.now());
        applyRevision(bill, dto);
        billRepository.save(bill);
        logWriter.audit(ctx, "fe_asset_bill", bill.getId(), action, before, fields(bill));
        return M2Assembler.bill(bill, items(ctx, bill));
    }

    private void applyRevision(AssetBill bill, ActionDTO dto) {
        if (dto != null && dto.revision() != null) {
            bill.setRevision(dto.revision());
        }
    }

    private AssetBill require(AssetContext ctx, Long id) {
        AssetBill bill = billRepository.findById(ctx.tenantId(), id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 单据不存在或已删除"));
        requireTenant(ctx, bill.getTenantId());
        return bill;
    }

    private void requireTenant(AssetContext ctx, String tenantId) {
        if (!ctx.tenantId().equals(tenantId)) {
            throw new ServiceException("[ASSET_002] 记录不属于当前租户");
        }
    }

    private List<BillItemVO> items(AssetContext ctx, AssetBill bill) {
        return billRepository.findItems(ctx.tenantId(), bill.getId()).stream()
                .map(M2Assembler::billItem).toList();
    }

    private String normalizeAssetStatus(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        boolean valid = java.util.Arrays.stream(AssetStatus.values())
                .anyMatch(status -> status.code().equals(value));
        if (!valid) {
            throw new ServiceException("[ASSET_003] 明细中的目标状态非法：" + value);
        }
        return value;
    }

    private java.math.BigDecimal sumAmount(List<BillItemDTO> items) {
        java.math.BigDecimal total = java.math.BigDecimal.ZERO;
        if (items == null) {
            return total;
        }
        for (BillItemDTO item : items) {
            int quantity = item.quantity() == null ? 1 : item.quantity();
            java.math.BigDecimal price = item.unitPrice() == null
                    ? java.math.BigDecimal.ZERO : item.unitPrice();
            total = total.add(price.multiply(java.math.BigDecimal.valueOf(quantity)));
        }
        return total;
    }

    private Map<String, Object> fields(AssetBill bill) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("billNo", bill.getBillNo());
        fields.put("billType", bill.getBillType());
        fields.put("title", bill.getTitle());
        fields.put("approveStatus", bill.getApproveStatus());
        fields.put("effectStatus", bill.getEffectStatus());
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

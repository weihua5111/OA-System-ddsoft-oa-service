package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F0OperationDTOs.AcceptDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.AcceptLineDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.PurchaseItemDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.PurchaseOrderDTO;
import org.flowengine.asset.application.vo.AcceptanceVO;
import org.flowengine.asset.application.vo.PurchaseOrderItemVO;
import org.flowengine.asset.application.vo.PurchaseOrderVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetAcceptance;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetPurchaseOrder;
import org.flowengine.asset.domain.model.entity.AssetPurchaseOrderItem;
import org.flowengine.asset.domain.model.entity.Supplier;
import org.flowengine.asset.domain.model.query.PurchaseOrderQuery;
import org.flowengine.asset.domain.model.repository.AssetAcceptanceRepository;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.AssetPurchaseOrderItemRepository;
import org.flowengine.asset.domain.model.repository.AssetPurchaseOrderRepository;
import org.flowengine.asset.domain.model.repository.SupplierRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F0-6 购置验收编排。为什么验收与建卡必须一个事务：验收单、明细验收数量、资产卡片、
 * 事件与审计是一个不可分割的业务事实，任何一步失败都要整体回滚，否则会出现
 * 「有验收无卡片」或「卡片重复」的账实不一致。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class PurchaseAppService {

    private final AssetPurchaseOrderRepository orderRepository;
    private final AssetPurchaseOrderItemRepository itemRepository;
    private final AssetAcceptanceRepository acceptanceRepository;
    private final AssetInfoRepository infoRepository;
    private final AssetLogWriter logWriter;
    private final M2EventWriter eventWriter;
    private final SupplierRepository supplierRepository;

    public PageResult<PurchaseOrderVO> page(AssetContext ctx, int pageNum, int pageSize, PurchaseOrderQuery query) {
        return F0Page.map(orderRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F0Assembler::purchaseOrder);
    }

    public PurchaseOrderVO detail(AssetContext ctx, String id) {
        AssetPurchaseOrder order = requireOrder(ctx, id);
        List<PurchaseOrderItemVO> items = itemRepository.findByOrderId(ctx.tenantId(), order.getId()).stream()
                .map(F0Assembler::purchaseOrderItem).toList();
        PurchaseOrderVO vo = F0Assembler.purchaseOrder(order);
        vo.setItems(items);
        return vo;
    }

    public PurchaseOrderVO create(AssetContext ctx, PurchaseOrderDTO dto) {
        String orderNo = dto.orderNo() == null || dto.orderNo().isBlank()
                ? M2EventWriter.nextNo("PO") : dto.orderNo();
        if (orderRepository.findByOrderNo(ctx.tenantId(), orderNo).isPresent()) {
            throw new ServiceException("[ASSET_009] 订单编号已存在：" + orderNo);
        }
        AssetPurchaseOrder order = new AssetPurchaseOrder();
        order.setTenantId(ctx.tenantId());
        order.setOrderNo(orderNo);
        order.setSupplierId(AssetIds.parseOptional(dto.supplierId()));
        order.setSupplierName(dto.supplierName());
        order.setContractNo(dto.contractNo());
        order.setOrderDate(parseDate(dto.orderDate()));
        order.setExpectedDate(parseDate(dto.expectedDate()));
        order.setStatus(F0Policies.PO_DRAFT);
        order.setTotalAmount(BigDecimal.ZERO);
        order.setRemark(dto.remark());
        order.setCreateBy(ctx.userId());
        order.setCreateTime(LocalDateTime.now());
        BigDecimal total = BigDecimal.ZERO;
        if (dto.items() != null) {
            for (PurchaseItemDTO item : dto.items()) {
                int qty = item.quantity() == null ? 0 : Integer.parseInt(item.quantity());
                if (qty <= 0) {
                    throw new ServiceException("[ASSET_006] 订购数量必须为正数");
                }
                total = total.add(F0Policies.amount(qty, num(item.unitPrice())));
            }
        }
        order.setTotalAmount(total);
        AssetPurchaseOrder saved = orderRepository.save(order);
        if (dto.items() != null) {
            for (PurchaseItemDTO item : dto.items()) {
                AssetPurchaseOrderItem row = new AssetPurchaseOrderItem();
                row.setTenantId(ctx.tenantId());
                row.setOrderId(saved.getId());
                row.setOrderNo(saved.getOrderNo());
                row.setAssetName(item.assetName());
                row.setCategoryId(AssetIds.parseOptional(item.categoryId()));
                row.setSpec(item.spec());
                row.setModel(item.model());
                row.setQuantity(Integer.valueOf(item.quantity()));
                row.setReceivedQty(0);
                row.setUnit(item.unit());
                row.setUnitPrice(num(item.unitPrice()));
                row.setAmount(F0Policies.amount(Integer.valueOf(item.quantity()), num(item.unitPrice())));
                row.setRemark(item.remark());
                row.setCreateBy(ctx.userId());
                row.setCreateTime(LocalDateTime.now());
                itemRepository.save(row);
            }
        }
        logWriter.audit(ctx, "fe_asset_purchase_order", saved.getId(), "ADD", Map.of(),
                Map.of("orderNo", saved.getOrderNo(), "totalAmount", total));
        return detail(ctx, String.valueOf(saved.getId()));
    }

    /**
     * 以指定员工身份直接创建采购单草稿（AI 能力 asset.purchase_order.create 的领域写入口）。
     * <p>
     * 与 {@link #create(AssetContext, PurchaseOrderDTO)} 的区别：不接收明细行、供应商按 ID 校验
     * 同租户未删除后自动带出名称、金额取入参；订单号走领域统一编号生成器（M2EventWriter.nextNo），
     * 状态使用领域编码 {@link F0Policies#PO_DRAFT}。
     *
     * @return 新建的采购单实体（ID 已由仓储回填）
     */
    public AssetPurchaseOrder createDraft(String tenantId, Long userId, Long supplierId, String contractNo,
                                          BigDecimal totalAmount, LocalDate orderDate, LocalDate expectedDate,
                                          String remark) {
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId,
                "PurchaseAppService.createDraft");
        if (userId == null) {
            throw new ServiceException("[ASSET_001] 缺少当前员工身份");
        }
        String contract = contractNo == null ? "" : contractNo.trim();
        if (contract.length() > 100) {
            throw new ServiceException("[ASSET_001] contractNo 长度不能超过 100");
        }
        String remarkText = remark == null ? "" : remark.trim();
        if (remarkText.length() > 1000) {
            throw new ServiceException("[ASSET_001] remark 长度不能超过 1000");
        }
        BigDecimal amount = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        if (amount.signum() < 0) {
            throw new ServiceException("[ASSET_001] totalAmount 不能为负数");
        }
        String supplierName = "";
        if (supplierId != null) {
            Supplier supplier = supplierRepository.findById(supplierId)
                    .orElseThrow(() -> new ServiceException(
                            "[ASSET_002] 供应商不存在或不属于当前租户：" + supplierId));
            if (!tenant.equals(supplier.getTenantId()) || !"0".equals(supplier.getDelFlag())) {
                throw new ServiceException("[ASSET_002] 供应商不存在或不属于当前租户：" + supplierId);
            }
            supplierName = supplier.getSupplierName() == null ? "" : supplier.getSupplierName();
        }
        String orderNo = M2EventWriter.nextNo("PO");
        if (orderRepository.findByOrderNo(tenant, orderNo).isPresent()) {
            throw new ServiceException("[ASSET_009] 订单编号已存在：" + orderNo);
        }
        LocalDateTime now = LocalDateTime.now();
        AssetPurchaseOrder order = new AssetPurchaseOrder();
        order.setTenantId(tenant);
        order.setOrderNo(orderNo);
        order.setSupplierId(supplierId);
        order.setSupplierName(supplierName);
        order.setContractNo(contract);
        order.setTotalAmount(amount);
        order.setOrderDate(orderDate == null ? LocalDate.now() : orderDate);
        order.setExpectedDate(expectedDate);
        order.setStatus(F0Policies.PO_DRAFT);
        order.setRemark(remarkText);
        order.setDelFlag("0");
        order.setRevision(1);
        order.setCreateBy(userId);
        order.setCreateTime(now);
        order.setUpdateBy(userId);
        order.setUpdateTime(now);
        AssetPurchaseOrder saved = orderRepository.save(order);
        AssetContext ctx = AssetContext.of(tenant, userId, false);
        logWriter.audit(ctx, "fe_asset_purchase_order", saved.getId(), "ADD", Map.of(),
                Map.of("orderNo", saved.getOrderNo(), "totalAmount", amount));
        return saved;
    }

    /** 验收：按明细行数量建卡，回写已验收数量与订单状态，全程事务。 */
    public AcceptanceVO accept(AssetContext ctx, String orderIdStr, AcceptDTO dto) {
        AssetPurchaseOrder order = requireOrder(ctx, orderIdStr);
        F0Policies.assertAcceptable(order.getStatus());
        if (dto.lines() == null || dto.lines().isEmpty()) {
            throw new ServiceException("[ASSET_001] 验收明细不能为空");
        }
        Map<String, Object> before = Map.of("status", order.getStatus() == null ? "" : order.getStatus());
        List<Long> createdIds = new ArrayList<>();
        int lineCount = 0;
        for (AcceptLineDTO line : dto.lines()) {
            AssetPurchaseOrderItem item = itemRepository.findById(ctx.tenantId(), AssetIds.parse(line.itemId()))
                    .orElseThrow(() -> new ServiceException("[ASSET_002] 订单明细不存在"));
            if (!order.getId().equals(item.getOrderId())) {
                throw new ServiceException("[ASSET_002] 明细不属于当前订单");
            }
            int apply = Integer.parseInt(line.quantity());
            F0Policies.assertAcceptQty(item.getQuantity() == null ? 0 : item.getQuantity(),
                    item.getReceivedQty() == null ? 0 : item.getReceivedQty(), apply);
            for (int i = 0; i < apply; i++) {
                AssetInfo card = buildCard(ctx, order, item, line);
                AssetInfo saved = infoRepository.save(card);
                createdIds.add(saved.getId());
                eventWriter.write(ctx, saved, EventType.ACCEPTANCE_CREATED.code(), null, "ACCEPT",
                        null, order.getOrderNo(), "购置验收建卡：" + item.getAssetName());
            }
            item.setReceivedQty((item.getReceivedQty() == null ? 0 : item.getReceivedQty()) + apply);
            item.setUpdateBy(ctx.userId());
            item.setUpdateTime(LocalDateTime.now());
            itemRepository.save(item);
            logWriter.audit(ctx, "fe_asset_purchase_order_item", item.getId(), "ACCEPT",
                    Map.of("receivedQty", item.getReceivedQty() - apply), Map.of("receivedQty", item.getReceivedQty()));
            lineCount += apply;
        }
        // 判定订单是否全部验收
        List<AssetPurchaseOrderItem> allItems = itemRepository.findByOrderId(ctx.tenantId(), order.getId());
        boolean allReceived = allItems.stream().allMatch(it -> it.getReceivedQty() != null
                && it.getReceivedQty() >= (it.getQuantity() == null ? 0 : it.getQuantity()));
        order.setStatus(allReceived ? F0Policies.PO_ACCEPTED : F0Policies.PO_PARTIAL);
        order.setUpdateBy(ctx.userId());
        order.setUpdateTime(LocalDateTime.now());
        orderRepository.save(order);

        AssetAcceptance acceptance = new AssetAcceptance();
        acceptance.setTenantId(ctx.tenantId());
        acceptance.setAcceptanceNo(M2EventWriter.nextNo("AC"));
        acceptance.setOrderId(order.getId());
        acceptance.setOrderNo(order.getOrderNo());
        acceptance.setAcceptDate(LocalDateTime.now());
        acceptance.setAcceptorId(ctx.userId());
        acceptance.setAcceptorName(String.valueOf(ctx.userId()));
        acceptance.setItemCount(lineCount);
        acceptance.setCreatedAssetIds(JsonUtils.toJsonString(createdIds));
        acceptance.setStatus("DONE");
        acceptance.setRemark(dto.remark());
        acceptance.setCreateBy(ctx.userId());
        acceptance.setCreateTime(LocalDateTime.now());
        AssetAcceptance saved = acceptanceRepository.save(acceptance);
        logWriter.audit(ctx, "fe_asset_acceptance", saved.getId(), "ADD", Map.of(),
                Map.of("orderNo", order.getOrderNo(), "itemCount", lineCount));
        logWriter.audit(ctx, "fe_asset_purchase_order", order.getId(), "ACCEPT", before,
                Map.of("status", order.getStatus()));
        return F0Assembler.acceptance(saved);
    }

    private AssetInfo buildCard(AssetContext ctx, AssetPurchaseOrder order, AssetPurchaseOrderItem item, AcceptLineDTO line) {
        AssetInfo card = new AssetInfo();
        card.setTenantId(ctx.tenantId());
        card.setAssetNo(M2EventWriter.nextNo("A"));
        card.setAssetName(item.getAssetName());
        card.setCategoryId(item.getCategoryId());
        card.setBrandName(null);
        card.setModel(item.getModel());
        card.setUnit(item.getUnit() == null ? "台" : item.getUnit());
        card.setQuantity(1);
        card.setIsFixedAsset("1");
        card.setDeptId(AssetIds.parseOptional(line.deptId()));
        card.setOwnerUserId(AssetIds.parseOptional(line.ownerUserId()));
        card.setUserId(AssetIds.parseOptional(line.ownerUserId()));
        card.setLocationId(AssetIds.parseOptional(line.locationId()));
        card.setUseStatus(line.useStatus() == null ? "IDLE" : line.useStatus());
        card.setStatus("IDLE");
        card.setOriginalValue(item.getUnitPrice());
        card.setPurchaseDate(order.getOrderDate());
        card.setSupplierId(order.getSupplierId());
        card.setPurchaseOrderNo(order.getOrderNo());
        card.setPurchaseContractNo(order.getContractNo());
        card.setCurrency("CNY");
        card.setRemark(item.getRemark());
        card.setCreateBy(ctx.userId());
        card.setCreateTime(LocalDateTime.now());
        return card;
    }

    private AssetPurchaseOrder requireOrder(AssetContext ctx, String id) {
        return orderRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 采购订单不存在"));
    }

    private BigDecimal num(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new ServiceException("[ASSET_001] 金额格式错误：" + value);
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

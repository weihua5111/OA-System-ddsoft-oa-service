package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerAsnCmd;
import org.flowengine.partner.application.cmd.PartnerAsnReceiveCmd;
import org.flowengine.partner.application.cmd.PartnerMilestoneCmd;
import org.flowengine.partner.application.cmd.PartnerOrderChangeCmd;
import org.flowengine.partner.application.cmd.PartnerOrderChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerOrderCmd;
import org.flowengine.partner.application.cmd.PartnerOrderConfirmCmd;
import org.flowengine.partner.application.cmd.PartnerQcCmd;
import org.flowengine.partner.application.dto.PartnerDeliveryBriefDTO;
import org.flowengine.partner.application.dto.PartnerPurchaseOrderBriefDTO;
import org.flowengine.partner.application.dto.PartnerQualityCheckBriefDTO;
import org.flowengine.partner.application.service.FePartnerFulfillmentService;
import org.flowengine.partner.application.support.FulfillmentCalc;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.domain.entity.FePartnerDeliveryMilestone;
import org.flowengine.partner.domain.entity.FePartnerOrderChange;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.flowengine.partner.domain.enums.PartnerAsnStatusEnum;
import org.flowengine.partner.domain.enums.PartnerMilestoneStatusEnum;
import org.flowengine.partner.domain.enums.PartnerOrderChangeStatusEnum;
import org.flowengine.partner.domain.enums.PartnerOrderChangeTypeEnum;
import org.flowengine.partner.domain.enums.PartnerOrderStatusEnum;
import org.flowengine.partner.domain.enums.PartnerQcResultEnum;
import org.flowengine.partner.domain.query.FePartnerAsnQuery;
import org.flowengine.partner.domain.query.FePartnerDeliveryMilestoneQuery;
import org.flowengine.partner.domain.query.FePartnerOrderChangeQuery;
import org.flowengine.partner.domain.query.FePartnerPurchaseOrderQuery;
import org.flowengine.partner.domain.query.FePartnerQualityCheckQuery;
import org.flowengine.partner.domain.repository.FePartnerAsnRepository;
import org.flowengine.partner.domain.repository.FePartnerDeliveryMilestoneRepository;
import org.flowengine.partner.domain.repository.FePartnerOrderChangeRepository;
import org.flowengine.partner.domain.repository.FePartnerPurchaseOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerQualityCheckRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 伙伴履约应用服务实现（契约 02 卷 §2.0–§2.3 + 附录 A.100.3 / A.21–A.23）。
 *
 * <p>只注入 Repository 端口（00 卷分层铁律）；业务规则逐条复刻前端 demo/fulfillment.ts，
 * 派生口径集中在 {@link FulfillmentCalc}。专项端点返回完整实体，通用桥接返回简化投影，共用同一套表。
 * 订单行/发运行以 text JSON 列存储，形状遵循附录 A.100.3 OrderItem（product/sku/qty/unitPrice/amount）
 * 与 Asn.items（sku/qty/batch），统一用 Jackson 树模型读写。</p>
 *
 * @author flowengine
 */
@Slf4j
@Service("partnerFulfillmentService")
@RequiredArgsConstructor
public class FePartnerFulfillmentServiceImpl implements FePartnerFulfillmentService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String DEFAULT_BUYER = "采购部·周敏";
    private static final String DEFAULT_DELIVERY_ADDR = "未登记收货地址";

    private final FePartnerPurchaseOrderRepository orderRepository;
    private final FePartnerDeliveryMilestoneRepository milestoneRepository;
    private final FePartnerAsnRepository asnRepository;
    private final FePartnerQualityCheckRepository qcRepository;
    private final FePartnerOrderChangeRepository changeRepository;
    private final FePartnerRepository partnerRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== 采购订单 ====================

    @Override
    public PageResult<FePartnerPurchaseOrder> pageOrder(int pageNum, int pageSize, FePartnerPurchaseOrderQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return orderRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getPoNo(), query.getPartnerId(), query.getStatus(), query.getBuyer(),
                query.getSort(), query.getOrderDirection());
    }

    @Override
    public FePartnerPurchaseOrder detailOrder(Long id) {
        return requireOrder(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOrder(PartnerOrderCmd cmd) {
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择供应商伙伴");
        }
        String promisedDate = firstNonBlank(cmd.getPromisedDate(), cmd.getPromiseDate());
        if (StringUtils.isBlank(promisedDate)) {
            throw new ServiceException("请填写承诺交期");
        }
        ArrayNode items = buildOrderItems(cmd);
        FePartnerPurchaseOrder po = new FePartnerPurchaseOrder();
        po.setId(SnowflakeIdUtils.nextId());
        po.setPoNo(genNo("PO2026", orderRepository.countByPoNo(null)));
        po.setPartnerId(cmd.getPartnerId());
        po.setRfqId(cmd.getRfqId());
        po.setStatus(PartnerOrderStatusEnum.DRAFT.getCode());
        po.setOrderDate(LocalDate.now().toString());
        po.setPromisedDate(promisedDate);
        po.setDeliveryAddress(DEFAULT_DELIVERY_ADDR);
        po.setBuyer(StringUtils.isBlank(cmd.getBuyer()) ? DEFAULT_BUYER : cmd.getBuyer());
        po.setItems(items.toString());
        po.setTotalAmount(sumAmount(items));
        po.setChangeCount(0);
        po.setRemark(cmd.getRemark());
        po.setVersion(1);
        fillOwner(po, cmd);
        stampCreate(po);
        orderRepository.insert(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateOrder(PartnerOrderCmd cmd) {
        FePartnerPurchaseOrder po = requireOrder(cmd.getId());
        assertVersion(po.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null) {
            po.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getRfqId() != null) {
            po.setRfqId(cmd.getRfqId());
        }
        String promisedDate = firstNonBlank(cmd.getPromisedDate(), cmd.getPromiseDate());
        if (StringUtils.isNotBlank(promisedDate)) {
            po.setPromisedDate(promisedDate);
        }
        if (StringUtils.isNotBlank(cmd.getBuyer())) {
            po.setBuyer(cmd.getBuyer());
        }
        if (cmd.getRemark() != null) {
            po.setRemark(cmd.getRemark());
        }
        if (cmd.getItems() != null && !cmd.getItems().isEmpty()) {
            ArrayNode items = buildOrderItems(cmd);
            po.setItems(items.toString());
            po.setTotalAmount(sumAmount(items));
        }
        stampUpdate(po);
        if (orderRepository.update(po) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeOrder(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的采购订单");
        }
        for (Long id : ids) {
            requireOrder(id);
            milestoneRepository.deleteByPoId(id);
            asnRepository.deleteByPoId(id);
            qcRepository.deleteByPoId(id);
            changeRepository.deleteByPoId(id);
        }
        orderRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmOrder(PartnerOrderConfirmCmd cmd) {
        Long poId = cmd.getPoId() != null ? cmd.getPoId() : cmd.getOrderId();
        FePartnerPurchaseOrder po = requireOrder(poId);
        if (!PartnerOrderStatusEnum.DRAFT.getCode().equals(po.getStatus())) {
            throw new ServiceException("订单 " + po.getPoNo() + " 当前状态为「"
                    + PartnerOrderStatusEnum.labelOf(po.getStatus()) + "」，不能重复确认");
        }
        if (readArray(po.getItems()).isEmpty()) {
            throw new ServiceException("订单 " + po.getPoNo() + " 没有订单行，无法确认");
        }
        po.setStatus(PartnerOrderStatusEnum.CONFIRMED.getCode());
        stampUpdate(po);
        if (orderRepository.update(po) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        FePartnerDeliveryMilestone ms = new FePartnerDeliveryMilestone();
        ms.setId(SnowflakeIdUtils.nextId());
        ms.setPoId(po.getId());
        ms.setName("订单确认");
        ms.setPlanDate(LocalDate.now().toString());
        ms.setActualDate(LocalDate.now().toString());
        ms.setStatus(PartnerMilestoneStatusEnum.DONE.getCode());
        ms.setOwner(po.getBuyer());
        ms.setVersion(1);
        inheritOwner(ms, po);
        stampCreate(ms);
        milestoneRepository.insert(ms);
    }

    // ==================== 交付里程碑 ====================

    @Override
    public PageResult<FePartnerDeliveryMilestone> pageMilestone(int pageNum, int pageSize, FePartnerDeliveryMilestoneQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return milestoneRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getPoId(), query.getStatus(), query.getName(),
                query.getSort(), query.getOrderDirection());
    }

    @Override
    public List<FePartnerDeliveryMilestone> milestonesByOrder(Long poId) {
        requireOrder(poId);
        return milestoneRepository.selectByPoId(poId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addMilestone(PartnerMilestoneCmd cmd) {
        FePartnerPurchaseOrder po = requireOrder(cmd.getPoId());
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写里程碑名称");
        }
        if (StringUtils.isBlank(cmd.getPlanDate())) {
            throw new ServiceException("请填写计划完成日期");
        }
        FePartnerDeliveryMilestone ms = new FePartnerDeliveryMilestone();
        ms.setId(SnowflakeIdUtils.nextId());
        ms.setPoId(po.getId());
        ms.setName(cmd.getName());
        ms.setPlanDate(cmd.getPlanDate());
        ms.setStatus(StringUtils.isBlank(cmd.getStatus()) ? PartnerMilestoneStatusEnum.PENDING.getCode() : cmd.getStatus());
        ms.setOwner(StringUtils.isBlank(cmd.getOwner()) ? po.getBuyer() : cmd.getOwner());
        ms.setVersion(1);
        inheritOwner(ms, po);
        stampCreate(ms);
        milestoneRepository.insert(ms);
        return ms.getId();
    }

    // ==================== ASN 发货 ====================

    @Override
    public PageResult<FePartnerAsn> pageAsn(int pageNum, int pageSize, FePartnerAsnQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return asnRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getAsnNo(), query.getPoId(), query.getPartnerId(), query.getStatus(),
                query.getSort(), query.getOrderDirection());
    }

    @Override
    public PageResult<PartnerDeliveryBriefDTO> pageDeliveryBrief(int pageNum, int pageSize, FePartnerAsnQuery query) {
        PageResult<FePartnerAsn> page = pageAsn(pageNum, pageSize, query);
        Map<Long, String> names = new HashMap<>();
        List<PartnerDeliveryBriefDTO> rows = new ArrayList<>();
        for (FePartnerAsn asn : page.getRows()) {
            resolvePartnerName(names, asn.getPartnerId());
            PartnerDeliveryBriefDTO dto = new PartnerDeliveryBriefDTO();
            dto.setId(String.valueOf(asn.getId()));
            dto.setAsnNo(asn.getAsnNo());
            FePartnerPurchaseOrder po = orderRepository.selectById(asn.getPoId());
            dto.setPoNo(po == null ? "" : po.getPoNo());
            dto.setSupplier(names.getOrDefault(asn.getPartnerId(), ""));
            dto.setShipDate(asn.getShipDate());
            dto.setEta(asn.getEta());
            dto.setStatus(bridgeDeliveryStatus(asn.getStatus()));
            dto.setQty(FulfillmentCalc.asnTotalQty(asn.getItems()));
            dto.setBatch(firstBatch(asn.getItems()));
            rows.add(dto);
        }
        return PageResult.of(rows, page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    @Override
    public FePartnerAsn detailAsn(Long id) {
        return requireAsn(id);
    }

    @Override
    public List<FePartnerAsn> asnsByOrder(Long poId) {
        requireOrder(poId);
        return asnRepository.selectByPoId(poId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAsn(PartnerAsnCmd cmd) {
        if (cmd.getPoId() == null) {
            throw new ServiceException("请选择采购订单");
        }
        FePartnerPurchaseOrder po = requireOrder(cmd.getPoId());
        ArrayNode items = buildAsnItems(cmd);
        FePartnerAsn asn = new FePartnerAsn();
        asn.setId(SnowflakeIdUtils.nextId());
        asn.setAsnNo(genNo("ASN2026", asnRepository.countByAsnNo(null)));
        asn.setPoId(po.getId());
        asn.setPartnerId(cmd.getPartnerId() != null ? cmd.getPartnerId() : po.getPartnerId());
        asn.setStatus(PartnerAsnStatusEnum.IN_TRANSIT.getCode());
        asn.setShipDate(StringUtils.isBlank(cmd.getShipDate()) ? LocalDate.now().toString() : cmd.getShipDate());
        asn.setEta(cmd.getEta());
        asn.setItems(items.toString());
        asn.setRemark(cmd.getRemark());
        asn.setVersion(1);
        inheritOwner(asn, po);
        stampCreate(asn);
        asnRepository.insert(asn);
        return asn.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAsn(PartnerAsnCmd cmd) {
        FePartnerAsn asn = requireAsn(cmd.getId());
        assertVersion(asn.getVersion(), cmd.getVersion());
        if (StringUtils.isNotBlank(cmd.getShipDate())) {
            asn.setShipDate(cmd.getShipDate());
        }
        if (cmd.getEta() != null) {
            asn.setEta(cmd.getEta());
        }
        if (cmd.getRemark() != null) {
            asn.setRemark(cmd.getRemark());
        }
        if (cmd.getItems() != null && !cmd.getItems().isEmpty()) {
            asn.setItems(buildAsnItems(cmd).toString());
        }
        stampUpdate(asn);
        if (asnRepository.update(asn) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeAsn(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的 ASN");
        }
        for (Long id : ids) {
            requireAsn(id);
            qcRepository.deleteByAsnId(id);
        }
        asnRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void receiveAsn(PartnerAsnReceiveCmd cmd) {
        FePartnerAsn asn = requireAsn(cmd.getAsnId());
        if (PartnerAsnStatusEnum.REJECTED.getCode().equals(asn.getStatus())) {
            throw new ServiceException("ASN " + asn.getAsnNo() + " 已拒收，不能再收货");
        }
        BigDecimal receivedQty = cmd.getReceivedQty();
        double rq = receivedQty == null ? 0D : receivedQty.doubleValue();
        if (rq <= 0) {
            throw new ServiceException("收货数量必须大于 0");
        }
        BigDecimal limit = FulfillmentCalc.asnTotalQty(asn.getItems());
        if (rq > limit.doubleValue()) {
            throw new ServiceException("收货数量 " + trimNum(receivedQty) + " 超过 ASN " + asn.getAsnNo()
                    + " 的发运数量 " + trimNum(limit));
        }
        FePartnerPurchaseOrder po = requireOrder(asn.getPoId());
        if (PartnerOrderStatusEnum.DRAFT.getCode().equals(po.getStatus())
                || PartnerOrderStatusEnum.CANCELLED.getCode().equals(po.getStatus())) {
            throw new ServiceException("订单 " + po.getPoNo() + " 未生效，不能收货");
        }
        asn.setStatus(PartnerAsnStatusEnum.RECEIVED.getCode());
        asn.setReceivedQty(receivedQty);
        stampUpdate(asn);
        if (asnRepository.update(asn) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        List<FePartnerAsn> poAsns = asnRepository.selectByPoId(po.getId());
        BigDecimal total = FulfillmentCalc.orderTotalQty(po.getItems());
        BigDecimal received = FulfillmentCalc.orderReceivedQty(poAsns);
        if (total.compareTo(BigDecimal.ZERO) > 0 && received.compareTo(total) >= 0) {
            po.setStatus(PartnerOrderStatusEnum.RECEIVED.getCode());
            po.setReceivedDate(LocalDate.now().toString());
        } else {
            po.setStatus(PartnerOrderStatusEnum.PARTIAL_RECEIVED.getCode());
        }
        stampUpdate(po);
        if (orderRepository.update(po) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 质检 ====================

    @Override
    public PageResult<FePartnerQualityCheck> pageQc(int pageNum, int pageSize, FePartnerQualityCheckQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return qcRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getPoId(), query.getAsnId(), query.getPartnerId(), query.getResult(),
                query.getSort(), query.getOrderDirection());
    }

    @Override
    public PageResult<PartnerQualityCheckBriefDTO> pageQcBrief(int pageNum, int pageSize, FePartnerQualityCheckQuery query) {
        PageResult<FePartnerQualityCheck> page = pageQc(pageNum, pageSize, query);
        List<PartnerQualityCheckBriefDTO> rows = new ArrayList<>();
        for (FePartnerQualityCheck qc : page.getRows()) {
            PartnerQualityCheckBriefDTO dto = new PartnerQualityCheckBriefDTO();
            dto.setId(String.valueOf(qc.getId()));
            dto.setQcNo("QC" + qc.getId());
            FePartnerAsn asn = asnRepository.selectById(qc.getAsnId());
            dto.setAsnNo(asn == null ? "" : asn.getAsnNo());
            FePartnerPurchaseOrder po = orderRepository.selectById(qc.getPoId());
            dto.setMaterial(firstMaterial(po));
            dto.setSampleSize(qc.getInspectedQty());
            dto.setPassRate(qcPassRate(qc));
            dto.setResult(bridgeQcResult(qc.getResult()));
            dto.setInspector(qc.getInspector());
            dto.setDate(qc.getCheckedAt());
            rows.add(dto);
        }
        return PageResult.of(rows, page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    @Override
    public FePartnerQualityCheck detailQc(Long id) {
        return requireQc(id);
    }

    @Override
    public List<FePartnerQualityCheck> checksByOrder(Long poId) {
        requireOrder(poId);
        return qcRepository.selectByPoId(poId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String finishQc(PartnerQcCmd cmd) {
        if (cmd.getAsnId() == null) {
            throw new ServiceException("请选择 ASN");
        }
        FePartnerAsn asn = requireAsn(cmd.getAsnId());
        String checkType = firstNonBlank(cmd.getCheckType(), cmd.getType());
        BigDecimal inspectedQty = cmd.getInspectedQty() != null ? cmd.getInspectedQty() : cmd.getInspectQty();
        BigDecimal defectQty = cmd.getDefectQty() != null ? cmd.getDefectQty() : cmd.getUnqualifiedQty();
        if (StringUtils.isBlank(checkType)) {
            throw new ServiceException("请填写检验类型");
        }
        if (inspectedQty == null || inspectedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("检验数量必须大于 0");
        }
        BigDecimal defect = defectQty == null ? BigDecimal.ZERO : defectQty;
        if (defect.compareTo(BigDecimal.ZERO) < 0 || defect.compareTo(inspectedQty) > 0) {
            throw new ServiceException("不合格数量必须在 0 与检验数量之间");
        }
        if (StringUtils.isBlank(cmd.getConclusion())) {
            throw new ServiceException("请填写检验结论");
        }
        if (StringUtils.isBlank(cmd.getResult()) || !PartnerQcResultEnum.isValid(cmd.getResult())) {
            throw new ServiceException("请填写检验结论");
        }
        if (StringUtils.isBlank(cmd.getInspector())) {
            throw new ServiceException("请填写检验员");
        }
        boolean concession = Boolean.TRUE.equals(cmd.getConcession());
        if (concession && StringUtils.isBlank(cmd.getConcessionReason())) {
            throw new ServiceException("让步接收必须填写让步理由，否则无法留痕");
        }
        FePartnerQualityCheck qc = new FePartnerQualityCheck();
        qc.setId(SnowflakeIdUtils.nextId());
        qc.setAsnId(asn.getId());
        qc.setPoId(asn.getPoId());
        qc.setPartnerId(asn.getPartnerId());
        qc.setCheckType(checkType);
        qc.setResult(cmd.getResult());
        qc.setInspectedQty(inspectedQty);
        qc.setDefectQty(defect);
        qc.setConclusion(cmd.getConclusion());
        qc.setInspector(cmd.getInspector());
        qc.setCheckedAt(LocalDate.now().toString());
        qc.setConcession(concession);
        qc.setConcessionReason(cmd.getConcessionReason());
        qc.setVersion(1);
        inheritOwner(qc, asn);
        stampCreate(qc);
        qcRepository.insert(qc);
        if (PartnerQcResultEnum.FAIL.getCode().equals(cmd.getResult()) && !concession) {
            asn.setStatus(PartnerAsnStatusEnum.REJECTED.getCode());
            stampUpdate(asn);
            if (asnRepository.update(asn) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            return "ASN " + asn.getAsnNo() + " 检验不合格，已拒收";
        }
        if (concession) {
            return "ASN " + asn.getAsnNo() + " 让步接收已留痕";
        }
        return "ASN " + asn.getAsnNo() + " 质检结论已登记";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateQc(PartnerQcCmd cmd) {
        FePartnerQualityCheck qc = requireQc(cmd.getId());
        assertVersion(qc.getVersion(), cmd.getVersion());
        String checkType = firstNonBlank(cmd.getCheckType(), cmd.getType());
        if (StringUtils.isNotBlank(checkType)) {
            qc.setCheckType(checkType);
        }
        BigDecimal inspectedQty = cmd.getInspectedQty() != null ? cmd.getInspectedQty() : cmd.getInspectQty();
        if (inspectedQty != null) {
            qc.setInspectedQty(inspectedQty);
        }
        BigDecimal defectQty = cmd.getDefectQty() != null ? cmd.getDefectQty() : cmd.getUnqualifiedQty();
        if (defectQty != null) {
            qc.setDefectQty(defectQty);
        }
        if (StringUtils.isNotBlank(cmd.getResult())) {
            qc.setResult(cmd.getResult());
        }
        if (cmd.getConclusion() != null) {
            qc.setConclusion(cmd.getConclusion());
        }
        if (cmd.getConcession() != null) {
            qc.setConcession(cmd.getConcession());
        }
        if (cmd.getConcessionReason() != null) {
            qc.setConcessionReason(cmd.getConcessionReason());
        }
        if (StringUtils.isNotBlank(cmd.getInspector())) {
            qc.setInspector(cmd.getInspector());
        }
        stampUpdate(qc);
        if (qcRepository.update(qc) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeQc(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的质检记录");
        }
        for (Long id : ids) {
            requireQc(id);
        }
        qcRepository.deleteByIds(ids);
    }

    // ==================== 订单变更 ====================

    @Override
    public PageResult<FePartnerOrderChange> pageChange(int pageNum, int pageSize, FePartnerOrderChangeQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return changeRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getPoId(), query.getType(), query.getStatus(),
                query.getSort(), query.getOrderDirection());
    }

    @Override
    public List<FePartnerOrderChange> changesByOrder(Long poId) {
        requireOrder(poId);
        return changeRepository.selectByPoId(poId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long applyChange(PartnerOrderChangeCmd cmd) {
        Long poId = cmd.getPoId() != null ? cmd.getPoId() : cmd.getOrderId();
        FePartnerPurchaseOrder po = requireOrder(poId);
        if (PartnerOrderStatusEnum.CLOSED.getCode().equals(po.getStatus())
                || PartnerOrderStatusEnum.CANCELLED.getCode().equals(po.getStatus())) {
            throw new ServiceException("订单 " + po.getPoNo() + " 已"
                    + PartnerOrderStatusEnum.labelOf(po.getStatus()) + "，不能再申请变更");
        }
        String type = firstNonBlank(cmd.getType(), cmd.getField());
        if (!PartnerOrderChangeTypeEnum.isValid(type)) {
            throw new ServiceException("变更类型取值非法");
        }
        String after = firstNonBlank(cmd.getAfter(), cmd.getNewValue());
        if (StringUtils.isBlank(after)) {
            throw new ServiceException("请填写变更后的值");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写变更原因");
        }
        FePartnerOrderChange change = new FePartnerOrderChange();
        change.setId(SnowflakeIdUtils.nextId());
        change.setPoId(po.getId());
        change.setType(type);
        change.setBefore(resolveBefore(po, cmd, type));
        change.setAfter(after);
        change.setReason(cmd.getReason());
        change.setStatus(PartnerOrderChangeStatusEnum.PENDING.getCode());
        change.setApplicant(StringUtils.isBlank(cmd.getApplicant()) ? defaultApplicant() : cmd.getApplicant());
        change.setAppliedAt(LocalDate.now().toString());
        change.setVersion(1);
        inheritOwner(change, po);
        stampCreate(change);
        changeRepository.insert(change);
        po.setChangeCount((po.getChangeCount() == null ? 0 : po.getChangeCount()) + 1);
        stampUpdate(po);
        if (orderRepository.update(po) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return change.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reviewChange(PartnerOrderChangeReviewCmd cmd) {
        FePartnerOrderChange change = changeRepository.selectById(cmd.getChangeId());
        if (change == null) {
            throw new ServiceException("变更申请不存在或已删除");
        }
        FePartnerPurchaseOrder po = requireOrder(change.getPoId());
        if (!PartnerOrderChangeStatusEnum.PENDING.getCode().equals(change.getStatus())) {
            throw new ServiceException("该变更已是「" + PartnerOrderChangeStatusEnum.labelOf(change.getStatus())
                    + "」，不能重复审批");
        }
        change.setApprover(defaultApplicant());
        if (!Boolean.TRUE.equals(cmd.getApproved())) {
            change.setStatus(PartnerOrderChangeStatusEnum.REJECTED.getCode());
            stampUpdate(change);
            if (changeRepository.update(change) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            return "变更申请已驳回，订单 " + po.getPoNo() + " 保持原状";
        }
        String type = change.getType();
        if (PartnerOrderChangeTypeEnum.DELIVERY.getCode().equals(type)) {
            po.setPromisedDate(change.getAfter());
        } else {
            ArrayNode items = readArray(po.getItems());
            if (items.isEmpty()) {
                throw new ServiceException("订单 " + po.getPoNo() + " 没有订单行，无法回写变更");
            }
            BigDecimal after = parseChangeNumber(change.getAfter());
            ObjectNode first = (ObjectNode) items.get(0);
            if (PartnerOrderChangeTypeEnum.QTY.getCode().equals(type)) {
                first.put("qty", after);
            } else {
                first.put("unitPrice", after);
            }
            first.put("amount", FulfillmentCalc.toAmount(first.path("qty").decimalValue(),
                    first.path("unitPrice").decimalValue()));
            po.setItems(items.toString());
            po.setTotalAmount(sumAmount(items));
        }
        change.setStatus(PartnerOrderChangeStatusEnum.APPROVED.getCode());
        stampUpdate(change);
        if (changeRepository.update(change) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        stampUpdate(po);
        if (orderRepository.update(po) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "变更已通过，订单 " + po.getPoNo() + " 的" + PartnerOrderChangeTypeEnum.labelOf(type) + "已回写";
    }

    // ==================== 通用桥接：采购订单 ====================

    @Override
    public PageResult<PartnerPurchaseOrderBriefDTO> pageOrderBrief(int pageNum, int pageSize, FePartnerPurchaseOrderQuery query) {
        PageResult<FePartnerPurchaseOrder> page = pageOrder(pageNum, pageSize, query);
        Map<Long, String> names = new HashMap<>();
        List<PartnerPurchaseOrderBriefDTO> rows = new ArrayList<>();
        for (FePartnerPurchaseOrder po : page.getRows()) {
            resolvePartnerName(names, po.getPartnerId());
            PartnerPurchaseOrderBriefDTO dto = new PartnerPurchaseOrderBriefDTO();
            dto.setId(String.valueOf(po.getId()));
            dto.setPoNo(po.getPoNo());
            dto.setSupplier(names.getOrDefault(po.getPartnerId(), ""));
            dto.setAmount(po.getTotalAmount());
            dto.setStatus(bridgeOrderStatus(po.getStatus()));
            dto.setOrderDate(po.getOrderDate());
            dto.setDeliveryDate(po.getPromisedDate());
            dto.setItems(readArray(po.getItems()).size());
            rows.add(dto);
        }
        return PageResult.of(rows, page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    // ==================== 私有辅助 ====================

    private FePartnerPurchaseOrder requireOrder(Long id) {
        FePartnerPurchaseOrder po = orderRepository.selectById(id);
        if (po == null) {
            throw new ServiceException("采购订单不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(po.getId(), po.getOwnerId(), po.getDeptId(), "采购订单");
        return po;
    }

    private FePartnerAsn requireAsn(Long id) {
        FePartnerAsn asn = asnRepository.selectById(id);
        if (asn == null) {
            throw new ServiceException("ASN 不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(asn.getId(), asn.getOwnerId(), asn.getDeptId(), "ASN");
        return asn;
    }

    private FePartnerQualityCheck requireQc(Long id) {
        FePartnerQualityCheck qc = qcRepository.selectById(id);
        if (qc == null) {
            throw new ServiceException("质检记录不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(qc.getId(), qc.getOwnerId(), qc.getDeptId(), "质检记录");
        return qc;
    }

    private void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private ArrayNode buildOrderItems(PartnerOrderCmd cmd) {
        ArrayNode array = objectMapper.createArrayNode();
        List<PartnerOrderCmd.Item> source = new ArrayList<>();
        if (cmd.getItems() != null && !cmd.getItems().isEmpty()) {
            source.addAll(cmd.getItems());
        } else {
            PartnerOrderCmd.Item single = new PartnerOrderCmd.Item();
            single.setProduct(cmd.getProduct());
            single.setName(cmd.getProduct());
            single.setSku(cmd.getSku());
            single.setQty(cmd.getQty());
            single.setUnitPrice(cmd.getUnitPrice());
            source.add(single);
        }
        for (PartnerOrderCmd.Item item : source) {
            String product = firstNonBlank(item.getProduct(), item.getName());
            BigDecimal unitPrice = item.getUnitPrice() != null ? item.getUnitPrice() : item.getPrice();
            if (StringUtils.isBlank(product)) {
                throw new ServiceException("请填写物料名称");
            }
            if (StringUtils.isBlank(item.getSku())) {
                throw new ServiceException("请填写物料 SKU");
            }
            if (item.getQty() == null || item.getQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("采购数量必须大于 0");
            }
            if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("单价不能为负数");
            }
            ObjectNode node = objectMapper.createObjectNode();
            node.put("product", product);
            node.put("sku", item.getSku());
            node.put("qty", item.getQty());
            node.put("unitPrice", unitPrice);
            node.put("amount", FulfillmentCalc.toAmount(item.getQty(), unitPrice));
            array.add(node);
        }
        return array;
    }

    private ArrayNode buildAsnItems(PartnerAsnCmd cmd) {
        if (cmd.getItems() == null || cmd.getItems().isEmpty()) {
            throw new ServiceException("请填写发运行");
        }
        ArrayNode array = objectMapper.createArrayNode();
        for (PartnerAsnCmd.Item item : cmd.getItems()) {
            if (StringUtils.isBlank(item.getSku())) {
                throw new ServiceException("请填写发运物料 SKU");
            }
            if (item.getQty() == null || item.getQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("发运数量必须大于 0");
            }
            ObjectNode node = objectMapper.createObjectNode();
            node.put("sku", item.getSku());
            node.put("qty", item.getQty());
            node.put("batch", item.getBatch() == null ? "" : item.getBatch());
            array.add(node);
        }
        return array;
    }

    private BigDecimal sumAmount(ArrayNode items) {
        double total = 0D;
        for (JsonNode item : items) {
            total += item.path("amount").asDouble(0);
        }
        return round4(total);
    }

    private ArrayNode readArray(String json) {
        if (StringUtils.isBlank(json)) {
            return objectMapper.createArrayNode();
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node != null && node.isArray()) {
                return (ArrayNode) node;
            }
        } catch (Exception e) {
            log.warn("明细 JSON 解析失败，按空数组处理：{}", e.getMessage());
        }
        return objectMapper.createArrayNode();
    }

    private BigDecimal qcPassRate(FePartnerQualityCheck qc) {
        double inspected = qc.getInspectedQty() == null ? 0D : qc.getInspectedQty().doubleValue();
        double defect = qc.getDefectQty() == null ? 0D : qc.getDefectQty().doubleValue();
        if (inspected <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return round4((inspected - defect) / inspected);
    }

    private String genNo(String prefix, int existingCount) {
        return prefix + String.format("%03d", existingCount + 1);
    }

    private String resolveBefore(FePartnerPurchaseOrder po, PartnerOrderChangeCmd cmd, String type) {
        if (StringUtils.isNotBlank(cmd.getBefore())) {
            return cmd.getBefore();
        }
        if (PartnerOrderChangeTypeEnum.DELIVERY.getCode().equals(type)) {
            return po.getPromisedDate();
        }
        ArrayNode items = readArray(po.getItems());
        if (items.isEmpty()) {
            return "";
        }
        ObjectNode first = (ObjectNode) items.get(0);
        if (PartnerOrderChangeTypeEnum.QTY.getCode().equals(type)) {
            return trimNum(first.path("qty").decimalValue());
        }
        return trimNum(first.path("unitPrice").decimalValue());
    }

    private BigDecimal parseChangeNumber(String value) {
        try {
            BigDecimal num = new BigDecimal(value.trim());
            if (num.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("变更后的数值无效，变更未回写订单");
            }
            return num;
        } catch (NumberFormatException e) {
            throw new ServiceException("变更后的数值无效，变更未回写订单");
        }
    }

    private String defaultApplicant() {
        String nick = PartnerAudit.nickName();
        return StringUtils.isBlank(nick) ? "当前用户" : nick;
    }

    private String trimNum(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    private String firstNonBlank(String a, String b) {
        return StringUtils.isNotBlank(a) ? a : b;
    }

    private String firstBatch(String itemsJson) {
        ArrayNode items = readArray(itemsJson);
        if (items.isEmpty()) {
            return "";
        }
        return items.get(0).path("batch").asText("");
    }

    private String firstMaterial(FePartnerPurchaseOrder po) {
        if (po == null) {
            return "";
        }
        ArrayNode items = readArray(po.getItems());
        if (items.isEmpty()) {
            return "";
        }
        return items.get(0).path("product").asText("");
    }

    private void resolvePartnerName(Map<Long, String> names, Long partnerId) {
        if (partnerId == null || names.containsKey(partnerId)) {
            return;
        }
        FePartner partner = partnerRepository.selectById(partnerId);
        names.put(partnerId, partner == null ? "" : partner.getName());
    }

    private String bridgeOrderStatus(String status) {
        if (PartnerOrderStatusEnum.DRAFT.getCode().equals(status)) {
            return "pending";
        }
        if (PartnerOrderStatusEnum.CONFIRMED.getCode().equals(status)
                || PartnerOrderStatusEnum.PRODUCING.getCode().equals(status)
                || PartnerOrderStatusEnum.SHIPPED.getCode().equals(status)) {
            return "confirmed";
        }
        if (PartnerOrderStatusEnum.PARTIAL_RECEIVED.getCode().equals(status)) {
            return "partial";
        }
        if (PartnerOrderStatusEnum.RECEIVED.getCode().equals(status)) {
            return "completed";
        }
        return "closed";
    }

    private String bridgeDeliveryStatus(String status) {
        if (PartnerAsnStatusEnum.IN_TRANSIT.getCode().equals(status)) {
            return "shipped";
        }
        if (PartnerAsnStatusEnum.ARRIVED.getCode().equals(status)) {
            return "inspecting";
        }
        if (PartnerAsnStatusEnum.RECEIVED.getCode().equals(status)) {
            return "accepted";
        }
        return "rejected";
    }

    private String bridgeQcResult(String result) {
        if (PartnerQcResultEnum.PASS.getCode().equals(result)) {
            return "pass";
        }
        if (PartnerQcResultEnum.CONDITIONAL.getCode().equals(result)) {
            return "concession";
        }
        return "reject";
    }

    private BigDecimal round4(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP);
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private void fillOwner(FePartnerPurchaseOrder po, PartnerOrderCmd cmd) {
        po.setOwnerId(cmd.getOwnerId() != null ? cmd.getOwnerId() : PartnerAudit.userId());
        po.setDeptId(cmd.getDeptId() != null ? cmd.getDeptId() : PartnerAudit.deptId());
        po.setOwnerName(StringUtils.isNotBlank(cmd.getOwnerName()) ? cmd.getOwnerName() : PartnerAudit.nickName());
        po.setDeptName(StringUtils.isNotBlank(cmd.getDeptName()) ? cmd.getDeptName() : PartnerAudit.deptName());
    }

    private void inheritOwner(FePartnerDeliveryMilestone ms, FePartnerPurchaseOrder po) {
        ms.setOwnerId(po.getOwnerId());
        ms.setOwnerName(po.getOwnerName());
        ms.setDeptId(po.getDeptId());
        ms.setDeptName(po.getDeptName());
    }

    private void inheritOwner(FePartnerAsn asn, FePartnerPurchaseOrder po) {
        asn.setOwnerId(po.getOwnerId());
        asn.setOwnerName(po.getOwnerName());
        asn.setDeptId(po.getDeptId());
        asn.setDeptName(po.getDeptName());
    }

    private void inheritOwner(FePartnerQualityCheck qc, FePartnerAsn asn) {
        qc.setOwnerId(asn.getOwnerId());
        qc.setOwnerName(asn.getOwnerName());
        qc.setDeptId(asn.getDeptId());
        qc.setDeptName(asn.getDeptName());
    }

    private void inheritOwner(FePartnerOrderChange change, FePartnerPurchaseOrder po) {
        change.setOwnerId(po.getOwnerId());
        change.setOwnerName(po.getOwnerName());
        change.setDeptId(po.getDeptId());
        change.setDeptName(po.getDeptName());
    }

    private void stampCreate(FePartnerPurchaseOrder e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPurchaseOrder e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerDeliveryMilestone e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerDeliveryMilestone e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerAsn e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerAsn e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerQualityCheck e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerQualityCheck e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerOrderChange e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerOrderChange e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}
package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerAsnCmd;
import org.flowengine.partner.application.cmd.PartnerAsnReceiveCmd;
import org.flowengine.partner.application.cmd.PartnerMilestoneCmd;
import org.flowengine.partner.application.cmd.PartnerOrderChangeCmd;
import org.flowengine.partner.application.cmd.PartnerOrderChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerOrderCmd;
import org.flowengine.partner.application.cmd.PartnerOrderConfirmCmd;
import org.flowengine.partner.application.cmd.PartnerQcCmd;
import org.flowengine.partner.application.dto.PartnerPurchaseOrderBriefDTO;
import org.flowengine.partner.application.dto.PartnerQualityCheckBriefDTO;
import org.flowengine.partner.application.service.impl.FePartnerFulfillmentServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.domain.entity.FePartnerDeliveryMilestone;
import org.flowengine.partner.domain.entity.FePartnerOrderChange;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.flowengine.partner.domain.query.FePartnerAsnQuery;
import org.flowengine.partner.domain.query.FePartnerDeliveryMilestoneQuery;
import org.flowengine.partner.domain.query.FePartnerOrderChangeQuery;
import org.flowengine.partner.domain.query.FePartnerPurchaseOrderQuery;
import org.flowengine.partner.domain.query.FePartnerQualityCheckQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerAsnRepository;
import org.flowengine.partner.domain.repository.FePartnerDeliveryMilestoneRepository;
import org.flowengine.partner.domain.repository.FePartnerOrderChangeRepository;
import org.flowengine.partner.domain.repository.FePartnerPurchaseOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerQualityCheckRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 履约域应用服务契约口径测试（契约 02 卷 §2.0–§2.3 + 附录 A.100.3 / A.21–A.23）。
 * 仓储用内存 fake，登录态用 mockStatic(LoginHelper)，不起 Spring、不碰数据库。
 * 钉住：建单默认值与行金额折算、确认状态机与自动里程碑、收货进度回写与上限、
 * 质检三态文案与拒收副作用、变更申请/审批回写、version 纪律、owner 档范围守卫、桥接投影。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerFulfillmentServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final Long SUP_A = 9001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FakeOrderRepository orderRepo = new FakeOrderRepository();
    private final FakeMilestoneRepository milestoneRepo = new FakeMilestoneRepository();
    private final FakeAsnRepository asnRepo = new FakeAsnRepository();
    private final FakeQcRepository qcRepo = new FakeQcRepository();
    private final FakeChangeRepository changeRepo = new FakeChangeRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerFulfillmentServiceImpl service =
            new FePartnerFulfillmentServiceImpl(orderRepo, milestoneRepo, asnRepo, qcRepo, changeRepo, partnerRepo);

    // ==================== 建单 ====================

    @Test
    void 建单_草稿默认值_版本1_行金额折算() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "甲方轴承");
            Long id = service.createOrder(orderCmd(SUP_A, "100", "5"));
            FePartnerPurchaseOrder saved = orderRepo.selectById(id);
            assertNotNull(saved);
            assertEquals("draft", saved.getStatus());
            assertEquals(1, saved.getVersion());
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getChangeCount());
            assertEquals(ME, saved.getOwnerId());
            assertEquals("采购部·周敏", saved.getBuyer());
            assertEquals("未登记收货地址", saved.getDeliveryAddress());
            assertEquals(new BigDecimal("0.0500"), saved.getTotalAmount(), "100×5/10000=0.05 万元");
            assertTrue(saved.getPoNo().startsWith("PO2026"));
            assertTrue(saved.getItems().contains("\"product\":\"轴承\""));
            assertTrue(saved.getItems().contains("\"amount\":0.05"));
        }
    }

    @Test
    void 建单_单条demo形状_兼容product与unitPrice() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerOrderCmd cmd = new PartnerOrderCmd();
            cmd.setPartnerId(SUP_A);
            cmd.setPromiseDate("2026-12-31");
            cmd.setProduct("电机");
            cmd.setSku("M-001");
            cmd.setQty(new BigDecimal("200"));
            cmd.setUnitPrice(new BigDecimal("10"));
            Long id = service.createOrder(cmd);
            FePartnerPurchaseOrder saved = orderRepo.selectById(id);
            assertEquals(new BigDecimal("0.2000"), saved.getTotalAmount(), "200×10/10000=0.2 万元");
            assertTrue(saved.getItems().contains("\"product\":\"电机\""));
        }
    }

    @Test
    void 建单_校验_供应商必选() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerOrderCmd cmd = orderCmd(null, "100", "5");
            assertEquals("请选择供应商伙伴", assertThrows(ServiceException.class, () -> service.createOrder(cmd)).getMessage());
        }
    }

    @Test
    void 建单_校验_承诺交期必填() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerOrderCmd cmd = orderCmd(SUP_A, "100", "5");
            cmd.setPromisedDate(null);
            cmd.setPromiseDate(null);
            assertEquals("请填写承诺交期", assertThrows(ServiceException.class, () -> service.createOrder(cmd)).getMessage());
        }
    }

    @Test
    void 建单_校验_数量与单价() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("采购数量必须大于 0",
                    assertThrows(ServiceException.class, () -> service.createOrder(orderCmd(SUP_A, "0", "5"))).getMessage());
            assertEquals("单价不能为负数",
                    assertThrows(ServiceException.class, () -> service.createOrder(orderCmd(SUP_A, "100", "-1"))).getMessage());
        }
    }

    // ==================== 确认 ====================

    @Test
    void 确认订单_草稿转确认_自动落订单确认里程碑() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createOrder(orderCmd(SUP_A, "100", "5"));
            PartnerOrderConfirmCmd cmd = new PartnerOrderConfirmCmd();
            cmd.setPoId(id);
            service.confirmOrder(cmd);
            assertEquals("confirmed", orderRepo.selectById(id).getStatus());
            List<FePartnerDeliveryMilestone> ms = milestoneRepo.selectByPoId(id);
            assertEquals(1, ms.size());
            assertEquals("订单确认", ms.get(0).getName());
            assertEquals("done", ms.get(0).getStatus());
            assertEquals("采购部·周敏", ms.get(0).getOwner());
        }
    }

    @Test
    void 确认订单_非草稿拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createOrder(orderCmd(SUP_A, "100", "5"));
            PartnerOrderConfirmCmd cmd = new PartnerOrderConfirmCmd();
            cmd.setPoId(id);
            service.confirmOrder(cmd);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.confirmOrder(cmd));
            assertTrue(ex.getMessage().contains("不能重复确认"));
        }
    }

    // ==================== 里程碑 ====================

    @Test
    void 里程碑_名称与计划日期必填_默认pending() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createOrder(orderCmd(SUP_A, "100", "5"));
            PartnerMilestoneCmd bad = new PartnerMilestoneCmd();
            bad.setPoId(id);
            assertEquals("请填写里程碑名称", assertThrows(ServiceException.class, () -> service.addMilestone(bad)).getMessage());
            PartnerMilestoneCmd cmd = new PartnerMilestoneCmd();
            cmd.setPoId(id);
            cmd.setName("备料完成");
            cmd.setPlanDate("2026-12-01");
            Long msId = service.addMilestone(cmd);
            FePartnerDeliveryMilestone ms = milestoneRepo.selectById(msId);
            assertEquals("pending", ms.getStatus());
            assertEquals("采购部·周敏", ms.getOwner());
            assertNull(ms.getActualDate());
        }
    }

    // ==================== ASN 与收货 ====================

    @Test
    void 建ASN_默认在途_供应商随订单() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            FePartnerAsn asn = asnRepo.selectById(asnId);
            assertEquals("in_transit", asn.getStatus());
            assertEquals(SUP_A, asn.getPartnerId());
            assertTrue(asn.getAsnNo().startsWith("ASN2026"));
            assertEquals(ME, asn.getOwnerId());
        }
    }

    @Test
    void 收货_部分收货_订单转部分收货() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            confirm(poId);
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            service.receiveAsn(receiveCmd(asnId, "60"));
            assertEquals("received", asnRepo.selectById(asnId).getStatus());
            assertEquals("partial_received", orderRepo.selectById(poId).getStatus());
        }
    }

    @Test
    void 收货_足量收货_订单转已收货并落收货日期() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            confirm(poId);
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            service.receiveAsn(receiveCmd(asnId, "100"));
            FePartnerPurchaseOrder po = orderRepo.selectById(poId);
            assertEquals("received", po.getStatus());
            assertNotNull(po.getReceivedDate());
        }
    }

    @Test
    void 收货_超过发运数量拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            confirm(poId);
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            ServiceException ex = assertThrows(ServiceException.class, () -> service.receiveAsn(receiveCmd(asnId, "120")));
            assertTrue(ex.getMessage().contains("超过 ASN"));
        }
    }

    @Test
    void 收货_数量非正拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            confirm(poId);
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            assertEquals("收货数量必须大于 0",
                    assertThrows(ServiceException.class, () -> service.receiveAsn(receiveCmd(asnId, "0"))).getMessage());
        }
    }

    @Test
    void 收货_草稿订单未生效拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            ServiceException ex = assertThrows(ServiceException.class, () -> service.receiveAsn(receiveCmd(asnId, "50")));
            assertTrue(ex.getMessage().contains("未生效"));
        }
    }

    @Test
    void 收货_已拒收ASN拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            confirm(poId);
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            service.finishQc(qcCmd(asnId, "fail", false));
            ServiceException ex = assertThrows(ServiceException.class, () -> service.receiveAsn(receiveCmd(asnId, "50")));
            assertTrue(ex.getMessage().contains("已拒收"));
        }
    }

    // ==================== 质检 ====================

    @Test
    void 质检_合格_登记文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            String msg = service.finishQc(qcCmd(asnId, "pass", false));
            assertTrue(msg.contains("质检结论已登记"));
            assertEquals("in_transit", asnRepo.selectById(asnId).getStatus());
        }
    }

    @Test
    void 质检_不合格不让步_ASN拒收并文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            String msg = service.finishQc(qcCmd(asnId, "fail", false));
            assertTrue(msg.contains("检验不合格，已拒收"));
            assertEquals("rejected", asnRepo.selectById(asnId).getStatus());
        }
    }

    @Test
    void 质检_让步接收_留痕文案_ASN不拒收() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            PartnerQcCmd cmd = qcCmd(asnId, "fail", true);
            cmd.setConcessionReason("轻微划痕不影响装配");
            String msg = service.finishQc(cmd);
            assertTrue(msg.contains("让步接收已留痕"));
            assertEquals("in_transit", asnRepo.selectById(asnId).getStatus());
        }
    }

    @Test
    void 质检_让步无理由拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            PartnerQcCmd cmd = qcCmd(asnId, "conditional", true);
            assertEquals("让步接收必须填写让步理由，否则无法留痕",
                    assertThrows(ServiceException.class, () -> service.finishQc(cmd)).getMessage());
        }
    }

    @Test
    void 质检_不合格数量越界拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            PartnerQcCmd cmd = qcCmd(asnId, "pass", false);
            cmd.setDefectQty(new BigDecimal("200"));
            assertEquals("不合格数量必须在 0 与检验数量之间",
                    assertThrows(ServiceException.class, () -> service.finishQc(cmd)).getMessage());
        }
    }

    // ==================== 变更 ====================

    @Test
    void 申请变更_挂起_变更次数加1_before自动取交期() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            PartnerOrderChangeCmd cmd = new PartnerOrderChangeCmd();
            cmd.setPoId(poId);
            cmd.setType("delivery");
            cmd.setAfter("2027-01-15");
            cmd.setReason("供应商产能调整");
            Long changeId = service.applyChange(cmd);
            FePartnerOrderChange change = changeRepo.selectById(changeId);
            assertEquals("pending", change.getStatus());
            assertEquals("2026-12-31", change.getBefore());
            assertEquals("测试员", change.getApplicant());
            assertEquals(1, orderRepo.selectById(poId).getChangeCount());
        }
    }

    @Test
    void 申请变更_已关闭订单拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            FePartnerPurchaseOrder po = orderRepo.selectById(poId);
            po.setStatus("closed");
            orderRepo.update(po);
            PartnerOrderChangeCmd cmd = new PartnerOrderChangeCmd();
            cmd.setPoId(poId);
            cmd.setType("qty");
            cmd.setAfter("200");
            cmd.setReason("追加");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.applyChange(cmd));
            assertTrue(ex.getMessage().contains("不能再申请变更"));
        }
    }

    @Test
    void 审批变更_通过交期_回写承诺交期() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long changeId = applyDeliveryChange(poId, "2027-01-15");
            String msg = service.reviewChange(reviewCmd(changeId, true));
            assertTrue(msg.contains("变更已通过"));
            assertEquals("2027-01-15", orderRepo.selectById(poId).getPromisedDate());
            assertEquals("approved", changeRepo.selectById(changeId).getStatus());
        }
    }

    @Test
    void 审批变更_通过数量_回写首行并重算总额() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            PartnerOrderChangeCmd cmd = new PartnerOrderChangeCmd();
            cmd.setPoId(poId);
            cmd.setType("qty");
            cmd.setAfter("200");
            cmd.setReason("追加");
            Long changeId = service.applyChange(cmd);
            String msg = service.reviewChange(reviewCmd(changeId, true));
            assertTrue(msg.contains("数量"));
            FePartnerPurchaseOrder po = orderRepo.selectById(poId);
            assertEquals(new BigDecimal("0.1000"), po.getTotalAmount(), "200×5/10000=0.1 万元");
            assertTrue(po.getItems().contains("\"qty\":200"));
        }
    }

    @Test
    void 审批变更_驳回_订单保持原状() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long changeId = applyDeliveryChange(poId, "2027-01-15");
            String msg = service.reviewChange(reviewCmd(changeId, false));
            assertTrue(msg.contains("已驳回"));
            assertEquals("2026-12-31", orderRepo.selectById(poId).getPromisedDate());
            assertEquals("rejected", changeRepo.selectById(changeId).getStatus());
        }
    }

    @Test
    void 审批变更_重复审批拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long changeId = applyDeliveryChange(poId, "2027-01-15");
            service.reviewChange(reviewCmd(changeId, true));
            ServiceException ex = assertThrows(ServiceException.class, () -> service.reviewChange(reviewCmd(changeId, true)));
            assertTrue(ex.getMessage().contains("不能重复审批"));
        }
    }

    @Test
    void 审批变更_数值无效拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            PartnerOrderChangeCmd cmd = new PartnerOrderChangeCmd();
            cmd.setPoId(poId);
            cmd.setType("qty");
            cmd.setAfter("abc");
            cmd.setReason("追加");
            Long changeId = service.applyChange(cmd);
            assertEquals("变更后的数值无效，变更未回写订单",
                    assertThrows(ServiceException.class, () -> service.reviewChange(reviewCmd(changeId, true))).getMessage());
        }
    }

    // ==================== version 与范围守卫 ====================

    @Test
    void 更新订单_version不符冲突() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createOrder(orderCmd(SUP_A, "100", "5"));
            PartnerOrderCmd cmd = orderCmd(SUP_A, "100", "5");
            cmd.setId(id);
            cmd.setVersion(99);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.updateOrder(cmd)).getMessage());
        }
    }

    @Test
    void 范围守卫_他人订单拒绝() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id = service.createOrder(orderCmd(SUP_A, "100", "5"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detailOrder(id));
            assertTrue(ex.getMessage().contains("没有权限"));
        }
    }

    @Test
    void 删除订单_级联逻辑删子资源() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            confirm(poId);
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            service.finishQc(qcCmd(asnId, "pass", false));
            service.removeOrder(List.of(poId));
            assertNull(orderRepo.selectById(poId));
            assertTrue(milestoneRepo.selectByPoId(poId).isEmpty());
            assertTrue(asnRepo.selectByPoId(poId).isEmpty());
            assertTrue(qcRepo.selectByPoId(poId).isEmpty());
        }
    }

    // ==================== 桥接投影 ====================

    @Test
    void 桥接采购订单_状态映射_供应商名_行数() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "甲方轴承");
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            confirm(poId);
            PageResult<PartnerPurchaseOrderBriefDTO> page =
                    service.pageOrderBrief(1, 10, new FePartnerPurchaseOrderQuery());
            assertEquals(1, page.getRows().size());
            PartnerPurchaseOrderBriefDTO dto = page.getRows().get(0);
            assertEquals("confirmed", dto.getStatus());
            assertEquals("甲方轴承", dto.getSupplier());
            assertEquals(1, dto.getItems());
            assertEquals(new BigDecimal("0.0500"), dto.getAmount());
        }
    }

    @Test
    void 桥接质检_合格率_qcNo按id合成_结论映射() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createOrder(orderCmd(SUP_A, "100", "5"));
            Long asnId = service.createAsn(asnCmd(poId, "100"));
            PartnerQcCmd cmd = qcCmd(asnId, "pass", false);
            cmd.setInspectedQty(new BigDecimal("100"));
            cmd.setDefectQty(new BigDecimal("10"));
            service.finishQc(cmd);
            PageResult<PartnerQualityCheckBriefDTO> page =
                    service.pageQcBrief(1, 10, new FePartnerQualityCheckQuery());
            PartnerQualityCheckBriefDTO dto = page.getRows().get(0);
            assertEquals(new BigDecimal("0.9000"), dto.getPassRate());
            assertEquals("pass", dto.getResult());
            assertTrue(dto.getQcNo().startsWith("QC"));
            assertEquals("轴承", dto.getMaterial());
        }
    }

    @Test
    void 分页_pageSize上限500() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.createOrder(orderCmd(SUP_A, "100", "5"));
            service.pageOrder(1, 9999, new FePartnerPurchaseOrderQuery());
            assertEquals(500, orderRepo.lastPageSize);
        }
    }

    // ==================== 命令构造器 ====================

    private static PartnerOrderCmd orderCmd(Long partnerId, String qty, String price) {
        PartnerOrderCmd cmd = new PartnerOrderCmd();
        cmd.setPartnerId(partnerId);
        cmd.setPromisedDate("2026-12-31");
        PartnerOrderCmd.Item item = new PartnerOrderCmd.Item();
        item.setName("轴承");
        item.setSku("B-001");
        item.setQty(new BigDecimal(qty));
        item.setPrice(new BigDecimal(price));
        cmd.setItems(List.of(item));
        return cmd;
    }

    private static PartnerAsnCmd asnCmd(Long poId, String qty) {
        PartnerAsnCmd cmd = new PartnerAsnCmd();
        cmd.setPoId(poId);
        cmd.setShipDate("2026-12-20");
        cmd.setEta("2026-12-25");
        PartnerAsnCmd.Item item = new PartnerAsnCmd.Item();
        item.setSku("B-001");
        item.setQty(new BigDecimal(qty));
        item.setBatch("BATCH-01");
        cmd.setItems(List.of(item));
        return cmd;
    }

    private static PartnerAsnReceiveCmd receiveCmd(Long asnId, String qty) {
        PartnerAsnReceiveCmd cmd = new PartnerAsnReceiveCmd();
        cmd.setAsnId(asnId);
        cmd.setReceivedQty(new BigDecimal(qty));
        return cmd;
    }

    private static PartnerQcCmd qcCmd(Long asnId, String result, boolean concession) {
        PartnerQcCmd cmd = new PartnerQcCmd();
        cmd.setAsnId(asnId);
        cmd.setCheckType("外观");
        cmd.setResult(result);
        cmd.setInspectedQty(new BigDecimal("100"));
        cmd.setDefectQty(new BigDecimal("0"));
        cmd.setConclusion("检验完成");
        cmd.setInspector("质检员");
        cmd.setConcession(concession);
        return cmd;
    }

    private static PartnerOrderChangeReviewCmd reviewCmd(Long changeId, boolean approved) {
        PartnerOrderChangeReviewCmd cmd = new PartnerOrderChangeReviewCmd();
        cmd.setChangeId(changeId);
        cmd.setApproved(approved);
        return cmd;
    }

    private void confirm(Long poId) {
        PartnerOrderConfirmCmd cmd = new PartnerOrderConfirmCmd();
        cmd.setPoId(poId);
        service.confirmOrder(cmd);
    }

    private Long applyDeliveryChange(Long poId, String after) {
        PartnerOrderChangeCmd cmd = new PartnerOrderChangeCmd();
        cmd.setPoId(poId);
        cmd.setType("delivery");
        cmd.setAfter(after);
        cmd.setReason("供应商产能调整");
        return service.applyChange(cmd);
    }

    private static MockedStatic<LoginHelper> loginAs(Long userId, Long deptId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getDeptId).thenReturn(deptId);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    // ==================== 内存仓储 fake ====================

    private static final class FakeOrderRepository implements FePartnerPurchaseOrderRepository {
        private final Map<Long, FePartnerPurchaseOrder> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        int lastPageSize;

        @Override
        public PageResult<FePartnerPurchaseOrder> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                       String poNo, Long partnerId, String status, String buyer,
                                                       String sort, String orderDirection) {
            this.lastPageSize = pageSize;
            List<FePartnerPurchaseOrder> alive = new ArrayList<>();
            for (FePartnerPurchaseOrder o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerPurchaseOrder selectById(Long id) {
            FePartnerPurchaseOrder o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public int countByPoNo(String poNo) {
            int c = 0;
            for (FePartnerPurchaseOrder o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && (poNo == null || poNo.equals(o.getPoNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerPurchaseOrder entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerPurchaseOrder entity) {
            FePartnerPurchaseOrder stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPurchaseOrder next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerPurchaseOrder o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerPurchaseOrder copy(FePartnerPurchaseOrder s) {
            FePartnerPurchaseOrder d = new FePartnerPurchaseOrder();
            d.setId(s.getId());
            d.setPoNo(s.getPoNo());
            d.setPartnerId(s.getPartnerId());
            d.setRfqId(s.getRfqId());
            d.setItems(s.getItems());
            d.setStatus(s.getStatus());
            d.setOrderDate(s.getOrderDate());
            d.setPromisedDate(s.getPromisedDate());
            d.setReceivedDate(s.getReceivedDate());
            d.setBuyer(s.getBuyer());
            d.setTotalAmount(s.getTotalAmount());
            d.setDeliveryAddress(s.getDeliveryAddress());
            d.setChangeCount(s.getChangeCount());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    private static final class FakeMilestoneRepository implements FePartnerDeliveryMilestoneRepository {
        private final Map<Long, FePartnerDeliveryMilestone> rows = new LinkedHashMap<>();
        private long idSeq = 2000L;

        @Override
        public PageResult<FePartnerDeliveryMilestone> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                           Long poId, String status, String name,
                                                           String sort, String orderDirection) {
            return PageResult.of(selectByPoId(poId), selectByPoId(poId).size(), pageNum, pageSize);
        }

        @Override
        public List<FePartnerDeliveryMilestone> selectByPoId(Long poId) {
            List<FePartnerDeliveryMilestone> list = new ArrayList<>();
            for (FePartnerDeliveryMilestone m : rows.values()) {
                if (!"1".equals(m.getDelFlag()) && Objects.equals(m.getPoId(), poId)) {
                    list.add(copy(m));
                }
            }
            return list;
        }

        @Override
        public FePartnerDeliveryMilestone selectById(Long id) {
            FePartnerDeliveryMilestone m = rows.get(id);
            return m == null || "1".equals(m.getDelFlag()) ? null : copy(m);
        }

        @Override
        public Long insert(FePartnerDeliveryMilestone entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerDeliveryMilestone entity) {
            FePartnerDeliveryMilestone stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerDeliveryMilestone next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerDeliveryMilestone m = rows.get(id);
                if (m != null && !"1".equals(m.getDelFlag())) {
                    m.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public int deleteByPoId(Long poId) {
            int c = 0;
            for (FePartnerDeliveryMilestone m : rows.values()) {
                if (!"1".equals(m.getDelFlag()) && Objects.equals(m.getPoId(), poId)) {
                    m.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerDeliveryMilestone copy(FePartnerDeliveryMilestone s) {
            FePartnerDeliveryMilestone d = new FePartnerDeliveryMilestone();
            d.setId(s.getId());
            d.setPoId(s.getPoId());
            d.setName(s.getName());
            d.setPlanDate(s.getPlanDate());
            d.setActualDate(s.getActualDate());
            d.setStatus(s.getStatus());
            d.setOwner(s.getOwner());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    private static final class FakeAsnRepository implements FePartnerAsnRepository {
        private final Map<Long, FePartnerAsn> rows = new LinkedHashMap<>();
        private long idSeq = 3000L;

        @Override
        public PageResult<FePartnerAsn> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                             String asnNo, Long poId, Long partnerId, String status,
                                             String sort, String orderDirection) {
            List<FePartnerAsn> alive = new ArrayList<>();
            for (FePartnerAsn a : rows.values()) {
                if ("1".equals(a.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(a.getOwnerId())) {
                    continue;
                }
                if (poId != null && !poId.equals(a.getPoId())) {
                    continue;
                }
                alive.add(copy(a));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public List<FePartnerAsn> selectByPoId(Long poId) {
            List<FePartnerAsn> list = new ArrayList<>();
            for (FePartnerAsn a : rows.values()) {
                if (!"1".equals(a.getDelFlag()) && Objects.equals(a.getPoId(), poId)) {
                    list.add(copy(a));
                }
            }
            return list;
        }

        @Override
        public FePartnerAsn selectById(Long id) {
            FePartnerAsn a = rows.get(id);
            return a == null || "1".equals(a.getDelFlag()) ? null : copy(a);
        }

        @Override
        public int countByAsnNo(String asnNo) {
            int c = 0;
            for (FePartnerAsn a : rows.values()) {
                if (!"1".equals(a.getDelFlag()) && (asnNo == null || asnNo.equals(a.getAsnNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerAsn entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerAsn entity) {
            FePartnerAsn stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerAsn next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerAsn a = rows.get(id);
                if (a != null && !"1".equals(a.getDelFlag())) {
                    a.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public int deleteByPoId(Long poId) {
            int c = 0;
            for (FePartnerAsn a : rows.values()) {
                if (!"1".equals(a.getDelFlag()) && Objects.equals(a.getPoId(), poId)) {
                    a.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerAsn copy(FePartnerAsn s) {
            FePartnerAsn d = new FePartnerAsn();
            d.setId(s.getId());
            d.setAsnNo(s.getAsnNo());
            d.setPoId(s.getPoId());
            d.setPartnerId(s.getPartnerId());
            d.setShipDate(s.getShipDate());
            d.setEta(s.getEta());
            d.setItems(s.getItems());
            d.setStatus(s.getStatus());
            d.setReceivedQty(s.getReceivedQty());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    private static final class FakeQcRepository implements FePartnerQualityCheckRepository {
        private final Map<Long, FePartnerQualityCheck> rows = new LinkedHashMap<>();
        private long idSeq = 4000L;

        @Override
        public PageResult<FePartnerQualityCheck> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                      Long poId, Long asnId, Long partnerId, String result,
                                                      String sort, String orderDirection) {
            List<FePartnerQualityCheck> alive = new ArrayList<>();
            for (FePartnerQualityCheck q : rows.values()) {
                if ("1".equals(q.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(q.getOwnerId())) {
                    continue;
                }
                alive.add(copy(q));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public List<FePartnerQualityCheck> selectByPoId(Long poId) {
            List<FePartnerQualityCheck> list = new ArrayList<>();
            for (FePartnerQualityCheck q : rows.values()) {
                if (!"1".equals(q.getDelFlag()) && Objects.equals(q.getPoId(), poId)) {
                    list.add(copy(q));
                }
            }
            return list;
        }

        @Override
        public List<FePartnerQualityCheck> selectByAsnId(Long asnId) {
            List<FePartnerQualityCheck> list = new ArrayList<>();
            for (FePartnerQualityCheck q : rows.values()) {
                if (!"1".equals(q.getDelFlag()) && Objects.equals(q.getAsnId(), asnId)) {
                    list.add(copy(q));
                }
            }
            return list;
        }

        @Override
        public FePartnerQualityCheck selectById(Long id) {
            FePartnerQualityCheck q = rows.get(id);
            return q == null || "1".equals(q.getDelFlag()) ? null : copy(q);
        }

        @Override
        public Long insert(FePartnerQualityCheck entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerQualityCheck entity) {
            FePartnerQualityCheck stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerQualityCheck next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerQualityCheck q = rows.get(id);
                if (q != null && !"1".equals(q.getDelFlag())) {
                    q.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public int deleteByPoId(Long poId) {
            int c = 0;
            for (FePartnerQualityCheck q : rows.values()) {
                if (!"1".equals(q.getDelFlag()) && Objects.equals(q.getPoId(), poId)) {
                    q.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public int deleteByAsnId(Long asnId) {
            int c = 0;
            for (FePartnerQualityCheck q : rows.values()) {
                if (!"1".equals(q.getDelFlag()) && Objects.equals(q.getAsnId(), asnId)) {
                    q.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerQualityCheck copy(FePartnerQualityCheck s) {
            FePartnerQualityCheck d = new FePartnerQualityCheck();
            d.setId(s.getId());
            d.setAsnId(s.getAsnId());
            d.setPoId(s.getPoId());
            d.setPartnerId(s.getPartnerId());
            d.setCheckType(s.getCheckType());
            d.setResult(s.getResult());
            d.setInspectedQty(s.getInspectedQty());
            d.setDefectQty(s.getDefectQty());
            d.setConclusion(s.getConclusion());
            d.setInspector(s.getInspector());
            d.setCheckedAt(s.getCheckedAt());
            d.setConcession(s.getConcession());
            d.setConcessionReason(s.getConcessionReason());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    private static final class FakeChangeRepository implements FePartnerOrderChangeRepository {
        private final Map<Long, FePartnerOrderChange> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        @Override
        public PageResult<FePartnerOrderChange> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                     Long poId, String type, String status,
                                                     String sort, String orderDirection) {
            List<FePartnerOrderChange> alive = selectByPoId(poId);
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public List<FePartnerOrderChange> selectByPoId(Long poId) {
            List<FePartnerOrderChange> list = new ArrayList<>();
            for (FePartnerOrderChange c : rows.values()) {
                if (!"1".equals(c.getDelFlag()) && Objects.equals(c.getPoId(), poId)) {
                    list.add(copy(c));
                }
            }
            return list;
        }

        @Override
        public FePartnerOrderChange selectById(Long id) {
            FePartnerOrderChange c = rows.get(id);
            return c == null || "1".equals(c.getDelFlag()) ? null : copy(c);
        }

        @Override
        public Long insert(FePartnerOrderChange entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerOrderChange entity) {
            FePartnerOrderChange stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerOrderChange next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerOrderChange ch = rows.get(id);
                if (ch != null && !"1".equals(ch.getDelFlag())) {
                    ch.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public int deleteByPoId(Long poId) {
            int c = 0;
            for (FePartnerOrderChange ch : rows.values()) {
                if (!"1".equals(ch.getDelFlag()) && Objects.equals(ch.getPoId(), poId)) {
                    ch.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerOrderChange copy(FePartnerOrderChange s) {
            FePartnerOrderChange d = new FePartnerOrderChange();
            d.setId(s.getId());
            d.setPoId(s.getPoId());
            d.setType(s.getType());
            d.setBefore(s.getBefore());
            d.setAfter(s.getAfter());
            d.setReason(s.getReason());
            d.setStatus(s.getStatus());
            d.setApplicant(s.getApplicant());
            d.setAppliedAt(s.getAppliedAt());
            d.setApprover(s.getApprover());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    /** 主档 fake：仅桥接投影解析名称用到 selectById，其余方法测试不触及 */
    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();

        void put(Long id, String name) {
            FePartner p = new FePartner();
            p.setId(id);
            p.setName(name);
            p.setShortName(name);
            rows.put(id, p);
        }

        @Override
        public FePartner selectById(Long id) {
            return rows.get(id);
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("测试不触及");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("测试不触及");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("测试不触及");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("测试不触及");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("测试不触及");
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("测试不触及");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("测试不触及");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("测试不触及");
        }
    }
}
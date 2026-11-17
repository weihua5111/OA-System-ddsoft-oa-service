package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerDeductionCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceDiffCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceMatchCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentPayCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentReviewCmd;
import org.flowengine.partner.application.cmd.PartnerSettlementPoCmd;
import org.flowengine.partner.application.cmd.PartnerSettlementReceiptCmd;
import org.flowengine.partner.application.dto.PartnerInvoiceBriefDTO;
import org.flowengine.partner.application.dto.PartnerMatchResultDTO;
import org.flowengine.partner.application.dto.PartnerPaymentBriefDTO;
import org.flowengine.partner.application.dto.PartnerPaymentPlanViewDTO;
import org.flowengine.partner.application.dto.PartnerSettlementMetricsDTO;
import org.flowengine.partner.application.service.impl.FePartnerSettlementServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;
import org.flowengine.partner.domain.entity.FePartnerSettlementReceipt;
import org.flowengine.partner.domain.query.FePartnerInvoiceQuery;
import org.flowengine.partner.domain.query.FePartnerPaymentPlanQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerSettlementPoQuery;
import org.flowengine.partner.domain.query.FePartnerSettlementReceiptQuery;
import org.flowengine.partner.domain.repository.FePartnerInvoiceRepository;
import org.flowengine.partner.domain.repository.FePartnerPaymentPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerSettlementPoRepository;
import org.flowengine.partner.domain.repository.FePartnerSettlementReceiptRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 结算域应用服务契约口径测试（契约 02 卷 §2.4 + §2.1 桥接 + 附录 A.100.2 / A.25 / A.26）。
 * 仓储用内存 fake，登录态用 mockStatic(LoginHelper)，不起 Spring、不碰数据库。
 * 钉住：参考单编号递增（count(null) 缺陷回归）、开票校验链顺序、三单匹配状态机、
 * 差异处理三动作与留痕、抵扣上限、付款申请/复核/确认全链路、owner 档范围守卫、桥接投影。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerSettlementServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final Long SUP_A = 9001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FakeSettlementPoRepository poRepo = new FakeSettlementPoRepository();
    private final FakeSettlementReceiptRepository receiptRepo = new FakeSettlementReceiptRepository();
    private final FakeInvoiceRepository invoiceRepo = new FakeInvoiceRepository();
    private final FakePaymentRepository paymentRepo = new FakePaymentRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerSettlementServiceImpl service =
            new FePartnerSettlementServiceImpl(poRepo, receiptRepo, invoiceRepo, paymentRepo, partnerRepo);

    // ==================== 参考 PO ====================

    @Test
    void 参考PO_自动编号递增_版本1_owner档() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id1 = service.createPo(poCmd(null));
            Long id2 = service.createPo(poCmd(null));
            FePartnerSettlementPo po1 = poRepo.selectById(id1);
            FePartnerSettlementPo po2 = poRepo.selectById(id2);
            assertEquals("SPO2026001", po1.getPoNo());
            assertEquals("SPO2026002", po2.getPoNo(), "countByPoNo(null) 必须统计全部，否则编号永远同号");
            assertEquals(1, po1.getVersion());
            assertEquals("0", po1.getDelFlag());
            assertEquals(ME, po1.getOwnerId());
            assertEquals("测试员", po1.getOwnerName());
            assertEquals(MY_DEPT, po1.getDeptId());
            assertEquals("测试部", po1.getDeptName());
        }
    }

    @Test
    void 参考PO_创建校验() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSettlementPoCmd noPartner = poCmd(null);
            noPartner.setPartnerId(null);
            assertEquals("请选择供应商伙伴", assertThrows(ServiceException.class, () -> service.createPo(noPartner)).getMessage());
            PartnerSettlementPoCmd negQty = poCmd(null);
            negQty.setQty(new BigDecimal("-1"));
            assertEquals("采购数量不能为负", assertThrows(ServiceException.class, () -> service.createPo(negQty)).getMessage());
            PartnerSettlementPoCmd negPrice = poCmd(null);
            negPrice.setUnitPrice(new BigDecimal("-1"));
            assertEquals("采购单价不能为负", assertThrows(ServiceException.class, () -> service.createPo(negPrice)).getMessage());
            PartnerSettlementPoCmd noRate = poCmd(null);
            noRate.setTaxRate(null);
            assertEquals("请填写税率", assertThrows(ServiceException.class, () -> service.createPo(noRate)).getMessage());
        }
    }

    @Test
    void 参考PO_指定单号重复拦截() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.createPo(poCmd("SPO-X"));
            assertEquals("采购订单号 SPO-X 已存在",
                    assertThrows(ServiceException.class, () -> service.createPo(poCmd("SPO-X"))).getMessage());
        }
    }

    @Test
    void 参考PO_更新_version纪律() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createPo(poCmd(null));
            PartnerSettlementPoCmd stale = poCmd(null);
            stale.setId(id);
            stale.setVersion(99);
            stale.setQty(new BigDecimal("20"));
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.updatePo(stale)).getMessage());
            PartnerSettlementPoCmd ok = poCmd(null);
            ok.setId(id);
            ok.setVersion(1);
            ok.setQty(new BigDecimal("20"));
            service.updatePo(ok);
            FePartnerSettlementPo saved = poRepo.selectById(id);
            assertEquals(new BigDecimal("20"), saved.getQty());
            assertEquals(2, saved.getVersion());
        }
    }

    @Test
    void 参考PO_删除_收货单与发票引用守卫() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createPo(poCmd(null));
            String poNo = poRepo.selectById(poId).getPoNo();
            // 无引用可删
            Long freeId = service.createPo(poCmd(null));
            service.removePo(List.of(freeId));
            assertNull(poRepo.selectById(freeId));
            // 收货单引用
            Long receiptId = service.createReceipt(receiptCmd(poNo, null));
            String receiptNo = receiptRepo.selectById(receiptId).getReceiptNo();
            assertEquals("采购订单 " + poNo + " 已有收货单引用，不能删除",
                    assertThrows(ServiceException.class, () -> service.removePo(List.of(poId))).getMessage());
            // 发票引用（收货单仍在）
            Long invId = service.createInvoice(invoiceCmd(poNo, receiptNo));
            assertEquals("收货单 " + receiptNo + " 已有发票引用，不能删除",
                    assertThrows(ServiceException.class, () -> service.removeReceipt(List.of(receiptId))).getMessage());
            // 逐层解除引用后可删
            service.removeInvoice(List.of(invId));
            service.removeReceipt(List.of(receiptId));
            service.removePo(List.of(poId));
            assertNull(poRepo.selectById(poId));
        }
    }

    @Test
    void 参考PO_删除_发票引用防御分支() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createPo(poCmd(null));
            String poNo = poRepo.selectById(poId).getPoNo();
            // 直接种一张引用该 PO 的发票（无收货单行，走发票引用防御分支）
            FePartnerInvoice e = new FePartnerInvoice();
            e.setId(99001L);
            e.setInvoiceNo("INV-GUARD");
            e.setPartnerId(SUP_A);
            e.setPoNo(poNo);
            e.setReceiptNo("SGR-GONE");
            e.setQty(BigDecimal.ONE);
            e.setUnitPrice(BigDecimal.ONE);
            e.setTaxRate(new BigDecimal("0.13"));
            e.setInvoiceDate("2026-11-01");
            e.setTermDays(30);
            e.setStatus("pending");
            e.setDeductions("[]");
            e.setPaymentSuspended(false);
            e.setOwnerId(ME);
            e.setDeptId(MY_DEPT);
            e.setVersion(1);
            e.setDelFlag("0");
            invoiceRepo.rows.put(e.getId(), e);
            assertEquals("采购订单 " + poNo + " 已有发票引用，不能删除",
                    assertThrows(ServiceException.class, () -> service.removePo(List.of(poId))).getMessage());
        }
    }

    @Test
    void 参考PO_越权_403() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id = service.createPo(poCmd(null));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detailPo(id));
            assertEquals("没有权限操作该结算采购订单", ex.getMessage());
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== 参考收货单 ====================

    @Test
    void 参考收货单_PO必须存在_自动编号_归属继承() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSettlementReceiptCmd noPo = receiptCmd(null, null);
            assertEquals("请填写所属采购订单号", assertThrows(ServiceException.class, () -> service.createReceipt(noPo)).getMessage());
            assertEquals("关联 PO NOPE 不存在",
                    assertThrows(ServiceException.class, () -> service.createReceipt(receiptCmd("NOPE", null))).getMessage());
            Long poId = service.createPo(poCmd(null));
            String poNo = poRepo.selectById(poId).getPoNo();
            Long id = service.createReceipt(receiptCmd(poNo, null));
            FePartnerSettlementReceipt saved = receiptRepo.selectById(id);
            assertEquals("SGR2026001", saved.getReceiptNo());
            assertEquals(SUP_A, saved.getPartnerId(), "未显式指定供应商时继承 PO");
            assertEquals(poNo, saved.getPoNo());
        }
    }

    @Test
    void 参考收货单_删除_发票引用守卫() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long poId = service.createPo(poCmd(null));
            String poNo = poRepo.selectById(poId).getPoNo();
            Long receiptId = service.createReceipt(receiptCmd(poNo, null));
            String receiptNo = receiptRepo.selectById(receiptId).getReceiptNo();
            Long invId = service.createInvoice(invoiceCmd(poNo, receiptNo));
            assertEquals("收货单 " + receiptNo + " 已有发票引用，不能删除",
                    assertThrows(ServiceException.class, () -> service.removeReceipt(List.of(receiptId))).getMessage());
            service.removeInvoice(List.of(invId));
            service.removeReceipt(List.of(receiptId));
            assertNull(receiptRepo.selectById(receiptId));
        }
    }

    // ==================== 发票创建 ====================

    @Test
    void 发票创建_默认值与owner档() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            Long id = service.createInvoice(invoiceCmd(ref[0], ref[1]));
            FePartnerInvoice saved = invoiceRepo.selectById(id);
            assertEquals("pending", saved.getStatus());
            assertEquals("[]", saved.getDeductions());
            assertFalse(saved.getPaymentSuspended());
            assertEquals(1, saved.getVersion());
            assertEquals(ME, saved.getOwnerId());
            assertEquals(SUP_A, saved.getPartnerId());
            assertEquals(new BigDecimal("22.60"), org.flowengine.partner.application.support.SettlementCalc.amountWithTax(saved));
        }
    }

    @Test
    void 发票创建_校验链顺序逐条对齐demo() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            // 1 发票号必填
            PartnerInvoiceCmd c1 = invoiceCmd(ref[0], ref[1]);
            c1.setInvoiceNo("  ");
            assertEquals("请填写发票号", assertThrows(ServiceException.class, () -> service.createInvoice(c1)).getMessage());
            // 2 重复发票号
            service.createInvoice(invoiceCmd(ref[0], ref[1]));
            assertEquals("发票号 INV-T1 已存在，重复发票号不可入账",
                    assertThrows(ServiceException.class, () -> service.createInvoice(invoiceCmd(ref[0], ref[1]))).getMessage());
            // 3 供应商必选
            PartnerInvoiceCmd c3 = invoiceCmd(ref[0], ref[1]);
            c3.setInvoiceNo("INV-T2");
            c3.setSupplierId(null);
            assertEquals("请选择供应商", assertThrows(ServiceException.class, () -> service.createInvoice(c3)).getMessage());
            // 4 PO 不存在
            PartnerInvoiceCmd c4 = invoiceCmd("NOPE", ref[1]);
            c4.setInvoiceNo("INV-T3");
            assertEquals("关联 PO NOPE 不存在", assertThrows(ServiceException.class, () -> service.createInvoice(c4)).getMessage());
            // 5 收货单不存在
            PartnerInvoiceCmd c5 = invoiceCmd(ref[0], "NOPE");
            c5.setInvoiceNo("INV-T4");
            assertEquals("收货单 NOPE 不存在", assertThrows(ServiceException.class, () -> service.createInvoice(c5)).getMessage());
            // 6 三单归属不一致
            Long otherPoId = service.createPo(poCmd(null));
            String otherPoNo = poRepo.selectById(otherPoId).getPoNo();
            PartnerInvoiceCmd c6 = invoiceCmd(otherPoNo, ref[1]);
            c6.setInvoiceNo("INV-T5");
            assertEquals("收货单 " + ref[1] + " 不属于 PO " + otherPoNo + "，三单归属不一致",
                    assertThrows(ServiceException.class, () -> service.createInvoice(c6)).getMessage());
            // 7 数量单价非负
            PartnerInvoiceCmd c7 = invoiceCmd(ref[0], ref[1]);
            c7.setInvoiceNo("INV-T6");
            c7.setQty(new BigDecimal("-1"));
            assertEquals("开票数量与单价不能为负", assertThrows(ServiceException.class, () -> service.createInvoice(c7)).getMessage());
            // 8 税率区间
            PartnerInvoiceCmd c8 = invoiceCmd(ref[0], ref[1]);
            c8.setInvoiceNo("INV-T7");
            c8.setTaxRate(new BigDecimal("0.2"));
            assertEquals("税率须在 0 ~ 0.13 之间", assertThrows(ServiceException.class, () -> service.createInvoice(c8)).getMessage());
            // 9 税率档位
            PartnerInvoiceCmd c9 = invoiceCmd(ref[0], ref[1]);
            c9.setInvoiceNo("INV-T8");
            c9.setTaxRate(new BigDecimal("0.05"));
            assertEquals("税率不在法定税率档位内，请重新选择", assertThrows(ServiceException.class, () -> service.createInvoice(c9)).getMessage());
            // 10 开票日期必填
            PartnerInvoiceCmd c10 = invoiceCmd(ref[0], ref[1]);
            c10.setInvoiceNo("INV-T9");
            c10.setInvoiceDate(null);
            assertEquals("请填写开票日期", assertThrows(ServiceException.class, () -> service.createInvoice(c10)).getMessage());
            // 11 账期非负
            PartnerInvoiceCmd c11 = invoiceCmd(ref[0], ref[1]);
            c11.setInvoiceNo("INV-T10");
            c11.setTermDays(-1);
            assertEquals("账期天数不能为负", assertThrows(ServiceException.class, () -> service.createInvoice(c11)).getMessage());
        }
    }

    @Test
    void 发票创建_partnerId与price双命名兼容() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            PartnerInvoiceCmd cmd = invoiceCmd(ref[0], ref[1]);
            cmd.setSupplierId(null);
            cmd.setPartnerId(SUP_A);
            cmd.setUnitPrice(null);
            cmd.setPrice(new BigDecimal("2"));
            Long id = service.createInvoice(cmd);
            assertEquals(new BigDecimal("2"), invoiceRepo.selectById(id).getUnitPrice());
        }
    }

    // ==================== 发票修改/删除 ====================

    @Test
    void 发票修改_仅待匹配可改_改号排除自身查重() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            Long id = service.createInvoice(invoiceCmd(ref[0], ref[1]));
            // 待匹配可改，改回自身发票号不触发查重
            PartnerInvoiceCmd ok = invoiceCmd(ref[0], ref[1]);
            ok.setId(id);
            ok.setVersion(1);
            ok.setRemark("改装备注");
            service.updateInvoice(ok);
            assertEquals("改装备注", invoiceRepo.selectById(id).getRemark());
            // 改成已存在的他人发票号 ⇒ 拦截
            Long id2 = service.createInvoice(invoiceCmd(ref[0], ref[1], "INV-T2"));
            PartnerInvoiceCmd dup = invoiceCmd(ref[0], ref[1]);
            dup.setId(id);
            dup.setVersion(2);
            dup.setInvoiceNo("INV-T2");
            assertEquals("发票号 INV-T2 已存在，重复发票号不可入账",
                    assertThrows(ServiceException.class, () -> service.updateInvoice(dup)).getMessage());
            // 匹配后不可改
            match(id2);
            PartnerInvoiceCmd locked = invoiceCmd(ref[0], ref[1]);
            locked.setId(id2);
            locked.setVersion(2);
            assertEquals("仅「待匹配」的发票可修改基础信息",
                    assertThrows(ServiceException.class, () -> service.updateInvoice(locked)).getMessage());
        }
    }

    @Test
    void 发票删除_已付款与已有申请守卫() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            // 待匹配无申请 ⇒ 可删
            String[] ref = seedReference();
            Long freeId = service.createInvoice(invoiceCmd(ref[0], ref[1]));
            service.removeInvoice(List.of(freeId));
            assertNull(invoiceRepo.selectById(freeId));
            // 已有在途申请 ⇒ 拦截
            Long postedId = seedPostedInvoice();
            Long reqId = applyPayment(postedId);
            FePartnerInvoice posted = invoiceRepo.selectById(postedId);
            assertEquals("发票 " + posted.getInvoiceNo() + " 已有付款申请，不能删除",
                    assertThrows(ServiceException.class, () -> service.removeInvoice(List.of(postedId))).getMessage());
            // 已付款 ⇒ 拦截
            review(reqId, "同意");
            pay(reqId, "已付");
            assertEquals("已付款发票不能删除",
                    assertThrows(ServiceException.class, () -> service.removeInvoice(List.of(postedId))).getMessage());
        }
    }

    @Test
    void 发票_越权_403() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            id = service.createInvoice(invoiceCmd(ref[0], ref[1]));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detailInvoice(id));
            assertEquals("没有权限操作该发票", ex.getMessage());
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== 三单匹配 ====================

    @Test
    void 三单匹配_一致转matched并留痕() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            Long id = service.createInvoice(invoiceCmd(ref[0], ref[1]));
            PartnerMatchResultDTO result = match(id);
            assertFalse(result.getHasDiff());
            FePartnerInvoice saved = invoiceRepo.selectById(id);
            assertEquals("matched", saved.getStatus());
            assertEquals("match", saved.getHandleAction());
            assertEquals("测试员", saved.getHandledBy());
            assertEquals(LocalDate.now().toString(), saved.getHandledAt());
        }
    }

    @Test
    void 三单匹配_差异转diff不留痕() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            PartnerInvoiceCmd cmd = invoiceCmd(ref[0], ref[1]);
            cmd.setQty(new BigDecimal("12"));
            Long id = service.createInvoice(cmd);
            PartnerMatchResultDTO result = match(id);
            assertTrue(result.getHasDiff());
            assertEquals(new BigDecimal("2.0000"), result.getQtyDiff());
            FePartnerInvoice saved = invoiceRepo.selectById(id);
            assertEquals("diff", saved.getStatus());
            assertNull(saved.getHandledBy());
            assertNull(saved.getHandledAt());
        }
    }

    // ==================== 差异处理 ====================

    @Test
    void 差异处理_状态守卫与必填项() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            Long pendingId = service.createInvoice(invoiceCmd(ref[0], ref[1]));
            assertEquals("仅「差异待处理」的发票可做差异处理",
                    assertThrows(ServiceException.class, () -> service.resolveInvoiceDiff(diffCmd(pendingId, "post"))).getMessage());
            Long diffId = seedDiffInvoice();
            PartnerInvoiceDiffCmd noHandler = diffCmd(diffId, "post");
            noHandler.setHandler(" ");
            assertEquals("请填写处理人", assertThrows(ServiceException.class, () -> service.resolveInvoiceDiff(noHandler)).getMessage());
            PartnerInvoiceDiffCmd noNote = diffCmd(diffId, "post");
            noNote.setNote(null);
            noNote.setRemark(null);
            assertEquals("请填写处理说明", assertThrows(ServiceException.class, () -> service.resolveInvoiceDiff(noNote)).getMessage());
            assertEquals("请选择差异处理动作",
                    assertThrows(ServiceException.class, () -> service.resolveInvoiceDiff(diffCmd(diffId, "bogus"))).getMessage());
        }
    }

    @Test
    void 差异处理_退回供应商并作废() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = seedDiffInvoice();
            String msg = service.resolveInvoiceDiff(diffCmd(id, "return"));
            FePartnerInvoice saved = invoiceRepo.selectById(id);
            assertEquals("发票 " + saved.getInvoiceNo() + " 已退回供应商并作废", msg);
            assertEquals("returned", saved.getStatus());
            assertFalse(saved.getPaymentSuspended());
            assertEquals("return", saved.getHandleAction());
            assertEquals("财务·吴桐", saved.getHandledBy());
            assertTrue(saved.getRemark().startsWith("税率开错"));
            assertTrue(saved.getRemark().contains("（财务·吴桐 " + LocalDate.now() + "）"));
        }
    }

    @Test
    void 差异处理_补票挂账付款挂起() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = seedDiffInvoice();
            String msg = service.resolveInvoiceDiff(diffCmd(id, "supplement"));
            FePartnerInvoice saved = invoiceRepo.selectById(id);
            assertEquals("发票 " + saved.getInvoiceNo() + " 已补票挂账，付款挂起至补票完成", msg);
            assertEquals("posted", saved.getStatus());
            assertTrue(saved.getPaymentSuspended());
        }
    }

    @Test
    void 差异处理_挂账允许按净额付款() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = seedDiffInvoice();
            String msg = service.resolveInvoiceDiff(diffCmd(id, "post"));
            FePartnerInvoice saved = invoiceRepo.selectById(id);
            assertEquals("发票 " + saved.getInvoiceNo() + " 差异已挂账，允许按净额付款", msg);
            assertEquals("posted", saved.getStatus());
            assertFalse(saved.getPaymentSuspended());
        }
    }

    // ==================== 抵扣项 ====================

    @Test
    void 抵扣项_更新净额文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = seedPostedInvoice(); // qty 12 × 2 × 1.13 = 27.12
            String msg = service.updateDeductions(deductionCmd(id, "quality", "2.12"));
            assertEquals("抵扣项已更新，净额 25.00 万元", msg);
            assertTrue(invoiceRepo.selectById(id).getDeductions().contains("\"type\":\"quality\""));
        }
    }

    @Test
    void 抵扣项_已付款_负数_超上限守卫() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long postedId = seedPostedInvoice();
            assertEquals("抵扣金额不能为负",
                    assertThrows(ServiceException.class, () -> service.updateDeductions(deductionCmd(postedId, "quality", "-1"))).getMessage());
            assertEquals("抵扣合计 30 万元超过含税应付 27.12 万元",
                    assertThrows(ServiceException.class, () -> service.updateDeductions(deductionCmd(postedId, "quality", "30"))).getMessage());
            Long reqId = applyPayment(postedId);
            review(reqId, "同意");
            pay(reqId, "已付");
            assertEquals("已付款发票不能修改抵扣项",
                    assertThrows(ServiceException.class, () -> service.updateDeductions(deductionCmd(postedId, "quality", "1"))).getMessage());
        }
    }

    // ==================== 付款申请/复核/确认 ====================

    @Test
    void 付款申请_仅已挂账_挂起拦截() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String[] ref = seedReference();
            Long pendingId = service.createInvoice(invoiceCmd(ref[0], ref[1]));
            assertEquals("只有已挂账的发票才能申请付款",
                    assertThrows(ServiceException.class, () -> applyPayment(pendingId)).getMessage());
            Long diffId = seedDiffInvoice();
            service.resolveInvoiceDiff(diffCmd(diffId, "supplement"));
            assertEquals("该发票因补票挂起了付款，请先完成补票再申请",
                    assertThrows(ServiceException.class, () -> applyPayment(diffId)).getMessage());
        }
    }

    @Test
    void 付款申请_在途拦截与净额为零拦截() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long postedId = seedPostedInvoice();
            applyPayment(postedId);
            FePartnerInvoice inv = invoiceRepo.selectById(postedId);
            assertEquals("发票 " + inv.getInvoiceNo() + " 已有在途付款申请，不能重复提交",
                    assertThrows(ServiceException.class, () -> applyPayment(postedId)).getMessage());
            // 抵扣到净额为 0
            Long zeroId = seedPostedInvoice("INV-ZERO");
            service.updateDeductions(deductionCmd(zeroId, "rebate", "27.12"));
            assertEquals("抵扣后净额不大于 0，无需付款",
                    assertThrows(ServiceException.class, () -> applyPayment(zeroId)).getMessage());
        }
    }

    @Test
    void 付款申请_默认值_轨迹与归属继承() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "甲方轴承");
            Long postedId = seedPostedInvoice();
            Long reqId = applyPayment(postedId);
            FePartnerPaymentPlan req = paymentRepo.selectById(reqId);
            assertEquals(new BigDecimal("27.12"), req.getAmount(), "金额按净额而非入参 amount");
            assertEquals("cash", req.getMethod());
            assertEquals("approving", req.getStatus());
            assertEquals("测试员", req.getAppliedBy());
            assertEquals(LocalDate.now().toString(), req.getAppliedAt());
            assertEquals(ME, req.getOwnerId(), "归属随发票继承");
            assertTrue(req.getTrail().contains("\"stage\":\"申请\""));
            assertTrue(req.getTrail().contains("甲方轴承 发票 INV-POSTED 申请付款"));
        }
    }

    @Test
    void 付款申请_方式校验与plan兼容() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long postedId = seedPostedInvoice();
            PartnerPaymentCmd bad = new PartnerPaymentCmd();
            bad.setInvoiceId(postedId);
            bad.setMethod("bitcoin");
            assertEquals("付款方式不正确", assertThrows(ServiceException.class, () -> service.applyPayment(bad)).getMessage());
            PartnerPaymentCmd planNote = new PartnerPaymentCmd();
            planNote.setInvoiceId(postedId);
            planNote.setPlan("note");
            Long reqId = service.applyPayment(planNote);
            assertEquals("note", paymentRepo.selectById(reqId).getMethod());
        }
    }

    @Test
    void 复核_守卫与批准留痕() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long postedId = seedPostedInvoice();
            Long reqId = applyPayment(postedId);
            PartnerPaymentReviewCmd noOpinion = new PartnerPaymentReviewCmd();
            noOpinion.setRequestId(reqId);
            assertEquals("请填写复核意见", assertThrows(ServiceException.class, () -> service.reviewPayment(noOpinion)).getMessage());
            // id 兼容口径
            PartnerPaymentReviewCmd byId = new PartnerPaymentReviewCmd();
            byId.setId(reqId);
            byId.setOpinion("同意付款");
            assertEquals("付款申请已批准，可执行付款", service.reviewPayment(byId));
            FePartnerPaymentPlan req = paymentRepo.selectById(reqId);
            assertEquals("approved", req.getStatus());
            assertTrue(req.getTrail().contains("\"stage\":\"财务复核\""));
            assertEquals("仅审批中的付款申请可复核",
                    assertThrows(ServiceException.class, () -> service.reviewPayment(byId)).getMessage());
        }
    }

    @Test
    void 付款确认_守卫_回写发票paid() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long postedId = seedPostedInvoice();
            Long reqId = applyPayment(postedId);
            PartnerPaymentPayCmd early = new PartnerPaymentPayCmd();
            early.setRequestId(reqId);
            early.setOpinion("直接付");
            assertEquals("未批准的付款申请不能付款，请先完成财务复核",
                    assertThrows(ServiceException.class, () -> service.confirmPayment(early)).getMessage());
            review(reqId, "同意");
            PartnerPaymentPayCmd noOpinion = new PartnerPaymentPayCmd();
            noOpinion.setRequestId(reqId);
            assertEquals("请填写付款确认意见", assertThrows(ServiceException.class, () -> service.confirmPayment(noOpinion)).getMessage());
            assertEquals("付款已完成，金额 27.12 万元", pay(reqId, "网银已付"));
            FePartnerPaymentPlan req = paymentRepo.selectById(reqId);
            assertEquals("paid", req.getStatus());
            assertTrue(req.getTrail().contains("\"stage\":\"付款确认\""));
            assertEquals("paid", invoiceRepo.selectById(postedId).getStatus());
        }
    }

    @Test
    void 付款_越权_403() {
        Long reqId;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            reqId = applyPayment(seedPostedInvoice());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detailPayment(reqId));
            assertEquals("没有权限操作该付款申请", ex.getMessage());
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== 派生视图 ====================

    @Test
    void 付款计划_仅已挂账与已付款() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            seedInvoiceWithStatus("pending", "INV-P1");
            seedInvoiceWithStatus("posted", "INV-P2");
            seedInvoiceWithStatus("paid", "INV-P3");
            seedInvoiceWithStatus("diff", "INV-P4");
            PageResult<PartnerPaymentPlanViewDTO> page = service.pagePaymentPlan(1, 10, new FePartnerInvoiceQuery());
            assertEquals(2, page.getTotal());
            Map<String, String> statusByNo = new LinkedHashMap<>();
            for (PartnerPaymentPlanViewDTO row : page.getRows()) {
                statusByNo.put(row.getInvoiceNo(), row.getStatus());
            }
            assertEquals("unpaid", statusByNo.get("INV-P2"));
            // demo 口径：计划状态以申请为准，paid 发票无申请记录时仍为 unpaid
            assertEquals("unpaid", statusByNo.get("INV-P3"));
        }
    }

    @Test
    void 指标_scope收敛只统计我的() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            seedInvoiceWithStatus("pending", "INV-M1");
            seedInvoiceWithStatus("diff", "INV-M2");
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            seedInvoiceWithStatus("pending", "INV-M3");
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSettlementMetricsDTO m = service.metrics(null);
            assertEquals(2, m.getInvoiceCount());
            assertEquals(1, m.getPendingMatchCount());
            assertEquals(1, m.getDiffCount());
        }
    }

    @Test
    void 分页_pageSize上限500() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.pageInvoice(1, 9999, new FePartnerInvoiceQuery());
            assertEquals(500, invoiceRepo.lastPageSize);
        }
    }

    // ==================== 通用桥接投影 ====================

    @Test
    void 桥接发票_简形投影与三单标记() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "甲方轴承");
            String[] ref = seedReference();
            Long id = service.createInvoice(invoiceCmd(ref[0], ref[1]));
            PageResult<PartnerInvoiceBriefDTO> page = service.pageInvoiceBrief(1, 10, new FePartnerInvoiceQuery());
            assertEquals(1, page.getTotal());
            PartnerInvoiceBriefDTO row = page.getRows().get(0);
            assertEquals(String.valueOf(id), row.getId());
            assertEquals("INV-T1", row.getInvNo());
            assertEquals(ref[1], row.getRecNo());
            assertEquals("甲方轴承", row.getSupplier());
            assertEquals(new BigDecimal("22.60"), row.getAmount());
            assertEquals("registered", row.getStatus());
            assertTrue(row.getPoOk());
            assertTrue(row.getReceiptOk());
            assertTrue(row.getInvoiceOk());
            // 差异发票 ⇒ mismatched
            PartnerInvoiceCmd cmd = invoiceCmd(ref[0], ref[1], "INV-DIFF");
            cmd.setQty(new BigDecimal("12"));
            Long diffId = service.createInvoice(cmd);
            match(diffId);
            FePartnerInvoiceQuery q = new FePartnerInvoiceQuery();
            q.setInvoiceNo("INV-DIFF");
            PartnerInvoiceBriefDTO diffRow = service.pageInvoiceBrief(1, 10, q).getRows().get(0);
            assertEquals("mismatched", diffRow.getStatus());
            assertFalse(diffRow.getReceiptOk());
            assertFalse(diffRow.getInvoiceOk());
        }
    }

    @Test
    void 桥接付款_计划基投影_有无申请两态() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "甲方轴承");
            Long postedId = seedPostedInvoice();
            // 无申请 ⇒ planned，id=发票 id，金额=净额
            PageResult<PartnerPaymentBriefDTO> planned = service.pagePaymentBrief(1, 10, new FePartnerPaymentPlanQuery());
            assertEquals(1, planned.getTotal());
            PartnerPaymentBriefDTO row = planned.getRows().get(0);
            assertEquals(String.valueOf(postedId), row.getId());
            assertEquals("planned", row.getStatus());
            assertEquals(new BigDecimal("27.12"), row.getAmount());
            assertEquals("PAY" + postedId, row.getPayNo());
            assertEquals("月结30", row.getTerms());
            assertEquals("甲方轴承", row.getSupplier());
            // 有申请 ⇒ applied，id=申请 id
            Long reqId = applyPayment(postedId);
            PartnerPaymentBriefDTO applied = service.pagePaymentBrief(1, 10, new FePartnerPaymentPlanQuery()).getRows().get(0);
            assertEquals(String.valueOf(reqId), applied.getId());
            assertEquals("applied", applied.getStatus());
            // detail：申请 id 与发票 id 都能取到
            assertEquals("applied", service.detailPaymentBrief(reqId).getStatus());
            assertEquals("applied", service.detailPaymentBrief(postedId).getStatus());
        }
    }

    @Test
    void 桥接付款详情_不存在与无计划() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("付款记录不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.detailPaymentBrief(123456789L)).getMessage());
            String[] ref = seedReference();
            Long pendingId = service.createInvoice(invoiceCmd(ref[0], ref[1]));
            assertEquals("该发票尚无付款计划",
                    assertThrows(ServiceException.class, () -> service.detailPaymentBrief(pendingId)).getMessage());
        }
    }

    // ==================== 测试辅助 ====================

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

    private PartnerSettlementPoCmd poCmd(String poNo) {
        PartnerSettlementPoCmd cmd = new PartnerSettlementPoCmd();
        cmd.setPoNo(poNo);
        cmd.setPartnerId(SUP_A);
        cmd.setItemName("轴承");
        cmd.setQty(new BigDecimal("10"));
        cmd.setUnitPrice(new BigDecimal("2"));
        cmd.setTaxRate(new BigDecimal("0.13"));
        cmd.setPoDate("2026-10-01");
        return cmd;
    }

    private PartnerSettlementReceiptCmd receiptCmd(String poNo, String receiptNo) {
        PartnerSettlementReceiptCmd cmd = new PartnerSettlementReceiptCmd();
        cmd.setPoNo(poNo);
        cmd.setReceiptNo(receiptNo);
        cmd.setQty(new BigDecimal("10"));
        cmd.setUnitPrice(new BigDecimal("2"));
        cmd.setReceiptDate("2026-10-10");
        cmd.setWarehouse("一号仓");
        return cmd;
    }

    private PartnerInvoiceCmd invoiceCmd(String poNo, String receiptNo) {
        return invoiceCmd(poNo, receiptNo, "INV-T1");
    }

    private PartnerInvoiceCmd invoiceCmd(String poNo, String receiptNo, String invoiceNo) {
        PartnerInvoiceCmd cmd = new PartnerInvoiceCmd();
        cmd.setInvoiceNo(invoiceNo);
        cmd.setSupplierId(SUP_A);
        cmd.setPoNo(poNo);
        cmd.setReceiptNo(receiptNo);
        cmd.setQty(new BigDecimal("10"));
        cmd.setUnitPrice(new BigDecimal("2"));
        cmd.setTaxRate(new BigDecimal("0.13"));
        cmd.setInvoiceDate("2026-11-01");
        cmd.setTermDays(30);
        return cmd;
    }

    /** 建一套一致的参考 PO + 收货单，返回 [poNo, receiptNo] */
    private String[] seedReference() {
        Long poId = service.createPo(poCmd(null));
        String poNo = poRepo.selectById(poId).getPoNo();
        Long receiptId = service.createReceipt(receiptCmd(poNo, null));
        return new String[]{poNo, receiptRepo.selectById(receiptId).getReceiptNo()};
    }

    private String receiptNoOf(Long receiptId) {
        return receiptRepo.selectById(receiptId).getReceiptNo();
    }

    private PartnerMatchResultDTO match(Long invoiceId) {
        PartnerInvoiceMatchCmd cmd = new PartnerInvoiceMatchCmd();
        cmd.setInvoiceId(invoiceId);
        return service.matchInvoice(cmd);
    }

    /** 数量差异发票（12 vs 收货 10）⇒ 匹配后为 diff */
    private Long seedDiffInvoice() {
        String[] ref = seedReference();
        PartnerInvoiceCmd cmd = invoiceCmd(ref[0], ref[1], "INV-DIFF-" + System.nanoTime());
        cmd.setQty(new BigDecimal("12"));
        Long id = service.createInvoice(cmd);
        match(id);
        return id;
    }

    /** 差异挂账后的已挂账发票：qty 12 × 2 × 1.13 = 27.12 万元 */
    private Long seedPostedInvoice() {
        return seedPostedInvoice("INV-POSTED");
    }

    private Long seedPostedInvoice(String invoiceNo) {
        String[] ref = seedReference();
        PartnerInvoiceCmd cmd = invoiceCmd(ref[0], ref[1], invoiceNo);
        cmd.setQty(new BigDecimal("12"));
        Long id = service.createInvoice(cmd);
        match(id);
        service.resolveInvoiceDiff(diffCmd(id, "post"));
        return id;
    }

    private PartnerInvoiceDiffCmd diffCmd(Long invoiceId, String action) {
        PartnerInvoiceDiffCmd cmd = new PartnerInvoiceDiffCmd();
        cmd.setInvoiceId(invoiceId);
        cmd.setAction(action);
        cmd.setHandler("财务·吴桐");
        cmd.setNote("税率开错");
        return cmd;
    }

    private PartnerDeductionCmd deductionCmd(Long invoiceId, String type, String amount) {
        PartnerDeductionCmd cmd = new PartnerDeductionCmd();
        cmd.setInvoiceId(invoiceId);
        PartnerDeductionCmd.Deduction d = new PartnerDeductionCmd.Deduction();
        d.setType(type);
        d.setAmount(new BigDecimal(amount));
        d.setNote("测试抵扣");
        List<PartnerDeductionCmd.Deduction> list = new ArrayList<>();
        list.add(d);
        cmd.setDeductions(list);
        return cmd;
    }

    private Long applyPayment(Long invoiceId) {
        PartnerPaymentCmd cmd = new PartnerPaymentCmd();
        cmd.setInvoiceId(invoiceId);
        cmd.setAmount(new BigDecimal("999"));
        return service.applyPayment(cmd);
    }

    private void review(Long requestId, String opinion) {
        PartnerPaymentReviewCmd cmd = new PartnerPaymentReviewCmd();
        cmd.setRequestId(requestId);
        cmd.setOpinion(opinion);
        service.reviewPayment(cmd);
    }

    private String pay(Long requestId, String opinion) {
        PartnerPaymentPayCmd cmd = new PartnerPaymentPayCmd();
        cmd.setRequestId(requestId);
        cmd.setOpinion(opinion);
        return service.confirmPayment(cmd);
    }

    /** 直接按状态种一张发票（派生视图测试用，不走业务链路）；归属取当前 mock 登录态 */
    private Long seedInvoiceWithStatus(String status, String invoiceNo) {
        FePartnerInvoice e = new FePartnerInvoice();
        e.setId(90000L + invoiceRepo.rows.size());
        e.setInvoiceNo(invoiceNo);
        e.setPartnerId(SUP_A);
        e.setPoNo("SPO-REF");
        e.setReceiptNo("SGR-REF");
        e.setQty(new BigDecimal("10"));
        e.setUnitPrice(new BigDecimal("2"));
        e.setTaxRate(new BigDecimal("0.13"));
        e.setInvoiceDate("2026-11-01");
        e.setTermDays(30);
        e.setStatus(status);
        e.setDeductions("[]");
        e.setPaymentSuspended(false);
        e.setOwnerId(LoginHelper.getUserId());
        e.setOwnerName(LoginHelper.getNickName());
        e.setDeptId(LoginHelper.getDeptId());
        e.setDeptName(LoginHelper.getDeptName());
        e.setVersion(1);
        e.setDelFlag("0");
        invoiceRepo.rows.put(e.getId(), e);
        return e.getId();
    }

    // ==================== 内存仓储 fake ====================

    private static final class FakeSettlementPoRepository implements FePartnerSettlementPoRepository {
        private final Map<Long, FePartnerSettlementPo> rows = new LinkedHashMap<>();

        @Override
        public PageResult<FePartnerSettlementPo> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                      String poNo, Long partnerId, String sort, String orderDirection) {
            List<FePartnerSettlementPo> alive = new ArrayList<>();
            for (FePartnerSettlementPo o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                if (poNo != null && !poNo.equals(o.getPoNo())) {
                    continue;
                }
                if (partnerId != null && !partnerId.equals(o.getPartnerId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerSettlementPo selectById(Long id) {
            FePartnerSettlementPo o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public FePartnerSettlementPo selectByPoNo(String poNo) {
            for (FePartnerSettlementPo o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(poNo, o.getPoNo())) {
                    return copy(o);
                }
            }
            return null;
        }

        @Override
        public int countByPoNo(String poNo) {
            int c = 0;
            for (FePartnerSettlementPo o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && (poNo == null || poNo.equals(o.getPoNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerSettlementPo entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerSettlementPo entity) {
            FePartnerSettlementPo stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerSettlementPo next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerSettlementPo o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerSettlementPo copy(FePartnerSettlementPo s) {
            FePartnerSettlementPo d = new FePartnerSettlementPo();
            d.setId(s.getId());
            d.setPoNo(s.getPoNo());
            d.setPartnerId(s.getPartnerId());
            d.setItemName(s.getItemName());
            d.setQty(s.getQty());
            d.setUnitPrice(s.getUnitPrice());
            d.setTaxRate(s.getTaxRate());
            d.setPoDate(s.getPoDate());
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

    private static final class FakeSettlementReceiptRepository implements FePartnerSettlementReceiptRepository {
        private final Map<Long, FePartnerSettlementReceipt> rows = new LinkedHashMap<>();

        @Override
        public PageResult<FePartnerSettlementReceipt> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                           String receiptNo, String poNo, Long partnerId,
                                                           String sort, String orderDirection) {
            List<FePartnerSettlementReceipt> alive = new ArrayList<>();
            for (FePartnerSettlementReceipt o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                if (receiptNo != null && !receiptNo.equals(o.getReceiptNo())) {
                    continue;
                }
                if (poNo != null && !poNo.equals(o.getPoNo())) {
                    continue;
                }
                if (partnerId != null && !partnerId.equals(o.getPartnerId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerSettlementReceipt selectById(Long id) {
            FePartnerSettlementReceipt o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public FePartnerSettlementReceipt selectByReceiptNo(String receiptNo) {
            for (FePartnerSettlementReceipt o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(receiptNo, o.getReceiptNo())) {
                    return copy(o);
                }
            }
            return null;
        }

        @Override
        public int countByReceiptNo(String receiptNo) {
            int c = 0;
            for (FePartnerSettlementReceipt o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && (receiptNo == null || receiptNo.equals(o.getReceiptNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerSettlementReceipt entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerSettlementReceipt entity) {
            FePartnerSettlementReceipt stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerSettlementReceipt next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerSettlementReceipt o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerSettlementReceipt copy(FePartnerSettlementReceipt s) {
            FePartnerSettlementReceipt d = new FePartnerSettlementReceipt();
            d.setId(s.getId());
            d.setReceiptNo(s.getReceiptNo());
            d.setPoNo(s.getPoNo());
            d.setPartnerId(s.getPartnerId());
            d.setQty(s.getQty());
            d.setUnitPrice(s.getUnitPrice());
            d.setReceiptDate(s.getReceiptDate());
            d.setWarehouse(s.getWarehouse());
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

    private static final class FakeInvoiceRepository implements FePartnerInvoiceRepository {
        private final Map<Long, FePartnerInvoice> rows = new LinkedHashMap<>();
        int lastPageSize;

        @Override
        public PageResult<FePartnerInvoice> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 String invoiceNo, Long partnerId, String poNo, String status,
                                                 String sort, String orderDirection) {
            this.lastPageSize = pageSize;
            List<FePartnerInvoice> alive = new ArrayList<>();
            for (FePartnerInvoice o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                if (invoiceNo != null && (o.getInvoiceNo() == null || !o.getInvoiceNo().contains(invoiceNo))) {
                    continue;
                }
                if (partnerId != null && !partnerId.equals(o.getPartnerId())) {
                    continue;
                }
                if (poNo != null && !poNo.equals(o.getPoNo())) {
                    continue;
                }
                if (status != null && !status.equals(o.getStatus())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerInvoice selectById(Long id) {
            FePartnerInvoice o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public int countByInvoiceNo(String invoiceNo) {
            int c = 0;
            for (FePartnerInvoice o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && (invoiceNo == null || invoiceNo.equals(o.getInvoiceNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public List<FePartnerInvoice> selectByScope(Long ownerId, Long deptId) {
            List<FePartnerInvoice> list = new ArrayList<>();
            for (FePartnerInvoice o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                list.add(copy(o));
            }
            return list;
        }

        @Override
        public Long insert(FePartnerInvoice entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerInvoice entity) {
            FePartnerInvoice stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerInvoice next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerInvoice o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerInvoice copy(FePartnerInvoice s) {
            FePartnerInvoice d = new FePartnerInvoice();
            d.setId(s.getId());
            d.setInvoiceNo(s.getInvoiceNo());
            d.setPartnerId(s.getPartnerId());
            d.setPoNo(s.getPoNo());
            d.setReceiptNo(s.getReceiptNo());
            d.setQty(s.getQty());
            d.setUnitPrice(s.getUnitPrice());
            d.setTaxRate(s.getTaxRate());
            d.setInvoiceDate(s.getInvoiceDate());
            d.setTermDays(s.getTermDays());
            d.setStatus(s.getStatus());
            d.setDeductions(s.getDeductions());
            d.setPaymentSuspended(s.getPaymentSuspended());
            d.setHandleAction(s.getHandleAction());
            d.setHandledBy(s.getHandledBy());
            d.setHandledAt(s.getHandledAt());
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

    private static final class FakePaymentRepository implements FePartnerPaymentPlanRepository {
        private final Map<Long, FePartnerPaymentPlan> rows = new LinkedHashMap<>();

        @Override
        public PageResult<FePartnerPaymentPlan> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                     Long invoiceId, Long partnerId, String status, String method,
                                                     String sort, String orderDirection) {
            List<FePartnerPaymentPlan> alive = selectByScope(ownerId, deptId);
            alive.removeIf(o -> invoiceId != null && !invoiceId.equals(o.getInvoiceId()));
            alive.removeIf(o -> partnerId != null && !partnerId.equals(o.getPartnerId()));
            alive.removeIf(o -> status != null && !status.equals(o.getStatus()));
            alive.removeIf(o -> method != null && !method.equals(o.getMethod()));
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerPaymentPlan selectById(Long id) {
            FePartnerPaymentPlan o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerPaymentPlan> selectByInvoiceId(Long invoiceId) {
            List<FePartnerPaymentPlan> list = new ArrayList<>();
            for (FePartnerPaymentPlan o : sortedNewestFirst()) {
                if (Objects.equals(invoiceId, o.getInvoiceId())) {
                    list.add(copy(o));
                }
            }
            return list;
        }

        @Override
        public List<FePartnerPaymentPlan> selectByScope(Long ownerId, Long deptId) {
            List<FePartnerPaymentPlan> list = new ArrayList<>();
            for (FePartnerPaymentPlan o : sortedNewestFirst()) {
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                list.add(copy(o));
            }
            return list;
        }

        /** 与真实实现一致：appliedAt desc, id desc（最新在前，putIfAbsent 取最新） */
        private List<FePartnerPaymentPlan> sortedNewestFirst() {
            List<FePartnerPaymentPlan> alive = new ArrayList<>();
            for (FePartnerPaymentPlan o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    alive.add(o);
                }
            }
            alive.sort(Comparator.comparing((FePartnerPaymentPlan o) -> o.getAppliedAt() == null ? "" : o.getAppliedAt())
                    .thenComparing(FePartnerPaymentPlan::getId).reversed());
            return alive;
        }

        @Override
        public Long insert(FePartnerPaymentPlan entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPaymentPlan entity) {
            FePartnerPaymentPlan stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPaymentPlan next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerPaymentPlan o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public int deleteByInvoiceId(Long invoiceId) {
            int c = 0;
            for (FePartnerPaymentPlan o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(invoiceId, o.getInvoiceId())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerPaymentPlan copy(FePartnerPaymentPlan s) {
            FePartnerPaymentPlan d = new FePartnerPaymentPlan();
            d.setId(s.getId());
            d.setInvoiceId(s.getInvoiceId());
            d.setPartnerId(s.getPartnerId());
            d.setAmount(s.getAmount());
            d.setMethod(s.getMethod());
            d.setStatus(s.getStatus());
            d.setAppliedBy(s.getAppliedBy());
            d.setAppliedAt(s.getAppliedAt());
            d.setTrail(s.getTrail());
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
            throw new UnsupportedOperationException("结算测试不需要伙伴分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("结算测试不需要新增伙伴");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("结算测试不需要更新伙伴");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("结算测试不需要删除伙伴");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("结算测试不需要信用代码计数");
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("结算测试不需要伙伴范围 id");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("结算测试不需要批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("结算测试不需要按归属查伙伴");
        }
    }
}
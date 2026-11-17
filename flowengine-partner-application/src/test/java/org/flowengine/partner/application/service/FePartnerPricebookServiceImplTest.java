package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerPriceBindPolicyCmd;
import org.flowengine.partner.application.cmd.PartnerPriceChangeCmd;
import org.flowengine.partner.application.cmd.PartnerPriceChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerPriceItemCmd;
import org.flowengine.partner.application.dto.PartnerPriceConsistencyDTO;
import org.flowengine.partner.application.service.impl.FePartnerPricebookServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceChange;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.entity.FePartnerPriceRebatePolicy;
import org.flowengine.partner.domain.query.FePartnerPriceItemQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceChangeRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceRebatePolicyRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;

/**
 * 价盘应用服务契约口径测试（契约 03 卷 §3.4 专项族 pricebook，真源 demo/pricebook.ts，company 档）。
 * 钉住 create 守卫序/文案（SKU 重复文案用未 trim 原值）、变更审批快照与 pending 查重、
 * 促销四守卫、层级投影（含契约扩展 standardPrice）、审核无审批人≠申请人守卫、
 * 通过回写价盘与促销期 fallback、政策绑定/启用守卫、一致性只输出异常行。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPricebookServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final LocalDate TODAY = LocalDate.now();
    private static final String FROM = TODAY.minusDays(30).toString();
    private static final String TO = TODAY.plusDays(30).toString();
    private static final String PROMO_FROM = TODAY.minusDays(10).toString();
    private static final String PROMO_TO = TODAY.plusDays(10).toString();

    private final FakePriceItemRepository itemRepo = new FakePriceItemRepository();
    private final FakePriceChangeRepository changeRepo = new FakePriceChangeRepository();
    private final FakePolicyRepository policyRepo = new FakePolicyRepository();
    private final FePartnerPricebookServiceImpl service =
            new FePartnerPricebookServiceImpl(itemRepo, changeRepo, policyRepo);

    // ==================== 新建 ====================

    @Test
    void 创建_默认值与草稿状态() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerPriceItemCmd cmd = itemCmd(" SKU-A ", " 产品A ");
            Long id = service.create(cmd);
            FePartnerPriceItem e = itemRepo.selectById(id);
            assertNotNull(e);
            assertEquals("SKU-A", e.getSku(), "sku trim");
            assertEquals("产品A", e.getProduct(), "product trim");
            assertEquals("未分类", e.getCategory(), "category 空→未分类");
            assertEquals(bd("100"), e.getStandardPrice());
            assertEquals(bd("90"), e.getChannelPrice());
            assertEquals(bd("80"), e.getAuthPrice());
            assertNull(e.getPromoPrice());
            assertNull(e.getPromoStart());
            assertNull(e.getPromoEnd());
            assertEquals("draft", e.getStatus());
            assertNull(e.getPolicyId());
            assertEquals("测试员", e.getUpdatedBy(), "业务 updatedBy=昵称");
            assertEquals(TODAY.toString(), e.getUpdatedAt());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy(), "审计列=登录账号");
        }
    }

    @Test
    void 创建_守卫序文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价盘信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            PartnerPriceItemCmd noSku = itemCmd(" ", "产品A");
            assertEquals("SKU 与产品名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(noSku)).getMessage());
            PartnerPriceItemCmd noProduct = itemCmd("SKU-A", " ");
            assertEquals("SKU 与产品名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(noProduct)).getMessage());

            service.create(itemCmd("SKU-A", "产品A"));
            PartnerPriceItemCmd dup = itemCmd(" SKU-A ", "产品A");
            assertEquals("SKU  SKU-A  已存在，价盘不允许重复 SKU",
                    assertThrows(ServiceException.class, () -> service.create(dup)).getMessage(),
                    "重复文案用未 trim 的 cmd.sku 原值");

            PartnerPriceItemCmd zeroPrice = itemCmd("SKU-B", "产品B");
            zeroPrice.setStandardPrice(BigDecimal.ZERO);
            assertEquals("标准价 / 渠道价 / 授权价必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(zeroPrice)).getMessage());
            PartnerPriceItemCmd nullPrice = itemCmd("SKU-B", "产品B");
            nullPrice.setAuthPrice(null);
            assertEquals("标准价 / 渠道价 / 授权价必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(nullPrice)).getMessage());

            PartnerPriceItemCmd channelHigh = itemCmd("SKU-B", "产品B");
            channelHigh.setChannelPrice(bd("110"));
            assertEquals("渠道价不能高于标准价",
                    assertThrows(ServiceException.class, () -> service.create(channelHigh)).getMessage());
            PartnerPriceItemCmd authHigh = itemCmd("SKU-B", "产品B");
            authHigh.setAuthPrice(bd("95"));
            assertEquals("授权价不能高于渠道价",
                    assertThrows(ServiceException.class, () -> service.create(authHigh)).getMessage());

            PartnerPriceItemCmd badPeriod = itemCmd("SKU-B", "产品B");
            badPeriod.setEffectiveTo(FROM);
            assertEquals("请填写有效期，且失效日必须晚于生效日",
                    assertThrows(ServiceException.class, () -> service.create(badPeriod)).getMessage());
            PartnerPriceItemCmd noPeriod = itemCmd("SKU-B", "产品B");
            noPeriod.setEffectiveFrom(null);
            assertEquals("请填写有效期，且失效日必须晚于生效日",
                    assertThrows(ServiceException.class, () -> service.create(noPeriod)).getMessage());
        }
    }

    @Test
    void 创建_category归一与policyId透传() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerPriceItemCmd cmd = itemCmd("SKU-C", "产品C");
            cmd.setCategory(" 整机 ");
            cmd.setPolicyId(1930001L);
            FePartnerPriceItem e = itemRepo.selectById(service.create(cmd));
            assertEquals("整机", e.getCategory());
            assertEquals(1930001L, e.getPolicyId());
        }
    }

    // ==================== 变更申请 ====================

    @Test
    void 变更申请_守卫序与层级投影() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价格变更信息不能为空",
                    assertThrows(ServiceException.class, () -> service.applyChange(null)).getMessage());
            assertEquals("价盘 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.applyChange(new PartnerPriceChangeCmd())).getMessage());
            assertEquals("价盘记录不存在",
                    assertThrows(ServiceException.class, () -> service.applyChange(changeCmd(999999L, "channelPrice", "88"))).getMessage());
            assertEquals("变更字段非法",
                    assertThrows(ServiceException.class, () -> service.applyChange(changeCmd(priceId, "retailPrice", "88"))).getMessage());
            PartnerPriceChangeCmd noReason = changeCmd(priceId, "channelPrice", "88");
            noReason.setReason(" ");
            assertEquals("请填写变更原因，审批需要依据",
                    assertThrows(ServiceException.class, () -> service.applyChange(noReason)).getMessage());
            assertEquals("新价格必须大于 0",
                    assertThrows(ServiceException.class, () -> service.applyChange(changeCmd(priceId, "channelPrice", "0"))).getMessage());
            assertEquals("新价格必须大于 0",
                    assertThrows(ServiceException.class, () -> service.applyChange(changeCmd(priceId, "channelPrice", null))).getMessage());

            assertEquals("渠道价不能高于标准价，变更被拦下",
                    assertThrows(ServiceException.class, () -> service.applyChange(changeCmd(priceId, "channelPrice", "110"))).getMessage());
            assertEquals("授权价不能高于渠道价，变更被拦下",
                    assertThrows(ServiceException.class, () -> service.applyChange(changeCmd(priceId, "authPrice", "95"))).getMessage());
            assertEquals("渠道价不能高于标准价，变更被拦下",
                    assertThrows(ServiceException.class, () -> service.applyChange(changeCmd(priceId, "standardPrice", "85"))).getMessage(),
                    "standardPrice 契约扩展：代入新标准价后判倒挂");
        }
    }

    @Test
    void 变更申请_促销四守卫() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("促销价不能低于授权价下限",
                    assertThrows(ServiceException.class, () -> service.applyChange(promoCmd(priceId, "70", PROMO_FROM, PROMO_TO))).getMessage());
            assertEquals("促销价必须低于渠道价，否则没有促销意义",
                    assertThrows(ServiceException.class, () -> service.applyChange(promoCmd(priceId, "90", PROMO_FROM, PROMO_TO))).getMessage());
            assertEquals("促销价变更必须同时填写促销起止日期",
                    assertThrows(ServiceException.class, () -> service.applyChange(promoCmd(priceId, "85", null, PROMO_TO))).getMessage());
            assertEquals("促销期必须落在价盘有效期内",
                    assertThrows(ServiceException.class, () -> service.applyChange(promoCmd(priceId, "85", TODAY.minusDays(40).toString(), PROMO_TO))).getMessage());
            assertEquals("促销期必须落在价盘有效期内",
                    assertThrows(ServiceException.class, () -> service.applyChange(promoCmd(priceId, "85", PROMO_FROM, TODAY.plusDays(40).toString()))).getMessage());
        }
    }

    @Test
    void 变更申请_快照与pending查重() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerPriceChangeCmd cmd = changeCmd(priceId, "channelPrice", "88");
            cmd.setReason(" 渠道让利 ");
            assertEquals("变更已提交，审批通过后才会回写价盘", service.applyChange(cmd));
            FePartnerPriceChange c = changeRepo.selectByPriceId(priceId).get(0);
            assertEquals("channelPrice", c.getField());
            assertEquals(bd("90"), c.getOldValue(), "oldValue=变更前档位");
            assertEquals(bd("88"), c.getNewValue());
            assertEquals("渠道让利", c.getReason());
            assertEquals("测试员", c.getApplicant());
            assertEquals(TODAY.toString(), c.getAppliedAt());
            assertEquals("pending", c.getStatus());
            assertEquals(1, c.getVersion());
            assertNull(c.getPromoStart());
            assertNull(c.getOldPromoStart());

            assertEquals("该字段已有待审批变更，请先处理完再提新单",
                    assertThrows(ServiceException.class, () -> service.applyChange(changeCmd(priceId, "channelPrice", "87"))).getMessage());
            assertNotNull(service.applyChange(changeCmd(priceId, "authPrice", "78")), "不同字段不拦");

            // promoPrice 的 oldValue：现值为 null 记 0
            assertEquals("变更已提交，审批通过后才会回写价盘",
                    service.applyChange(promoCmd(priceId, "85", PROMO_FROM, PROMO_TO)));
            FePartnerPriceChange promo = changeRepo.selectByPriceId(priceId).stream()
                    .filter(x -> "promoPrice".equals(x.getField())).findFirst().orElseThrow();
            assertEquals(BigDecimal.ZERO, promo.getOldValue(), "promoPrice null → oldValue 0");
            assertEquals(PROMO_FROM, promo.getPromoStart());
            assertEquals(PROMO_TO, promo.getPromoEnd());
        }
    }

    // ==================== 变更审核 ====================

    @Test
    void 审核_守卫序文案() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价格变更审核信息不能为空",
                    assertThrows(ServiceException.class, () -> service.reviewChange(null)).getMessage());
            assertEquals("变更申请 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.reviewChange(new PartnerPriceChangeReviewCmd())).getMessage());
            assertEquals("只有待审批的变更可以处理",
                    assertThrows(ServiceException.class, () -> service.reviewChange(reviewCmd(999999L, true, "同意"))).getMessage());

            service.applyChange(changeCmd(priceId, "channelPrice", "88"));
            Long changeId = changeRepo.selectByPriceId(priceId).get(0).getId();
            assertEquals("请填写审批意见，留痕不能为空",
                    assertThrows(ServiceException.class, () -> service.reviewChange(reviewCmd(changeId, true, " "))).getMessage());

            service.reviewChange(reviewCmd(changeId, false, "不同意"));
            assertEquals("只有待审批的变更可以处理",
                    assertThrows(ServiceException.class, () -> service.reviewChange(reviewCmd(changeId, true, "同意"))).getMessage(),
                    "已驳回不可再处理");
        }
    }

    @Test
    void 审核_通过回写价盘_无审批人不等申请人守卫() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.applyChange(changeCmd(priceId, "channelPrice", "88"));
            Long changeId = changeRepo.selectByPriceId(priceId).get(0).getId();
            // approver 缺省=displayName（测试员），与申请人相同也放行（demo 真源无此守卫）
            assertEquals("变更已通过并回写价盘", service.reviewChange(reviewCmd(changeId, true, " 同意 ")));
            FePartnerPriceChange c = changeRepo.selectById(changeId);
            assertEquals("approved", c.getStatus(), "通过置 approved 而非 implemented");
            assertEquals("测试员", c.getApprover());
            assertEquals(TODAY.toString(), c.getApprovedAt());
            assertEquals("同意", c.getOpinion());
            assertEquals(2, c.getVersion());

            FePartnerPriceItem p = itemRepo.selectById(priceId);
            assertEquals(bd("88"), p.getChannelPrice());
            assertEquals("测试员", p.getUpdatedBy(), "业务 updatedBy=审批人");
            assertEquals(TODAY.toString(), p.getUpdatedAt());
            assertEquals(2, p.getVersion());
        }
    }

    @Test
    void 审核_驳回不回写_approved空按驳回() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.applyChange(changeCmd(priceId, "channelPrice", "88"));
            Long changeId = changeRepo.selectByPriceId(priceId).get(0).getId();
            PartnerPriceChangeReviewCmd cmd = reviewCmd(changeId, null, "价格依据不足");
            cmd.setApprover(" 审批人 ");
            assertEquals("变更已驳回，价盘保持原状", service.reviewChange(cmd));
            assertEquals("rejected", changeRepo.selectById(changeId).getStatus());
            assertEquals("审批人", changeRepo.selectById(changeId).getApprover());
            FePartnerPriceItem p = itemRepo.selectById(priceId);
            assertEquals(bd("90"), p.getChannelPrice(), "价盘保持原状");
            assertEquals(1, p.getVersion());
        }
    }

    @Test
    void 审核_促销期回写与fallback() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.applyChange(promoCmd(priceId, "85", PROMO_FROM, PROMO_TO));
            Long changeId = changeRepo.selectByPriceId(priceId).get(0).getId();
            service.reviewChange(reviewCmd(changeId, true, "同意"));
            FePartnerPriceItem p = itemRepo.selectById(priceId);
            assertEquals(bd("85"), p.getPromoPrice());
            assertEquals(PROMO_FROM, p.getPromoStart());
            assertEquals(PROMO_TO, p.getPromoEnd());
        }

        // fallback：变更行未带促销期 → 保留价盘现值（直接 seed 变更行模拟）
        Long priceId2 = seedItem("SKU-B", "100", "90", "80", "draft", null);
        FePartnerPriceItem p2 = itemRepo.rows.get(priceId2);
        p2.setPromoStart(FROM);
        p2.setPromoEnd(TO);
        FePartnerPriceChange seeded = new FePartnerPriceChange();
        seeded.setPriceId(priceId2);
        seeded.setField("promoPrice");
        seeded.setOldValue(BigDecimal.ZERO);
        seeded.setNewValue(bd("86"));
        seeded.setStatus("pending");
        seeded.setDelFlag("0");
        seeded.setVersion(1);
        Long seededId = changeRepo.insert(seeded);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.reviewChange(reviewCmd(seededId, true, "同意"));
            FePartnerPriceItem after = itemRepo.selectById(priceId2);
            assertEquals(bd("86"), after.getPromoPrice());
            assertEquals(FROM, after.getPromoStart(), "c.promoStart null → 保留 p.promoStart");
            assertEquals(TO, after.getPromoEnd());
        }
    }

    @Test
    void 审核_版本冲突() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.applyChange(changeCmd(priceId, "channelPrice", "88"));
            Long changeId = changeRepo.selectByPriceId(priceId).get(0).getId();
            changeRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.reviewChange(reviewCmd(changeId, true, "同意"))).getMessage());

            service.applyChange(changeCmd(priceId, "authPrice", "78"));
            Long secondId = changeRepo.selectByPriceId(priceId).stream()
                    .filter(x -> "authPrice".equals(x.getField())).findFirst().orElseThrow().getId();
            itemRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.reviewChange(reviewCmd(secondId, true, "同意"))).getMessage(),
                    "价盘回写冲突同样整体失败");
        }
    }

    // ==================== 政策绑定 / 启用 ====================

    @Test
    void 绑定政策_守卫序与成功() {
        Long priceId = seedItem("SKU-A", "100", "90", "80", "draft", null);
        policyRepo.seed(1930001L, "年度返利", "active");
        policyRepo.seed(1930002L, "草稿政策", "draft");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价盘 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.bindPolicy(null, bindCmd(1930001L))).getMessage());
            assertEquals("政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.bindPolicy(priceId, null)).getMessage());
            assertEquals("政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.bindPolicy(priceId, new PartnerPriceBindPolicyCmd())).getMessage());
            assertEquals("价盘或政策不存在",
                    assertThrows(ServiceException.class, () -> service.bindPolicy(999999L, bindCmd(1930001L))).getMessage());
            assertEquals("价盘或政策不存在",
                    assertThrows(ServiceException.class, () -> service.bindPolicy(priceId, bindCmd(999999L))).getMessage());
            assertEquals("只能绑定生效中的政策",
                    assertThrows(ServiceException.class, () -> service.bindPolicy(priceId, bindCmd(1930002L))).getMessage());

            String beforeUpdatedBy = itemRepo.selectById(priceId).getUpdatedBy();
            assertEquals("SKU-A 已绑定「年度返利」", service.bindPolicy(priceId, bindCmd(1930001L)));
            FePartnerPriceItem p = itemRepo.selectById(priceId);
            assertEquals(1930001L, p.getPolicyId());
            assertEquals(TODAY.toString(), p.getUpdatedAt());
            assertEquals(beforeUpdatedBy, p.getUpdatedBy(), "绑定不动业务 updatedBy");
            assertEquals(2, p.getVersion());
        }
    }

    @Test
    void 启用_守卫序与成功() {
        policyRepo.seed(1930001L, "年度返利", "active");
        Long noPolicy = seedItem("SKU-A", "100", "90", "80", "draft", null);
        Long expired = seedItem("SKU-B", "100", "90", "80", "draft", 1930001L);
        itemRepo.rows.get(expired).setEffectiveTo(TODAY.minusDays(1).toString());
        Long active = seedItem("SKU-C", "100", "90", "80", "active", 1930001L);
        Long ok = seedItem("SKU-D", "100", "90", "80", "draft", 1930001L);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价盘 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.activate(null)).getMessage());
            assertEquals("只有草稿可以启用",
                    assertThrows(ServiceException.class, () -> service.activate(999999L)).getMessage());
            assertEquals("只有草稿可以启用",
                    assertThrows(ServiceException.class, () -> service.activate(active)).getMessage());
            assertEquals("启用前必须绑定返利政策，否则结算无法计提",
                    assertThrows(ServiceException.class, () -> service.activate(noPolicy)).getMessage());
            assertEquals("有效期已过，不能启用",
                    assertThrows(ServiceException.class, () -> service.activate(expired)).getMessage());

            assertEquals("SKU-D 已启用", service.activate(ok));
            FePartnerPriceItem p = itemRepo.selectById(ok);
            assertEquals("active", p.getStatus());
            assertEquals(TODAY.toString(), p.getUpdatedAt());
            assertEquals(2, p.getVersion());
        }
    }

    // ==================== 查询 ====================

    @Test
    void 一致性_只输出异常行() {
        seedItem("SKU-OK", "100", "90", "80", "active", 1930001L);
        Long inverted = seedItem("SKU-BAD", "100", "110", "80", "draft", null);
        Long stale = seedItem("SKU-STALE", "100", "90", "80", "active", null);
        itemRepo.rows.get(stale).setEffectiveTo(TODAY.minusDays(1).toString());

        List<PartnerPriceConsistencyDTO> rows = service.consistency();
        assertEquals(2, rows.size(), "健康行不输出");
        assertEquals("SKU-BAD", rows.get(0).getSku());
        assertEquals(List.of("渠道价高于标准价（层级倒挂）"), rows.get(0).getIssues());
        assertEquals("SKU-STALE", rows.get(1).getSku());
        assertEquals(List.of("已过有效期仍标「生效中」", "授权价未绑定返利政策"), rows.get(1).getIssues());
        assertNotNull(inverted);
    }

    @Test
    void 分页归一与变更历史守卫() {
        seedItem("SKU-A", "100", "90", "80", "draft", null);
        PageResult<FePartnerPriceItem> capped = service.page(0, 9999, null);
        assertEquals(1, capped.getPageNum());
        assertEquals(500, capped.getPageSize());
        assertEquals(1, capped.getTotal(), "company 档无收敛");

        assertEquals("价盘 id 不能为空",
                assertThrows(ServiceException.class, () -> service.changes(null)).getMessage());
        assertEquals(0, service.changes(999999L).size(), "不查价盘存在性，直接按 priceId 拉历史");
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

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private PartnerPriceItemCmd itemCmd(String sku, String product) {
        PartnerPriceItemCmd cmd = new PartnerPriceItemCmd();
        cmd.setSku(sku);
        cmd.setProduct(product);
        cmd.setStandardPrice(bd("100"));
        cmd.setChannelPrice(bd("90"));
        cmd.setAuthPrice(bd("80"));
        cmd.setEffectiveFrom(FROM);
        cmd.setEffectiveTo(TO);
        return cmd;
    }

    private PartnerPriceChangeCmd changeCmd(Long priceId, String field, String newValue) {
        PartnerPriceChangeCmd cmd = new PartnerPriceChangeCmd();
        cmd.setPriceId(priceId);
        cmd.setField(field);
        cmd.setNewValue(newValue == null ? null : bd(newValue));
        cmd.setReason("市场竞争调价");
        return cmd;
    }

    private PartnerPriceChangeCmd promoCmd(Long priceId, String newValue, String promoStart, String promoEnd) {
        PartnerPriceChangeCmd cmd = changeCmd(priceId, "promoPrice", newValue);
        cmd.setPromoStart(promoStart);
        cmd.setPromoEnd(promoEnd);
        return cmd;
    }

    private PartnerPriceChangeReviewCmd reviewCmd(Long changeId, Boolean approved, String opinion) {
        PartnerPriceChangeReviewCmd cmd = new PartnerPriceChangeReviewCmd();
        cmd.setChangeId(changeId);
        cmd.setApproved(approved);
        cmd.setOpinion(opinion);
        return cmd;
    }

    private PartnerPriceBindPolicyCmd bindCmd(Long policyId) {
        PartnerPriceBindPolicyCmd cmd = new PartnerPriceBindPolicyCmd();
        cmd.setPolicyId(policyId);
        return cmd;
    }

    private Long seedItem(String sku, String standard, String channel, String auth, String status, Long policyId) {
        FePartnerPriceItem p = new FePartnerPriceItem();
        p.setSku(sku);
        p.setProduct("产品" + sku);
        p.setCategory("未分类");
        p.setStandardPrice(bd(standard));
        p.setChannelPrice(bd(channel));
        p.setAuthPrice(bd(auth));
        p.setEffectiveFrom(FROM);
        p.setEffectiveTo(TO);
        p.setStatus(status);
        p.setPolicyId(policyId);
        p.setUpdatedBy("种子");
        p.setUpdatedAt(FROM);
        p.setDelFlag("0");
        p.setVersion(1);
        return itemRepo.insert(p);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakePriceItemRepository implements FePartnerPriceItemRepository {
        private final Map<Long, FePartnerPriceItem> rows = new LinkedHashMap<>();
        private long idSeq = 700L;
        boolean failNextUpdate;

        @Override
        public FePartnerPriceItem selectById(Long id) {
            FePartnerPriceItem o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public PageResult<FePartnerPriceItem> selectPage(int pageNum, int pageSize, FePartnerPriceItemQuery query) {
            List<FePartnerPriceItem> alive = new ArrayList<>();
            for (FePartnerPriceItem o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    alive.add(copy(o));
                }
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerPriceItem selectBySku(String sku) {
            for (FePartnerPriceItem o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && sku.equals(o.getSku())) {
                    return copy(o);
                }
            }
            return null;
        }

        @Override
        public long countBySku(String sku) {
            return rows.values().stream()
                    .filter(o -> !"1".equals(o.getDelFlag()) && sku.equals(o.getSku()))
                    .count();
        }

        @Override
        public List<FePartnerPriceItem> selectAll() {
            List<FePartnerPriceItem> out = new ArrayList<>();
            for (FePartnerPriceItem o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    out.add(copy(o));
                }
            }
            return out;
        }

        @Override
        public Long insert(FePartnerPriceItem entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPriceItem entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPriceItem stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPriceItem next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        private static FePartnerPriceItem copy(FePartnerPriceItem s) {
            FePartnerPriceItem d = new FePartnerPriceItem();
            d.setId(s.getId());
            d.setSku(s.getSku());
            d.setProduct(s.getProduct());
            d.setCategory(s.getCategory());
            d.setStandardPrice(s.getStandardPrice());
            d.setChannelPrice(s.getChannelPrice());
            d.setAuthPrice(s.getAuthPrice());
            d.setPromoPrice(s.getPromoPrice());
            d.setPromoStart(s.getPromoStart());
            d.setPromoEnd(s.getPromoEnd());
            d.setEffectiveFrom(s.getEffectiveFrom());
            d.setEffectiveTo(s.getEffectiveTo());
            d.setStatus(s.getStatus());
            d.setPolicyId(s.getPolicyId());
            d.setVersion(s.getVersion());
            d.setUpdatedBy(s.getUpdatedBy());
            d.setUpdatedAt(s.getUpdatedAt());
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

    private static final class FakePriceChangeRepository implements FePartnerPriceChangeRepository {
        private final Map<Long, FePartnerPriceChange> rows = new LinkedHashMap<>();
        private long idSeq = 800L;
        boolean failNextUpdate;

        @Override
        public FePartnerPriceChange selectById(Long id) {
            FePartnerPriceChange o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerPriceChange> selectByPriceId(Long priceId) {
            List<FePartnerPriceChange> out = new ArrayList<>();
            for (FePartnerPriceChange o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && priceId.equals(o.getPriceId())) {
                    out.add(copy(o));
                }
            }
            out.sort((a, b) -> Long.compare(b.getId(), a.getId()));
            return out;
        }

        @Override
        public long countPendingByPriceIdAndField(Long priceId, String field) {
            return rows.values().stream()
                    .filter(o -> !"1".equals(o.getDelFlag()) && priceId.equals(o.getPriceId())
                            && field.equals(o.getField()) && "pending".equals(o.getStatus()))
                    .count();
        }

        @Override
        public Long insert(FePartnerPriceChange entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPriceChange entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPriceChange stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPriceChange next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        private static FePartnerPriceChange copy(FePartnerPriceChange s) {
            FePartnerPriceChange d = new FePartnerPriceChange();
            d.setId(s.getId());
            d.setPriceId(s.getPriceId());
            d.setField(s.getField());
            d.setOldValue(s.getOldValue());
            d.setNewValue(s.getNewValue());
            d.setPromoStart(s.getPromoStart());
            d.setPromoEnd(s.getPromoEnd());
            d.setOldPromoStart(s.getOldPromoStart());
            d.setOldPromoEnd(s.getOldPromoEnd());
            d.setReason(s.getReason());
            d.setApplicant(s.getApplicant());
            d.setAppliedAt(s.getAppliedAt());
            d.setStatus(s.getStatus());
            d.setApprover(s.getApprover());
            d.setApprovedAt(s.getApprovedAt());
            d.setOpinion(s.getOpinion());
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

    private static final class FakePolicyRepository implements FePartnerPriceRebatePolicyRepository {
        private final Map<Long, FePartnerPriceRebatePolicy> rows = new LinkedHashMap<>();

        void seed(Long id, String name, String status) {
            FePartnerPriceRebatePolicy p = new FePartnerPriceRebatePolicy();
            p.setId(id);
            p.setName(name);
            p.setType("rebate");
            p.setRate(bd("0.03"));
            p.setBase("sellIn");
            p.setStart(FROM);
            p.setEnd(TO);
            p.setStatus(status);
            p.setDelFlag("0");
            p.setVersion(1);
            rows.put(id, p);
        }

        @Override
        public FePartnerPriceRebatePolicy selectById(Long id) {
            FePartnerPriceRebatePolicy o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : o;
        }
    }
}
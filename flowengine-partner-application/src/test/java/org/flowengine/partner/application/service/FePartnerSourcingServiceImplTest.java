package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerQuoteShortlistCmd;
import org.flowengine.partner.application.cmd.PartnerRfqAwardCmd;
import org.flowengine.partner.application.cmd.PartnerRfqCancelCmd;
import org.flowengine.partner.application.cmd.PartnerRfqCmd;
import org.flowengine.partner.application.cmd.PartnerRfqInviteCmd;
import org.flowengine.partner.application.cmd.PartnerRfqQuoteCmd;
import org.flowengine.partner.application.dto.PartnerRfqBriefDTO;
import org.flowengine.partner.application.service.impl.FePartnerSourcingServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAward;
import org.flowengine.partner.domain.entity.FePartnerRfq;
import org.flowengine.partner.domain.entity.FePartnerRfqQuote;
import org.flowengine.partner.domain.query.FePartnerAwardQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerRfqQuery;
import org.flowengine.partner.domain.query.FePartnerRfqQuoteQuery;
import org.flowengine.partner.domain.repository.FePartnerAwardRepository;
import org.flowengine.partner.domain.repository.FePartnerRfqQuoteRepository;
import org.flowengine.partner.domain.repository.FePartnerRfqRepository;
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
 * 20261115-chenweihua：寻源域应用服务契约口径测试（契约 02 卷 §2.2/§2.3/§2.4）。
 * 仓储用内存 fake，登录态用 mockStatic(LoginHelper)，不起 Spring、不碰数据库。
 * 钉住：草稿默认值与预估金额、邀请/报价/定标/取消状态机、份额合计=1、理由必填、
 * 同伙伴报价去重覆盖、评分刷新、version 纪律、owner 档范围守卫、桥接投影。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerSourcingServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final Long SUP_A = 9001L;
    private static final Long SUP_B = 9002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FakeRfqRepository rfqRepo = new FakeRfqRepository();
    private final FakeQuoteRepository quoteRepo = new FakeQuoteRepository();
    private final FakeAwardRepository awardRepo = new FakeAwardRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerSourcingServiceImpl service =
            new FePartnerSourcingServiceImpl(rfqRepo, quoteRepo, awardRepo, partnerRepo);

    // ==================== 新建询价 ====================

    @Test
    void 新建询价_草稿默认值_版本1_预估金额() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("轴承采购", "100", "5"));
            FePartnerRfq saved = rfqRepo.selectById(id);
            assertNotNull(saved);
            assertEquals("draft", saved.getStatus());
            assertEquals("single", saved.getStrategy());
            assertEquals(0, saved.getInvitedCount());
            assertEquals(1, saved.getVersion());
            assertEquals("0", saved.getDelFlag());
            assertEquals(ME, saved.getOwnerId(), "归属默认当前登录人");
            assertEquals(new BigDecimal("0.05"), saved.getEstAmount(), "100×5/10000=0.05 万元");
            assertTrue(saved.getRfqNo().startsWith("RFQ"));
            assertTrue(saved.getItems().contains("\"qty\":100"), "明细落 JSON");
        }
    }

    @Test
    void 新建询价_标题与截止缺失_报文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerRfqCmd noTitle = rfqCmd("  ", "100", "5");
            assertEquals("请填写询价单标题",
                    assertThrows(ServiceException.class, () -> service.createRfq(noTitle)).getMessage());
            PartnerRfqCmd noDeadline = rfqCmd("标题", "100", "5");
            noDeadline.setDeadline("  ");
            assertEquals("请填写报价截止日期",
                    assertThrows(ServiceException.class, () -> service.createRfq(noDeadline)).getMessage());
        }
    }

    @Test
    void 新建询价_需求量目标价非正_报文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("需求量与目标单价必须大于 0",
                    assertThrows(ServiceException.class, () -> service.createRfq(rfqCmd("标题", "0", "5"))).getMessage());
            assertEquals("需求量与目标单价必须大于 0",
                    assertThrows(ServiceException.class, () -> service.createRfq(rfqCmd("标题", "100", "-1"))).getMessage());
        }
    }

    @Test
    void 新建询价_items数组多明细_预估金额累加() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerRfqCmd cmd = new PartnerRfqCmd();
            cmd.setTitle("多明细");
            cmd.setDeadline("2026-12-31");
            PartnerRfqCmd.Item i1 = new PartnerRfqCmd.Item();
            i1.setSku("S1");
            i1.setQty(new BigDecimal("100"));
            i1.setTargetPrice(new BigDecimal("5"));
            PartnerRfqCmd.Item i2 = new PartnerRfqCmd.Item();
            i2.setSku("S2");
            i2.setQty(new BigDecimal("200"));
            i2.setTargetPrice(new BigDecimal("3"));
            cmd.setItems(List.of(i1, i2));
            Long id = service.createRfq(cmd);
            // 100×5 + 200×3 = 1100 元 = 0.11 万元
            assertEquals(new BigDecimal("0.11"), rfqRepo.selectById(id).getEstAmount());
        }
    }

    @Test
    void 新建询价_带suppliers_直接报价中() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerRfqCmd cmd = rfqCmd("标题", "100", "5");
            cmd.setSuppliers(List.of(SUP_A, SUP_B));
            Long id = service.createRfq(cmd);
            FePartnerRfq saved = rfqRepo.selectById(id);
            assertEquals("quoting", saved.getStatus());
            assertEquals(2, saved.getInvitedCount());
        }
    }

    // ==================== 邀请 ====================

    @Test
    void 邀请_空供应商报文案_成功进入报价中() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            PartnerRfqInviteCmd empty = new PartnerRfqInviteCmd();
            empty.setRfqId(id);
            empty.setPartnerIds(List.of());
            assertEquals("请至少选择一家供应商",
                    assertThrows(ServiceException.class, () -> service.invite(empty)).getMessage());

            PartnerRfqInviteCmd ok = new PartnerRfqInviteCmd();
            ok.setRfqId(id);
            ok.setPartnerIds(List.of(SUP_A, SUP_B));
            service.invite(ok);
            FePartnerRfq saved = rfqRepo.selectById(id);
            assertEquals("quoting", saved.getStatus());
            assertEquals(2, saved.getInvitedCount());
        }
    }

    // ==================== 提交报价 ====================

    @Test
    void 提交报价_校验文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            PartnerRfqQuoteCmd noPartner = quoteCmd(id, null, "4", 10);
            assertEquals("请选择报价供应商",
                    assertThrows(ServiceException.class, () -> service.submitQuote(noPartner)).getMessage());
            PartnerRfqQuoteCmd badPrice = quoteCmd(id, SUP_A, "0", 10);
            assertEquals("报价单价必须大于 0",
                    assertThrows(ServiceException.class, () -> service.submitQuote(badPrice)).getMessage());
            PartnerRfqQuoteCmd badLead = quoteCmd(id, SUP_A, "4", 0);
            assertEquals("交期必须大于 0 天",
                    assertThrows(ServiceException.class, () -> service.submitQuote(badLead)).getMessage());
        }
    }

    @Test
    void 提交报价_同伙伴去重覆盖_评分刷新() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            service.submitQuote(quoteCmd(id, SUP_A, "4", 10));
            service.submitQuote(quoteCmd(id, SUP_A, "3", 12));
            List<FePartnerRfqQuote> quotes = quoteRepo.selectByRfqId(id);
            assertEquals(1, quotes.size(), "同伙伴重复提交覆盖，不新增");
            FePartnerRfqQuote q = quotes.get(0);
            assertTrue(q.getLines().contains("\"price\":3"), "覆盖为最新报价");
            assertEquals("quoted", q.getStatus());
            assertNotNull(q.getScore(), "提交后触发评分");
            assertEquals(ME, q.getOwnerId(), "报价归属随询价单");
        }
    }

    @Test
    void 入围淘汰_状态切换() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            service.submitQuote(quoteCmd(id, SUP_A, "4", 10));
            Long quoteId = quoteRepo.selectByRfqId(id).get(0).getId();
            PartnerQuoteShortlistCmd in = new PartnerQuoteShortlistCmd();
            in.setQuoteId(quoteId);
            in.setShortlisted(true);
            service.shortlist(in);
            assertEquals("shortlisted", quoteRepo.selectById(quoteId).getStatus());
            in.setShortlisted(false);
            service.shortlist(in);
            assertEquals("rejected", quoteRepo.selectById(quoteId).getStatus());
        }
    }

    // ==================== 定标 ====================

    @Test
    void 定标_份额合计不等于1_报文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            service.submitQuote(quoteCmd(id, SUP_A, "4", 10));
            PartnerRfqAwardCmd cmd = awardCmd(id, award(SUP_A, "0.5", "理由"));
            assertEquals("授标份额合计为 50.0%，必须等于 100%",
                    assertThrows(ServiceException.class, () -> service.award(cmd)).getMessage());
        }
    }

    @Test
    void 定标_理由缺失_报文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            service.submitQuote(quoteCmd(id, SUP_A, "4", 10));
            PartnerRfqAwardCmd cmd = awardCmd(id, award(SUP_A, "1", "  "));
            assertEquals("每个授标对象都必须填写定标理由",
                    assertThrows(ServiceException.class, () -> service.award(cmd)).getMessage());
        }
    }

    @Test
    void 定标_成功_旧授标替换_中标与淘汰_金额() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            service.submitQuote(quoteCmd(id, SUP_A, "4", 10));
            service.submitQuote(quoteCmd(id, SUP_B, "5", 20));
            service.award(awardCmd(id, award(SUP_A, "0.7", "主力"), award(SUP_B, "0.3", "备供")));

            List<FePartnerAward> awards = awardRepo.selectByRfqId(id);
            assertEquals(2, awards.size());
            // A 报价总额 0.04×0.7=0.028→0.03；B 0.05×0.3=0.015→0.02
            assertEquals(new BigDecimal("0.03"), awardOf(awards, SUP_A).getAmount());
            assertEquals(new BigDecimal("0.02"), awardOf(awards, SUP_B).getAmount());
            assertEquals("awarded", rfqRepo.selectById(id).getStatus());
            assertEquals("awarded", quoteOf(id, SUP_A).getStatus());
            assertEquals("awarded", quoteOf(id, SUP_B).getStatus());

            // 重新定标：旧授标整体替换
            service.award(awardCmd(id, award(SUP_A, "1", "独占")));
            List<FePartnerAward> again = awardRepo.selectByRfqId(id);
            assertEquals(1, again.size(), "旧授标被替换");
            assertEquals(SUP_A, again.get(0).getPartnerId());
            assertEquals("rejected", quoteOf(id, SUP_B).getStatus(), "未中标者淘汰");
        }
    }

    // ==================== 取消 ====================

    @Test
    void 取消_已定标禁止_原因必填_remark追加() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            PartnerRfqCancelCmd noReason = new PartnerRfqCancelCmd();
            noReason.setRfqId(id);
            noReason.setReason("  ");
            assertEquals("请填写取消原因",
                    assertThrows(ServiceException.class, () -> service.cancel(noReason)).getMessage());

            PartnerRfqCancelCmd ok = new PartnerRfqCancelCmd();
            ok.setRfqId(id);
            ok.setReason("供应商停产");
            service.cancel(ok);
            FePartnerRfq saved = rfqRepo.selectById(id);
            assertEquals("cancelled", saved.getStatus());
            assertTrue(saved.getRemark().contains("取消原因：供应商停产"));

            // 已定标禁止取消
            Long id2 = service.createRfq(rfqCmd("标题2", "100", "5"));
            service.submitQuote(quoteCmd(id2, SUP_A, "4", 10));
            service.award(awardCmd(id2, award(SUP_A, "1", "理由")));
            PartnerRfqCancelCmd c2 = new PartnerRfqCancelCmd();
            c2.setRfqId(id2);
            c2.setReason("想取消");
            assertEquals("已定标的询价单不能直接取消，请先撤标",
                    assertThrows(ServiceException.class, () -> service.cancel(c2)).getMessage());
        }
    }

    // ==================== 修改与版本 ====================

    @Test
    void 修改_缺version_报乐观锁文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            PartnerRfqCmd cmd = rfqCmd("改名", "100", "5");
            cmd.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.updateRfq(cmd)).getMessage());
        }
    }

    @Test
    void 修改_报价开始后改明细_禁止() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            service.invite(inviteCmd(id, SUP_A));
            PartnerRfqCmd cmd = rfqCmd("标题", "200", "5");
            cmd.setId(id);
            cmd.setVersion(2);
            assertEquals("报价开始后不能修改询价明细",
                    assertThrows(ServiceException.class, () -> service.updateRfq(cmd)).getMessage());
        }
    }

    // ==================== 范围守卫 ====================

    @Test
    void 单条越权_他人单据403() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id = service.createRfq(rfqCmd("标题", "100", "5"));
            // 本人可读
            assertNotNull(service.detailRfq(id));
        }
        try (MockedStatic<LoginHelper> other = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detailRfq(id));
            assertEquals("没有权限操作该询价单", ex.getMessage());
        }
    }

    @Test
    void 列表_mine档收敛到本人_pageSize上限500() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.createRfq(rfqCmd("我的", "100", "5"));
            FePartnerRfqQuery q = new FePartnerRfqQuery();
            q.setScope("mine");
            service.pageRfq(1, 9999, q);
            assertEquals(500, rfqRepo.lastPageSize);
            assertEquals(ME, rfqRepo.lastOwnerId, "mine 档收敛到当前登录人");
        }
    }

    // ==================== 桥接投影 ====================

    @Test
    void 桥接投影_quotes计数_awardedTo名称() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "甲供应商");
            Long id = service.createRfq(rfqCmd("标题", "100", "5"));
            service.submitQuote(quoteCmd(id, SUP_A, "4", 10));
            service.award(awardCmd(id, award(SUP_A, "1", "理由")));
            PageResult<PartnerRfqBriefDTO> page = service.pageRfqBrief(1, 10, new FePartnerRfqQuery().setScope("all"));
            PartnerRfqBriefDTO dto = page.getRows().get(0);
            assertEquals(String.valueOf(id), dto.getId());
            assertEquals(1, dto.getQuotes());
            assertEquals("甲供应商", dto.getAwardedTo());
        }
    }

    // ==================== 工具 ====================

    private static PartnerRfqCmd rfqCmd(String title, String qty, String targetPrice) {
        PartnerRfqCmd cmd = new PartnerRfqCmd();
        cmd.setTitle(title);
        cmd.setCategory("component");
        cmd.setDeadline("2026-12-31");
        cmd.setQty(new BigDecimal(qty));
        cmd.setTargetPrice(new BigDecimal(targetPrice));
        return cmd;
    }

    private static PartnerRfqQuoteCmd quoteCmd(Long rfqId, Long partnerId, String price, int lead) {
        PartnerRfqQuoteCmd cmd = new PartnerRfqQuoteCmd();
        cmd.setRfqId(rfqId);
        cmd.setPartnerId(partnerId);
        cmd.setPrice(new BigDecimal(price));
        cmd.setLeadDays(lead);
        cmd.setTaxRate(new BigDecimal("0.13"));
        cmd.setPaymentTerm("月结60");
        return cmd;
    }

    private static PartnerRfqInviteCmd inviteCmd(Long rfqId, Long... partners) {
        PartnerRfqInviteCmd cmd = new PartnerRfqInviteCmd();
        cmd.setRfqId(rfqId);
        cmd.setPartnerIds(List.of(partners));
        return cmd;
    }

    private static PartnerRfqAwardCmd.Award award(Long partnerId, String share, String reason) {
        PartnerRfqAwardCmd.Award a = new PartnerRfqAwardCmd.Award();
        a.setPartnerId(partnerId);
        a.setShare(new BigDecimal(share));
        a.setReason(reason);
        return a;
    }

    private static PartnerRfqAwardCmd awardCmd(Long rfqId, PartnerRfqAwardCmd.Award... awards) {
        PartnerRfqAwardCmd cmd = new PartnerRfqAwardCmd();
        cmd.setRfqId(rfqId);
        cmd.setAwards(List.of(awards));
        return cmd;
    }

    private FePartnerAward awardOf(List<FePartnerAward> awards, Long partnerId) {
        return awards.stream().filter(a -> partnerId.equals(a.getPartnerId())).findFirst().orElseThrow();
    }

    private FePartnerRfqQuote quoteOf(Long rfqId, Long partnerId) {
        return quoteRepo.selectByRfqId(rfqId).stream()
                .filter(q -> partnerId.equals(q.getPartnerId())).findFirst().orElseThrow();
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

    private static final class FakeRfqRepository implements FePartnerRfqRepository {
        private final Map<Long, FePartnerRfq> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        int lastPageSize;
        Long lastOwnerId;

        @Override
        public PageResult<FePartnerRfq> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                             String title, String rfqNo, String status, String category,
                                             String sort, String orderDirection) {
            this.lastPageSize = pageSize;
            this.lastOwnerId = ownerId;
            List<FePartnerRfq> alive = new ArrayList<>();
            for (FePartnerRfq r : rows.values()) {
                if ("1".equals(r.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(r.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(r.getDeptId())) {
                    continue;
                }
                if (status != null && !status.isBlank() && !status.equals(r.getStatus())) {
                    continue;
                }
                alive.add(copy(r));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerRfq selectById(Long id) {
            FePartnerRfq r = rows.get(id);
            return r == null || "1".equals(r.getDelFlag()) ? null : copy(r);
        }

        @Override
        public int countByRfqNo(String rfqNo) {
            int c = 0;
            for (FePartnerRfq r : rows.values()) {
                if (!"1".equals(r.getDelFlag()) && Objects.equals(r.getRfqNo(), rfqNo)) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerRfq entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerRfq entity) {
            FePartnerRfq stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerRfq next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerRfq r = rows.get(id);
                if (r != null && !"1".equals(r.getDelFlag())) {
                    r.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerRfq copy(FePartnerRfq s) {
            FePartnerRfq d = new FePartnerRfq();
            d.setId(s.getId());
            d.setRfqNo(s.getRfqNo());
            d.setTitle(s.getTitle());
            d.setCategory(s.getCategory());
            d.setItems(s.getItems());
            d.setStatus(s.getStatus());
            d.setStrategy(s.getStrategy());
            d.setInvitedCount(s.getInvitedCount());
            d.setDeadline(s.getDeadline());
            d.setCreatedAt(s.getCreatedAt());
            d.setBuyer(s.getBuyer());
            d.setEstAmount(s.getEstAmount());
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

    private static final class FakeQuoteRepository implements FePartnerRfqQuoteRepository {
        private final Map<Long, FePartnerRfqQuote> rows = new LinkedHashMap<>();
        private long idSeq = 2000L;

        @Override
        public PageResult<FePartnerRfqQuote> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                  Long rfqId, Long partnerId, String status, String sort, String orderDirection) {
            List<FePartnerRfqQuote> alive = new ArrayList<>();
            for (FePartnerRfqQuote q : rows.values()) {
                if ("1".equals(q.getDelFlag())) {
                    continue;
                }
                if (rfqId != null && !rfqId.equals(q.getRfqId())) {
                    continue;
                }
                alive.add(copy(q));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public List<FePartnerRfqQuote> selectByRfqId(Long rfqId) {
            List<FePartnerRfqQuote> list = new ArrayList<>();
            for (FePartnerRfqQuote q : rows.values()) {
                if (!"1".equals(q.getDelFlag()) && Objects.equals(q.getRfqId(), rfqId)) {
                    list.add(copy(q));
                }
            }
            return list;
        }

        @Override
        public FePartnerRfqQuote selectById(Long id) {
            FePartnerRfqQuote q = rows.get(id);
            return q == null || "1".equals(q.getDelFlag()) ? null : copy(q);
        }

        @Override
        public FePartnerRfqQuote selectActiveByRfqAndPartner(Long rfqId, Long partnerId) {
            for (FePartnerRfqQuote q : rows.values()) {
                if (!"1".equals(q.getDelFlag()) && Objects.equals(q.getRfqId(), rfqId)
                        && Objects.equals(q.getPartnerId(), partnerId) && !"rejected".equals(q.getStatus())) {
                    return copy(q);
                }
            }
            return null;
        }

        @Override
        public Long insert(FePartnerRfqQuote entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerRfqQuote entity) {
            FePartnerRfqQuote stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerRfqQuote next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerRfqQuote q = rows.get(id);
                if (q != null && !"1".equals(q.getDelFlag())) {
                    q.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public int deleteByRfqId(Long rfqId) {
            int c = 0;
            for (FePartnerRfqQuote q : rows.values()) {
                if (!"1".equals(q.getDelFlag()) && Objects.equals(q.getRfqId(), rfqId)) {
                    q.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerRfqQuote copy(FePartnerRfqQuote s) {
            FePartnerRfqQuote d = new FePartnerRfqQuote();
            d.setId(s.getId());
            d.setRfqId(s.getRfqId());
            d.setPartnerId(s.getPartnerId());
            d.setQuotedAt(s.getQuotedAt());
            d.setLines(s.getLines());
            d.setTaxRate(s.getTaxRate());
            d.setLeadDays(s.getLeadDays());
            d.setPaymentTerm(s.getPaymentTerm());
            d.setValidUntil(s.getValidUntil());
            d.setStatus(s.getStatus());
            d.setScore(s.getScore());
            d.setNote(s.getNote());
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

    private static final class FakeAwardRepository implements FePartnerAwardRepository {
        private final Map<Long, FePartnerAward> rows = new LinkedHashMap<>();
        private long idSeq = 3000L;

        @Override
        public PageResult<FePartnerAward> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                               Long rfqId, Long partnerId, String sort, String orderDirection) {
            List<FePartnerAward> alive = new ArrayList<>();
            for (FePartnerAward a : rows.values()) {
                if (!"1".equals(a.getDelFlag()) && (rfqId == null || rfqId.equals(a.getRfqId()))) {
                    alive.add(copy(a));
                }
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public List<FePartnerAward> selectByRfqId(Long rfqId) {
            List<FePartnerAward> list = new ArrayList<>();
            for (FePartnerAward a : rows.values()) {
                if (!"1".equals(a.getDelFlag()) && Objects.equals(a.getRfqId(), rfqId)) {
                    list.add(copy(a));
                }
            }
            return list;
        }

        @Override
        public Long insert(FePartnerAward entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int deleteByRfqId(Long rfqId) {
            int c = 0;
            for (FePartnerAward a : rows.values()) {
                if (!"1".equals(a.getDelFlag()) && Objects.equals(a.getRfqId(), rfqId)) {
                    a.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerAward copy(FePartnerAward s) {
            FePartnerAward d = new FePartnerAward();
            d.setId(s.getId());
            d.setRfqId(s.getRfqId());
            d.setPartnerId(s.getPartnerId());
            d.setShare(s.getShare());
            d.setAmount(s.getAmount());
            d.setReason(s.getReason());
            d.setAwardedBy(s.getAwardedBy());
            d.setAwardedAt(s.getAwardedAt());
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

        void put(Long id, String shortName) {
            FePartner p = new FePartner();
            p.setId(id);
            p.setShortName(shortName);
            p.setName(shortName);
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
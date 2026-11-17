package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerDealAcceptCmd;
import org.flowengine.partner.application.cmd.PartnerDealAttributionCmd;
import org.flowengine.partner.application.cmd.PartnerOffPortalDealCmd;
import org.flowengine.partner.application.service.impl.FePartnerOffPortalDealServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOffPortalDeal;
import org.flowengine.partner.domain.query.FePartnerOffPortalDealQuery;
import org.flowengine.partner.domain.repository.FePartnerOffPortalDealRepository;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 门户外报备应用服务契约口径测试（契约 04 卷 §4.5 offPortalDeal，owner 档）。
 * 钉住必填守卫序与来源/归因枚举、缺省（submitted/sourced/0）、通用 update 不收状态与归因、
 * accept 归因合计上限（排除自身与 rejected）+ 同伙伴同客户保护期唯一、attribution 部分调整与上限文案差异。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerOffPortalDealServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "门户外报备不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该门户外报备";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerOffPortalDealServiceImpl service = new FePartnerOffPortalDealServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("门户外报备信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("伙伴名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerOffPortalDealCmd())).getMessage());
            PartnerOffPortalDealCmd cmd = cmd("华东伙伴", 101L, "客户甲", "OPP-1", "email", "2026-11-10");
            cmd.setPartnerId(null);
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPartnerId(101L);
            cmd.setCustomer(null);
            assertEquals("客户名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setCustomer("客户甲");
            cmd.setOpportunityId(null);
            assertEquals("机会号为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setOpportunityId("OPP-1");
            cmd.setSource(null);
            assertEquals("来源为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setSource("unknown");
            assertEquals("报备来源不正确，应为 email/link/im",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setSource("email");
            cmd.setSubmittedAt(null);
            assertEquals("报备日期为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setSubmittedAt("2026-11-10");
            cmd.setSubmittedAt("2026/11/10");
            assertTrue(assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage()
                    .endsWith("格式不正确，应为 yyyy-MM-dd"));
            cmd.setSubmittedAt("2026-11-10");
            cmd.setAttributionType("unknown");
            assertEquals("归因类型不正确，应为 sourced/influenced",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setAttributionType(null);
            cmd.setAttributionPercent(new BigDecimal("150"));
            assertEquals("归因比例需在 0% ~ 100% 之间",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setAttributionPercent(null);
            Long id = service.create(cmd);
            FePartnerOffPortalDeal e = repo.selectById(id);
            assertEquals("submitted", e.getStatus(), "新建 submitted");
            assertEquals("sourced", e.getAttributionType(), "attributionType 缺省 sourced");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getAttributionPercent()), "attributionPercent 缺省 0");
            assertEquals("", e.getContact());
            assertEquals("", e.getToken());
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getAmount()));
            assertEquals(ME, e.getOwnerId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 修改_不收状态与归因字段() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd("华东伙伴", 101L, "客户甲", "OPP-1", "email", "2026-11-10"));
            assertEquals("门户外报备 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());

            PartnerOffPortalDealCmd partial = new PartnerOffPortalDealCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setContact("张三");
            partial.setAmount(new BigDecimal("30"));
            // cmd 本身不含 status 字段；归因字段虽可传但服务层忽略
            partial.setAttributionType("influenced");
            partial.setAttributionPercent(new BigDecimal("80"));
            service.update(partial);
            FePartnerOffPortalDeal after = repo.selectById(id);
            assertEquals("张三", after.getContact());
            assertEquals(0, new BigDecimal("30").compareTo(after.getAmount()));
            assertEquals("submitted", after.getStatus(), "通用 update 不改 status");
            assertEquals("sourced", after.getAttributionType(), "通用 update 不收归因类型");
            assertEquals(0, BigDecimal.ZERO.compareTo(after.getAttributionPercent()), "通用 update 不收归因比例");
            assertEquals(2, after.getVersion());

            PartnerOffPortalDealCmd wrongVersion = new PartnerOffPortalDealCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());
        }
    }

    @Test
    void 受理_守卫序与归因上限() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("门户外报备 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.accept(null)).getMessage());
            assertEquals("门户外报备 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.accept(new PartnerDealAcceptCmd())).getMessage());
            PartnerDealAcceptCmd noAccepted = new PartnerDealAcceptCmd();
            noAccepted.setId(1L);
            assertEquals("受理参数不能为空",
                    assertThrows(ServiceException.class, () -> service.accept(noAccepted)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.accept(acceptCmd(999999L, true))).getMessage());

            // 同机会已有 60% 归因（accepted），自身 50% → 合计 110% 拦截
            seedDeal(101L, "客户乙", "OPP-1", "accepted", "60");
            PartnerOffPortalDealCmd cmd = cmd("华东伙伴", 101L, "客户甲", "OPP-1", "email", "2026-11-10");
            cmd.setAttributionPercent(new BigDecimal("50"));
            Long id = service.create(cmd);
            String msg = assertThrows(ServiceException.class, () -> service.accept(acceptCmd(id, true))).getMessage();
            assertTrue(msg.contains("OPP-1"), "文案含机会号");
            assertTrue(msg.contains("超过 100%，不能受理"), "accept 上限文案带「不能受理」后缀");
            assertEquals("submitted", repo.selectById(id).getStatus(), "拦截不改状态");

            // 降到 40% → 合计 100% 放行
            PartnerDealAttributionCmd lower = new PartnerDealAttributionCmd();
            lower.setAttributionPercent(new BigDecimal("40"));
            service.attribution(id, lower);
            service.accept(acceptCmd(id, true));
            assertEquals("accepted", repo.selectById(id).getStatus());

            // 驳回分支
            Long id2 = service.create(cmd("华东伙伴", 101L, "客户丙", "OPP-2", "link", "2026-11-11"));
            service.accept(acceptCmd(id2, false));
            assertEquals("rejected", repo.selectById(id2).getStatus());

            // rejected 不计入归因合计：同机会 rejected 80% + 自身 50% 可受理
            seedDeal(101L, "客户丁", "OPP-3", "rejected", "80");
            PartnerOffPortalDealCmd cmd3 = cmd("华东伙伴", 101L, "客户戊", "OPP-3", "im", "2026-11-12");
            cmd3.setAttributionPercent(new BigDecimal("50"));
            Long id3 = service.create(cmd3);
            service.accept(acceptCmd(id3, true));
            assertEquals("accepted", repo.selectById(id3).getStatus());
        }
    }

    @Test
    void 受理_同伙伴同客户保护期唯一() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            seedDeal(101L, "客户甲", "OPP-OTHER", "accepted", "30");
            PartnerOffPortalDealCmd cmd = cmd("华东伙伴", 101L, "客户甲", "OPP-1", "email", "2026-11-10");
            cmd.setAttributionPercent(new BigDecimal("30"));
            Long id = service.create(cmd);
            String msg = assertThrows(ServiceException.class, () -> service.accept(acceptCmd(id, true))).getMessage();
            assertTrue(msg.contains("客户「客户甲」在保护期内已有生效报备，不能重复受理"), "客户唯一文案");
            assertEquals("submitted", repo.selectById(id).getStatus());

            // 不同客户可受理
            PartnerOffPortalDealCmd cmd2 = cmd("华东伙伴", 101L, "客户己", "OPP-1", "email", "2026-11-10");
            cmd2.setAttributionPercent(new BigDecimal("30"));
            Long id2 = service.create(cmd2);
            service.accept(acceptCmd(id2, true));
            assertEquals("accepted", repo.selectById(id2).getStatus());

            // 越权受理 403
            Long otherId = seedOther();
            ServiceException ex = assertThrows(ServiceException.class, () -> service.accept(acceptCmd(otherId, true)));
            assertEquals(FORBIDDEN, ex.getMessage());
            assertEquals(Integer.valueOf(403), ex.getCode());
        }
    }

    @Test
    void 归因调整_守卫与上限文案差异() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.attribution(999999L, new PartnerDealAttributionCmd())).getMessage());
            seedDeal(101L, "客户乙", "OPP-1", "accepted", "60");
            PartnerOffPortalDealCmd cmd = cmd("华东伙伴", 101L, "客户甲", "OPP-1", "email", "2026-11-10");
            cmd.setAttributionPercent(new BigDecimal("50"));
            Long id = service.create(cmd);

            assertEquals("归因调整信息不能为空",
                    assertThrows(ServiceException.class, () -> service.attribution(id, null)).getMessage());
            PartnerDealAttributionCmd badRange = new PartnerDealAttributionCmd();
            badRange.setAttributionPercent(new BigDecimal("-1"));
            assertEquals("归因比例需在 0% ~ 100% 之间",
                    assertThrows(ServiceException.class, () -> service.attribution(id, badRange)).getMessage());

            PartnerDealAttributionCmd over = new PartnerDealAttributionCmd();
            over.setAttributionPercent(new BigDecimal("50"));
            String msg = assertThrows(ServiceException.class, () -> service.attribution(id, over)).getMessage();
            assertTrue(msg.contains("超过 100%"));
            assertFalse(msg.contains("不能受理"), "attribution 上限文案无「不能受理」后缀");

            PartnerDealAttributionCmd ok = new PartnerDealAttributionCmd();
            ok.setAttributionPercent(new BigDecimal("40"));
            ok.setAttributionType("influenced");
            service.attribution(id, ok);
            FePartnerOffPortalDeal after = repo.selectById(id);
            assertEquals(0, new BigDecimal("40").compareTo(after.getAttributionPercent()));
            assertEquals("influenced", after.getAttributionType());
            assertEquals("submitted", after.getStatus(), "归因调整不改状态");

            // 越权调整 403
            Long otherId = seedOther();
            ServiceException ex = assertThrows(ServiceException.class, () -> service.attribution(otherId, ok));
            assertEquals(FORBIDDEN, ex.getMessage());
            assertEquals(Integer.valueOf(403), ex.getCode());
        }
    }

    @Test
    void 详情删除与分页_守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("门户外报备 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的门户外报备",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的门户外报备",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long id = service.create(cmd("华东伙伴", 101L, "客户甲", "OPP-1", "email", "2026-11-10"));
            seedOther();
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerOffPortalDealQuery allQuery = new FePartnerOffPortalDealQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerOffPortalDeal> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());

            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerOffPortalDealQuery allQuery = new FePartnerOffPortalDealQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "超管 all 不收敛");
        }
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    private static MockedStatic<LoginHelper> loginAsAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(1L);
        login.when(LoginHelper::getDeptId).thenReturn(100L);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超管");
        login.when(LoginHelper::getDeptName).thenReturn("管理部");
        return login;
    }

    private static PartnerOffPortalDealCmd cmd(String partnerName, Long partnerId, String customer,
                                               String opportunityId, String source, String submittedAt) {
        PartnerOffPortalDealCmd cmd = new PartnerOffPortalDealCmd();
        cmd.setPartnerName(partnerName);
        cmd.setPartnerId(partnerId);
        cmd.setCustomer(customer);
        cmd.setOpportunityId(opportunityId);
        cmd.setSource(source);
        cmd.setSubmittedAt(submittedAt);
        return cmd;
    }

    private static PartnerDealAcceptCmd acceptCmd(Long id, boolean accepted) {
        PartnerDealAcceptCmd cmd = new PartnerDealAcceptCmd();
        cmd.setId(id);
        cmd.setAccepted(accepted);
        return cmd;
    }

    private void seedDeal(Long partnerId, String customer, String opportunityId, String status, String percent) {
        FePartnerOffPortalDeal e = new FePartnerOffPortalDeal();
        e.setPartnerName("华东伙伴");
        e.setPartnerId(partnerId);
        e.setCustomer(customer);
        e.setOpportunityId(opportunityId);
        e.setContact("");
        e.setAmount(BigDecimal.ZERO);
        e.setSource("email");
        e.setSubmittedAt("2026-11-01");
        e.setStatus(status);
        e.setAttributionType("sourced");
        e.setAttributionPercent(new BigDecimal(percent));
        e.setToken("");
        e.setOwnerId(ME);
        e.setOwnerName("测试员");
        e.setDeptId(MY_DEPT);
        e.setDeptName("测试部");
        e.setVersion(1);
        e.setDelFlag("0");
        repo.insert(e);
    }

    private Long seedOther() {
        FePartnerOffPortalDeal e = new FePartnerOffPortalDeal();
        e.setPartnerName("他人伙伴");
        e.setPartnerId(102L);
        e.setCustomer("他人客户");
        e.setOpportunityId("OPP-X");
        e.setContact("");
        e.setAmount(BigDecimal.ZERO);
        e.setSource("email");
        e.setSubmittedAt("2026-11-01");
        e.setStatus("submitted");
        e.setAttributionType("sourced");
        e.setAttributionPercent(BigDecimal.ZERO);
        e.setToken("");
        e.setOwnerId(OTHER);
        e.setOwnerName("其他人");
        e.setDeptId(OTHER_DEPT);
        e.setDeptName("其他部");
        e.setVersion(1);
        e.setDelFlag("0");
        return repo.insert(e);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    private static final class FakeRepository implements FePartnerOffPortalDealRepository {
        private final Map<Long, FePartnerOffPortalDeal> rows = new LinkedHashMap<>();
        private long idSeq = 2160L;
        boolean failNextUpdate;

        private List<FePartnerOffPortalDeal> alive() {
            List<FePartnerOffPortalDeal> result = new ArrayList<>();
            for (FePartnerOffPortalDeal o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerOffPortalDeal> selectPage(int pageNum, int pageSize, FePartnerOffPortalDealQuery query) {
            List<FePartnerOffPortalDeal> visible = new ArrayList<>();
            for (FePartnerOffPortalDeal o : alive()) {
                if (query.getOwnerId() != null && !Objects.equals(o.getOwnerId(), query.getOwnerId())) {
                    continue;
                }
                if (query.getDeptId() != null && !Objects.equals(o.getDeptId(), query.getDeptId())) {
                    continue;
                }
                visible.add(o);
            }
            return slice(visible, pageNum, pageSize);
        }

        @Override
        public FePartnerOffPortalDeal selectById(Long id) {
            FePartnerOffPortalDeal o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerOffPortalDeal> selectByOpportunityId(String opportunityId) {
            List<FePartnerOffPortalDeal> result = new ArrayList<>();
            for (FePartnerOffPortalDeal o : alive()) {
                if (Objects.equals(o.getOpportunityId(), opportunityId)) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public List<FePartnerOffPortalDeal> selectAcceptedByPartnerAndCustomer(Long partnerId, String customer) {
            List<FePartnerOffPortalDeal> result = new ArrayList<>();
            for (FePartnerOffPortalDeal o : alive()) {
                if (Objects.equals(o.getPartnerId(), partnerId) && Objects.equals(o.getCustomer(), customer)
                        && "accepted".equals(o.getStatus())) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public Long insert(FePartnerOffPortalDeal entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerOffPortalDeal entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerOffPortalDeal stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerOffPortalDeal next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerOffPortalDeal o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerOffPortalDeal copy(FePartnerOffPortalDeal s) {
            FePartnerOffPortalDeal d = new FePartnerOffPortalDeal();
            d.setId(s.getId());
            d.setPartnerName(s.getPartnerName());
            d.setPartnerId(s.getPartnerId());
            d.setCustomer(s.getCustomer());
            d.setOpportunityId(s.getOpportunityId());
            d.setContact(s.getContact());
            d.setAmount(s.getAmount());
            d.setSource(s.getSource());
            d.setSubmittedAt(s.getSubmittedAt());
            d.setStatus(s.getStatus());
            d.setAttributionType(s.getAttributionType());
            d.setAttributionPercent(s.getAttributionPercent());
            d.setToken(s.getToken());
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
}
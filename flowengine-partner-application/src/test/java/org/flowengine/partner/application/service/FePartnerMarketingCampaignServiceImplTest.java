package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerMarketingCampaignCmd;
import org.flowengine.partner.application.service.impl.FePartnerMarketingCampaignServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.domain.query.FePartnerMarketingCampaignQuery;
import org.flowengine.partner.domain.repository.FePartnerMarketingCampaignRepository;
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
 * 联合营销活动应用服务契约口径测试（契约 04 卷 §4.5 marketingCampaign，owner 档）。
 * 钉住必填守卫序与日期/类型枚举、新建强制三统计字段 0、status 缺省 draft、
 * 通用 update 收统计字段、settle 无状态守卫直落 settled、越权 403。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerMarketingCampaignServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "联合营销活动不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该联合营销活动";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerMarketingCampaignServiceImpl service = new FePartnerMarketingCampaignServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("联合营销活动信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("活动名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerMarketingCampaignCmd())).getMessage());
            PartnerMarketingCampaignCmd cmd = cmd("双十一联合促销", 101L, "tcma", "2026-11-01", "2026-11-30");
            cmd.setPartnerId(null);
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPartnerId(101L);
            cmd.setType(null);
            assertEquals("活动类型为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setType("unknown");
            assertEquals("活动类型不正确，应为 tcma/mdf_coop",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setType("tcma");
            cmd.setStartDate(null);
            assertEquals("开始日期为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setStartDate("2026-11-01");
            cmd.setEndDate(null);
            assertEquals("结束日期为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setEndDate("2026-11-30");
            cmd.setStartDate("2026/11/01");
            assertTrue(assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage()
                    .endsWith("格式不正确，应为 yyyy-MM-dd"));
            cmd.setStartDate("2026-11-01");
            cmd.setStatus("unknown");
            assertEquals("活动状态不正确，应为 draft/running/settled/closed",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            // 即使传入统计字段，新建也强制 0
            cmd.setStatus(null);
            cmd.setUsedAmount(new BigDecimal("99"));
            cmd.setLeads(88);
            cmd.setConversion(new BigDecimal("0.5"));
            cmd.setBudget(new BigDecimal("20"));
            Long id = service.create(cmd);
            FePartnerMarketingCampaign e = repo.selectById(id);
            assertEquals("draft", e.getStatus(), "status 缺省 draft");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getUsedAmount()), "usedAmount 强制 0");
            assertEquals(0, e.getLeads(), "leads 强制 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getConversion()), "conversion 强制 0");
            assertEquals(0, new BigDecimal("20").compareTo(e.getBudget()), "budget 尊重入参");
            assertEquals("", e.getOwner(), "owner 缺省空串");
            assertEquals(ME, e.getOwnerId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 修改_收统计字段与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd("双十一联合促销", 101L, "tcma", "2026-11-01", "2026-11-30"));
            assertEquals("联合营销活动 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());

            PartnerMarketingCampaignCmd partial = new PartnerMarketingCampaignCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setUsedAmount(new BigDecimal("6.5"));
            partial.setLeads(30);
            partial.setConversion(new BigDecimal("0.2"));
            partial.setStatus("running");
            service.update(partial);
            FePartnerMarketingCampaign after = repo.selectById(id);
            assertEquals(0, new BigDecimal("6.5").compareTo(after.getUsedAmount()), "通用 update 收统计字段");
            assertEquals(30, after.getLeads());
            assertEquals(0, new BigDecimal("0.2").compareTo(after.getConversion()));
            assertEquals("running", after.getStatus());
            assertEquals("双十一联合促销", after.getName(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerMarketingCampaignCmd wrongVersion = new PartnerMarketingCampaignCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerMarketingCampaignCmd conflict = new PartnerMarketingCampaignCmd();
            conflict.setId(id);
            conflict.setVersion(2);
            repo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
        }
    }

    @Test
    void 结算_无状态守卫与越权() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.settle(999999L)).getMessage());
            Long id = service.create(cmd("双十一联合促销", 101L, "tcma", "2026-11-01", "2026-11-30"));
            service.settle(id);
            assertEquals("settled", repo.selectById(id).getStatus());
            // 无守卫：已结算可再次结算（幂等落值）
            service.settle(id);
            assertEquals("settled", repo.selectById(id).getStatus());

            Long otherId = seedOther();
            ServiceException ex = assertThrows(ServiceException.class, () -> service.settle(otherId));
            assertEquals(FORBIDDEN, ex.getMessage());
            assertEquals(Integer.valueOf(403), ex.getCode());
            assertEquals("draft", repo.selectById(otherId).getStatus(), "越权结算不得落库");
        }
    }

    @Test
    void 详情删除与分页_守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("联合营销活动 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的联合营销活动",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的联合营销活动",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long id = service.create(cmd("双十一联合促销", 101L, "tcma", "2026-11-01", "2026-11-30"));
            seedOther();
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerMarketingCampaignQuery allQuery = new FePartnerMarketingCampaignQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerMarketingCampaign> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());

            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerMarketingCampaignQuery allQuery = new FePartnerMarketingCampaignQuery();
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

    private static PartnerMarketingCampaignCmd cmd(String name, Long partnerId, String type,
                                                   String startDate, String endDate) {
        PartnerMarketingCampaignCmd cmd = new PartnerMarketingCampaignCmd();
        cmd.setName(name);
        cmd.setPartnerId(partnerId);
        cmd.setType(type);
        cmd.setStartDate(startDate);
        cmd.setEndDate(endDate);
        return cmd;
    }

    private Long seedOther() {
        FePartnerMarketingCampaign e = new FePartnerMarketingCampaign();
        e.setName("他人活动");
        e.setPartnerId(102L);
        e.setType("mdf_coop");
        e.setBudget(BigDecimal.ZERO);
        e.setUsedAmount(BigDecimal.ZERO);
        e.setStatus("draft");
        e.setStartDate("2026-11-01");
        e.setEndDate("2026-11-30");
        e.setLeads(0);
        e.setConversion(BigDecimal.ZERO);
        e.setOwner("");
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

    private static final class FakeRepository implements FePartnerMarketingCampaignRepository {
        private final Map<Long, FePartnerMarketingCampaign> rows = new LinkedHashMap<>();
        private long idSeq = 2140L;
        boolean failNextUpdate;

        private List<FePartnerMarketingCampaign> alive() {
            List<FePartnerMarketingCampaign> result = new ArrayList<>();
            for (FePartnerMarketingCampaign o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerMarketingCampaign> selectPage(int pageNum, int pageSize, FePartnerMarketingCampaignQuery query) {
            List<FePartnerMarketingCampaign> visible = new ArrayList<>();
            for (FePartnerMarketingCampaign o : alive()) {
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
        public FePartnerMarketingCampaign selectById(Long id) {
            FePartnerMarketingCampaign o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerMarketingCampaign entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerMarketingCampaign entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerMarketingCampaign stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerMarketingCampaign next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerMarketingCampaign o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerMarketingCampaign copy(FePartnerMarketingCampaign s) {
            FePartnerMarketingCampaign d = new FePartnerMarketingCampaign();
            d.setId(s.getId());
            d.setName(s.getName());
            d.setPartnerId(s.getPartnerId());
            d.setType(s.getType());
            d.setBudget(s.getBudget());
            d.setUsedAmount(s.getUsedAmount());
            d.setStatus(s.getStatus());
            d.setStartDate(s.getStartDate());
            d.setEndDate(s.getEndDate());
            d.setLeads(s.getLeads());
            d.setConversion(s.getConversion());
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
}
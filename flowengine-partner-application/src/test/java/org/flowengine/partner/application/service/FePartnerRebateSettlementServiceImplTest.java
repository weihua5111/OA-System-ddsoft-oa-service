package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerRebateSettlementCmd;
import org.flowengine.partner.application.service.impl.FePartnerRebateSettlementServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.domain.query.FePartnerRebateSettlementQuery;
import org.flowengine.partner.domain.repository.FePartnerRebateSettlementRepository;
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
import static org.mockito.Mockito.mockStatic;

/**
 * 返利结算应用服务契约口径测试（契约 04 卷通用资源 rebateSettlement / 附录 A.38，owner 档）。
 * 钉住必填守卫序、金额缺省 0、status 缺省 calc、归属落登录人、部分更新 + version、
 * 越权 403、列表 mine/dept/all 三档收敛与降级。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerRebateSettlementServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "返利结算不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该返利结算";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerRebateSettlementServiceImpl service = new FePartnerRebateSettlementServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("返利结算信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerRebateSettlementCmd())).getMessage());
            PartnerRebateSettlementCmd cmd = cmd("华东经销", "年度返利", "2026-11");
            cmd.setDealer(null);
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setDealer("华东经销");
            cmd.setPolicy(null);
            assertEquals("政策名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPolicy("年度返利");
            cmd.setPeriod(null);
            assertEquals("结算期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPeriod("2026-11");
            cmd.setStatus("unknown");
            assertEquals("返利结算状态不正确，应为 calc/confirmed/paid",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setStatus(null);
            Long id = service.create(cmd);
            FePartnerRebateSettlement e = repo.selectById(id);
            assertEquals("calc", e.getStatus(), "status 缺省 calc");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getBase()), "base 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getRate()), "rate 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getAmount()), "amount 缺省 0");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals("测试部", e.getDeptName());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 修改_部分更新与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd("华东经销", "年度返利", "2026-11"));
            PartnerRebateSettlementCmd partial = new PartnerRebateSettlementCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setAmount(new BigDecimal("12.5"));
            partial.setStatus("confirmed");
            service.update(partial);
            FePartnerRebateSettlement after = repo.selectById(id);
            assertEquals(0, new BigDecimal("12.5").compareTo(after.getAmount()));
            assertEquals("confirmed", after.getStatus());
            assertEquals("华东经销", after.getDealer(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerRebateSettlementCmd wrongVersion = new PartnerRebateSettlementCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerRebateSettlementCmd blankDealer = new PartnerRebateSettlementCmd();
            blankDealer.setId(id);
            blankDealer.setVersion(2);
            blankDealer.setDealer(" ");
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankDealer)).getMessage());

            // 他人单据：修改同样被 403 拦截
            Long otherId = seedOther();
            PartnerRebateSettlementCmd cross = new PartnerRebateSettlementCmd();
            cross.setId(otherId);
            cross.setVersion(1);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cross));
            assertEquals(FORBIDDEN, ex.getMessage());
            assertEquals(Integer.valueOf(403), ex.getCode());
        }
    }

    @Test
    void 详情删除_存在性与越权守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("返利结算 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的返利结算",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的返利结算",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long otherId = seedOther();
            ServiceException detailEx = assertThrows(ServiceException.class, () -> service.detail(otherId));
            assertEquals(FORBIDDEN, detailEx.getMessage());
            assertEquals(Integer.valueOf(403), detailEx.getCode());
            ServiceException removeEx = assertThrows(ServiceException.class, () -> service.remove(List.of(otherId)));
            assertEquals(FORBIDDEN, removeEx.getMessage());
            assertNotNull(repo.selectById(otherId), "越权删除不得落库");

            Long id = service.create(cmd("华东经销", "年度返利", "2026-11"));
            assertNotNull(service.detail(id));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd("我的结算", "年度返利", "2026-11"));
            seedOther();
            seedColleague();

            // 默认 mine：只看自己
            PageResult<FePartnerRebateSettlement> mine = service.page(1, 10, null);
            assertEquals(1, mine.getTotal());
            assertEquals("我的结算", mine.getRows().get(0).getDealer());

            // dept：同部门可见（同事单据 deptId=MY_DEPT）
            FePartnerRebateSettlementQuery deptQuery = new FePartnerRebateSettlementQuery();
            deptQuery.setScope("dept");
            assertEquals(2, service.page(1, 10, deptQuery).getTotal());

            // all 非超管降级 mine
            FePartnerRebateSettlementQuery allQuery = new FePartnerRebateSettlementQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal());

            // 未知 scope 按 mine
            FePartnerRebateSettlementQuery unknown = new FePartnerRebateSettlementQuery();
            unknown.setScope("whatever");
            assertEquals(1, service.page(1, 10, unknown).getTotal());

            // 页码归一
            PageResult<FePartnerRebateSettlement> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerRebateSettlementQuery allQuery = new FePartnerRebateSettlementQuery();
            allQuery.setScope("all");
            assertEquals(3, service.page(1, 10, allQuery).getTotal(), "超管 all 不收敛");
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

    private static PartnerRebateSettlementCmd cmd(String dealer, String policy, String period) {
        PartnerRebateSettlementCmd cmd = new PartnerRebateSettlementCmd();
        cmd.setDealer(dealer);
        cmd.setPolicy(policy);
        cmd.setPeriod(period);
        return cmd;
    }

    private Long seedOther() {
        FePartnerRebateSettlement e = new FePartnerRebateSettlement();
        e.setDealer("他人结算");
        e.setPolicy("年度返利");
        e.setPeriod("2026-11");
        e.setBase(BigDecimal.ZERO);
        e.setRate(BigDecimal.ZERO);
        e.setAmount(BigDecimal.ZERO);
        e.setStatus("calc");
        e.setOwnerId(OTHER);
        e.setOwnerName("其他人");
        e.setDeptId(OTHER_DEPT);
        e.setDeptName("其他部");
        e.setVersion(1);
        e.setDelFlag("0");
        return repo.insert(e);
    }

    private void seedColleague() {
        FePartnerRebateSettlement e = new FePartnerRebateSettlement();
        e.setDealer("同事结算");
        e.setPolicy("年度返利");
        e.setPeriod("2026-11");
        e.setBase(BigDecimal.ZERO);
        e.setRate(BigDecimal.ZERO);
        e.setAmount(BigDecimal.ZERO);
        e.setStatus("calc");
        e.setOwnerId(OTHER);
        e.setOwnerName("同事");
        e.setDeptId(MY_DEPT);
        e.setDeptName("测试部");
        e.setVersion(1);
        e.setDelFlag("0");
        repo.insert(e);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    private static final class FakeRepository implements FePartnerRebateSettlementRepository {
        private final Map<Long, FePartnerRebateSettlement> rows = new LinkedHashMap<>();
        private long idSeq = 1980L;
        boolean failNextUpdate;

        private List<FePartnerRebateSettlement> alive() {
            List<FePartnerRebateSettlement> result = new ArrayList<>();
            for (FePartnerRebateSettlement o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerRebateSettlement> selectPage(int pageNum, int pageSize, FePartnerRebateSettlementQuery query) {
            List<FePartnerRebateSettlement> visible = new ArrayList<>();
            for (FePartnerRebateSettlement o : alive()) {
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
        public List<FePartnerRebateSettlement> selectByDealer(String dealer) {
            if (dealer == null || dealer.isBlank()) {
                return List.of();
            }
            List<FePartnerRebateSettlement> result = new ArrayList<>();
            for (FePartnerRebateSettlement o : alive()) {
                if (dealer.equals(o.getDealer())) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public FePartnerRebateSettlement selectById(Long id) {
            FePartnerRebateSettlement o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerRebateSettlement entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerRebateSettlement entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerRebateSettlement stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerRebateSettlement next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerRebateSettlement o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerRebateSettlement copy(FePartnerRebateSettlement s) {
            FePartnerRebateSettlement d = new FePartnerRebateSettlement();
            d.setId(s.getId());
            d.setDealer(s.getDealer());
            d.setPolicy(s.getPolicy());
            d.setPeriod(s.getPeriod());
            d.setBase(s.getBase());
            d.setRate(s.getRate());
            d.setAmount(s.getAmount());
            d.setStatus(s.getStatus());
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
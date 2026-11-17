package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerPerformanceCmd;
import org.flowengine.partner.application.service.impl.FePartnerPerformanceServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPerformance;
import org.flowengine.partner.domain.query.FePartnerPerformanceQuery;
import org.flowengine.partner.domain.repository.FePartnerPerformanceRepository;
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
 * 绩效快照应用服务契约口径测试（契约 05 卷 §5.1 桥接 performance / 附录 A.31，owner 档）。
 * 钉住必填守卫序、数值缺省 0、grade 缺省空串、归属落登录人、部分更新 + version、
 * 越权 403、列表 mine/dept/all 三档收敛与降级。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPerformanceServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "绩效快照不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该绩效快照";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerPerformanceServiceImpl service = new FePartnerPerformanceServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("绩效快照信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("供应商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerPerformanceCmd())).getMessage());
            PartnerPerformanceCmd cmd = cmd("华东供应商");
            cmd.setSupplier(null);
            assertEquals("供应商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setSupplier("华东供应商");

            Long id = service.create(cmd);
            FePartnerPerformance e = repo.selectById(id);
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getQ()), "q 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getC()), "c 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getD()), "d 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getS()), "s 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getTotal()), "total 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getTrend()), "trend 缺省 0");
            assertEquals("", e.getGrade(), "grade 缺省空串");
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
            Long id = service.create(cmd("华东供应商"));
            PartnerPerformanceCmd partial = new PartnerPerformanceCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setTotal(new BigDecimal("88.5"));
            partial.setGrade("B");
            service.update(partial);
            FePartnerPerformance after = repo.selectById(id);
            assertEquals(0, new BigDecimal("88.5").compareTo(after.getTotal()));
            assertEquals("B", after.getGrade());
            assertEquals("华东供应商", after.getSupplier(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerPerformanceCmd wrongVersion = new PartnerPerformanceCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerPerformanceCmd blankSupplier = new PartnerPerformanceCmd();
            blankSupplier.setId(id);
            blankSupplier.setVersion(2);
            blankSupplier.setSupplier(" ");
            assertEquals("供应商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankSupplier)).getMessage());

            Long otherId = seedOther();
            PartnerPerformanceCmd cross = new PartnerPerformanceCmd();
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
            assertEquals("绩效快照 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的绩效快照",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的绩效快照",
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

            Long id = service.create(cmd("华东供应商"));
            assertNotNull(service.detail(id));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd("我的绩效"));
            seedOther();
            seedColleague();

            PageResult<FePartnerPerformance> mine = service.page(1, 10, null);
            assertEquals(1, mine.getTotal());
            assertEquals("我的绩效", mine.getRows().get(0).getSupplier());

            FePartnerPerformanceQuery deptQuery = new FePartnerPerformanceQuery();
            deptQuery.setScope("dept");
            assertEquals(2, service.page(1, 10, deptQuery).getTotal());

            FePartnerPerformanceQuery allQuery = new FePartnerPerformanceQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal());

            FePartnerPerformanceQuery unknown = new FePartnerPerformanceQuery();
            unknown.setScope("whatever");
            assertEquals(1, service.page(1, 10, unknown).getTotal());

            PageResult<FePartnerPerformance> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerPerformanceQuery allQuery = new FePartnerPerformanceQuery();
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

    private static PartnerPerformanceCmd cmd(String supplier) {
        PartnerPerformanceCmd cmd = new PartnerPerformanceCmd();
        cmd.setSupplier(supplier);
        return cmd;
    }

    private Long seedOther() {
        FePartnerPerformance e = new FePartnerPerformance();
        e.setSupplier("他人绩效");
        e.setQ(BigDecimal.ZERO);
        e.setC(BigDecimal.ZERO);
        e.setD(BigDecimal.ZERO);
        e.setS(BigDecimal.ZERO);
        e.setTotal(BigDecimal.ZERO);
        e.setGrade("");
        e.setTrend(BigDecimal.ZERO);
        e.setOwnerId(OTHER);
        e.setOwnerName("其他人");
        e.setDeptId(OTHER_DEPT);
        e.setDeptName("其他部");
        e.setVersion(1);
        e.setDelFlag("0");
        return repo.insert(e);
    }

    private void seedColleague() {
        FePartnerPerformance e = new FePartnerPerformance();
        e.setSupplier("同事绩效");
        e.setQ(BigDecimal.ZERO);
        e.setC(BigDecimal.ZERO);
        e.setD(BigDecimal.ZERO);
        e.setS(BigDecimal.ZERO);
        e.setTotal(BigDecimal.ZERO);
        e.setGrade("");
        e.setTrend(BigDecimal.ZERO);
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

    private static final class FakeRepository implements FePartnerPerformanceRepository {
        private final Map<Long, FePartnerPerformance> rows = new LinkedHashMap<>();
        private long idSeq = 1980L;
        boolean failNextUpdate;

        private List<FePartnerPerformance> alive() {
            List<FePartnerPerformance> result = new ArrayList<>();
            for (FePartnerPerformance o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerPerformance> selectPage(int pageNum, int pageSize, FePartnerPerformanceQuery query) {
            List<FePartnerPerformance> visible = new ArrayList<>();
            for (FePartnerPerformance o : alive()) {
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
        public FePartnerPerformance selectById(Long id) {
            FePartnerPerformance o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerPerformance entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPerformance entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPerformance stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPerformance next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerPerformance o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerPerformance copy(FePartnerPerformance s) {
            FePartnerPerformance d = new FePartnerPerformance();
            d.setId(s.getId());
            d.setSupplier(s.getSupplier());
            d.setQ(s.getQ());
            d.setC(s.getC());
            d.setD(s.getD());
            d.setS(s.getS());
            d.setTotal(s.getTotal());
            d.setGrade(s.getGrade());
            d.setTrend(s.getTrend());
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
package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerStockReportCmd;
import org.flowengine.partner.application.service.impl.FePartnerStockReportServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockReport;
import org.flowengine.partner.domain.query.FePartnerStockReportQuery;
import org.flowengine.partner.domain.repository.FePartnerStockReportRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
 * 库存报表应用服务契约口径测试（契约 03 卷通用资源 stockReport / 附录 A.38，owner 档）。
 * 钉住必填守卫序（经销商/期间）、金额缺省 0、health 缺省 0 且非 null 时校验 0~1（create 与 update 同口径）、
 * 部分更新 + version 乐观锁、owner/dept/all 范围收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerStockReportServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "库存报表不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该库存报表";
    private static final String HEALTH_MSG = "库存健康度须在 0 ~ 1 之间";

    private final FakeStockReportRepository repo = new FakeStockReportRepository();
    private final FePartnerStockReportServiceImpl service = new FePartnerStockReportServiceImpl(repo);

    @Test
    void 创建_默认值与登录归属() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerStockReportCmd cmd = reportCmd(" 经销商A ", " 2026-11 ");
            Long id = service.create(cmd);
            FePartnerStockReport e = repo.selectById(id);
            assertNotNull(e);
            assertEquals("经销商A", e.getDealer());
            assertEquals("2026-11", e.getPeriod());
            assertEquals(BigDecimal.ZERO, e.getStock());
            assertEquals(BigDecimal.ZERO, e.getSlowMoving());
            assertEquals(BigDecimal.ZERO, e.getHealth(), "health 缺省 0");
            assertEquals(ME, e.getOwnerId());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_守卫序与health比率校验() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("库存报表信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(reportCmd(" ", "2026-11"))).getMessage());
            assertEquals("期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(reportCmd("经销商A", " "))).getMessage());

            PartnerStockReportCmd over = reportCmd("经销商A", "2026-11");
            over.setHealth(bd("1.01"));
            assertEquals(HEALTH_MSG, assertThrows(ServiceException.class, () -> service.create(over)).getMessage());
            PartnerStockReportCmd negative = reportCmd("经销商A", "2026-11");
            negative.setHealth(bd("-0.1"));
            assertEquals(HEALTH_MSG, assertThrows(ServiceException.class, () -> service.create(negative)).getMessage());

            PartnerStockReportCmd edge = reportCmd("经销商A", "2026-11");
            edge.setHealth(BigDecimal.ONE);
            assertEquals(BigDecimal.ONE, repo.selectById(service.create(edge)).getHealth(), "边界 1 合法");
            PartnerStockReportCmd zero = reportCmd("经销商B", "2026-11");
            zero.setHealth(BigDecimal.ZERO);
            assertEquals(BigDecimal.ZERO, repo.selectById(service.create(zero)).getHealth(), "边界 0 合法");
        }
    }

    @Test
    void 修改_部分更新_health校验与version() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(reportCmd("经销商A", "2026-11"));
            PartnerStockReportCmd cmd = new PartnerStockReportCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setStock(bd("500"));
            cmd.setHealth(bd("0.8"));
            service.update(cmd);
            FePartnerStockReport e = repo.selectById(id);
            assertEquals(bd("500"), e.getStock());
            assertEquals(bd("0.8"), e.getHealth());
            assertEquals(BigDecimal.ZERO, e.getSlowMoving(), "null 字段不改");
            assertEquals(2, e.getVersion());

            PartnerStockReportCmd badHealth = new PartnerStockReportCmd();
            badHealth.setId(id);
            badHealth.setVersion(2);
            badHealth.setHealth(bd("1.5"));
            assertEquals(HEALTH_MSG, assertThrows(ServiceException.class, () -> service.update(badHealth)).getMessage());

            assertVersionGuards(id);
        }
    }

    private void assertVersionGuards(Long id) {
        PartnerStockReportCmd stale = new PartnerStockReportCmd();
        stale.setId(id);
        stale.setVersion(1);
        assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
        PartnerStockReportCmd noVersion = new PartnerStockReportCmd();
        noVersion.setId(id);
        assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
        repo.failNextUpdate = true;
        PartnerStockReportCmd ok = new PartnerStockReportCmd();
        ok.setId(id);
        ok.setVersion(2);
        assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
    }

    @Test
    void 修改删除详情_守卫序与越权() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(reportCmd("他人经销商", "2026-11"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("库存报表 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("库存报表 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());

            PartnerStockReportCmd cmd = new PartnerStockReportCmd();
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

            assertEquals("请选择要删除的库存报表",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的库存报表",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long mine = service.create(reportCmd("我的经销商", "2026-11"));
            assertNotNull(service.detail(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
        }
    }

    @Test
    void 分页_归属收敛与归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(reportCmd("我的经销商", "2026-11"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(reportCmd("他人经销商", "2026-11"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerStockReportQuery all = new FePartnerStockReportQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerStockReport> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerStockReportQuery all = new FePartnerStockReportQuery();
            all.setScope("all");
            assertEquals(2, service.page(1, 10, all).getTotal(), "超管 all 不收敛");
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

    private static MockedStatic<LoginHelper> loginAsAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超管");
        login.when(LoginHelper::getDeptName).thenReturn("管理部");
        return login;
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private PartnerStockReportCmd reportCmd(String dealer, String period) {
        PartnerStockReportCmd cmd = new PartnerStockReportCmd();
        cmd.setDealer(dealer);
        cmd.setPeriod(period);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeStockReportRepository implements FePartnerStockReportRepository {
        private final Map<Long, FePartnerStockReport> rows = new LinkedHashMap<>();
        private long idSeq = 1400L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerStockReport> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                     String keyword, String period, String sort, String orderDirection) {
            List<FePartnerStockReport> alive = new ArrayList<>();
            for (FePartnerStockReport o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public List<FePartnerStockReport> selectByDealer(String dealer) {
            if (dealer == null || dealer.isBlank()) {
                return List.of();
            }
            List<FePartnerStockReport> result = new ArrayList<>();
            for (FePartnerStockReport o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && dealer.equals(o.getDealer())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public FePartnerStockReport selectById(Long id) {
            FePartnerStockReport o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerStockReport entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerStockReport entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerStockReport stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerStockReport next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerStockReport o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerStockReport copy(FePartnerStockReport s) {
            FePartnerStockReport d = new FePartnerStockReport();
            d.setId(s.getId());
            d.setDealer(s.getDealer());
            d.setPeriod(s.getPeriod());
            d.setStock(s.getStock());
            d.setSlowMoving(s.getSlowMoving());
            d.setHealth(s.getHealth());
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
package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerSalesTargetCmd;
import org.flowengine.partner.application.service.impl.FePartnerSalesTargetServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSalesTarget;
import org.flowengine.partner.domain.query.FePartnerSalesTargetQuery;
import org.flowengine.partner.domain.repository.FePartnerSalesTargetRepository;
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
 * 销售目标应用服务契约口径测试（契约 03 卷通用资源 target / 附录 A.34 + §3.5 achievement，owner 档）。
 * 钉住必填守卫序、金额缺省 0、部分更新 + version 乐观锁、
 * achievement=sum(achieved)/sum(target) scale4 HALF_UP 不 clamp、target 合计<=0 返回 0。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerSalesTargetServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final Long P1 = 90001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "销售目标不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该销售目标";

    private final FakeSalesTargetRepository repo = new FakeSalesTargetRepository();
    private final FePartnerSalesTargetServiceImpl service = new FePartnerSalesTargetServiceImpl(repo);

    @Test
    void 创建_默认值与登录归属() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSalesTargetCmd cmd = targetCmd(P1, " 经销商A ", " 2026-Q4 ");
            Long id = service.create(cmd);
            FePartnerSalesTarget e = repo.selectById(id);
            assertNotNull(e);
            assertEquals(P1, e.getPartnerId());
            assertEquals("经销商A", e.getDealer());
            assertEquals("2026-Q4", e.getPeriod());
            assertEquals(BigDecimal.ZERO, e.getTarget(), "target 缺省 0");
            assertEquals(BigDecimal.ZERO, e.getAchieved(), "achieved 缺省 0");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_守卫序文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("销售目标信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(targetCmd(P1, " ", "2026-Q4"))).getMessage());
            assertEquals("期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(targetCmd(P1, "经销商A", " "))).getMessage());
        }
    }

    @Test
    void 修改_部分更新与version乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSalesTargetCmd create = targetCmd(P1, "经销商A", "2026-Q4");
            create.setTarget(bd("100"));
            Long id = service.create(create);

            PartnerSalesTargetCmd cmd = new PartnerSalesTargetCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setAchieved(bd("60"));
            service.update(cmd);
            FePartnerSalesTarget e = repo.selectById(id);
            assertEquals(bd("60"), e.getAchieved());
            assertEquals(bd("100"), e.getTarget(), "null 字段不改");
            assertEquals("经销商A", e.getDealer());
            assertEquals(2, e.getVersion());

            PartnerSalesTargetCmd stale = new PartnerSalesTargetCmd();
            stale.setId(id);
            stale.setVersion(1);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            PartnerSalesTargetCmd noVersion = new PartnerSalesTargetCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            PartnerSalesTargetCmd blankDealer = new PartnerSalesTargetCmd();
            blankDealer.setId(id);
            blankDealer.setVersion(2);
            blankDealer.setDealer(" ");
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankDealer)).getMessage());

            repo.failNextUpdate = true;
            PartnerSalesTargetCmd ok = new PartnerSalesTargetCmd();
            ok.setId(id);
            ok.setVersion(2);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
        }
    }

    @Test
    void 修改删除详情_守卫序与越权() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(targetCmd(P1, "他人目标", "2026-Q4"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("销售目标 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("销售目标 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());

            PartnerSalesTargetCmd cmd = new PartnerSalesTargetCmd();
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

            assertEquals("请选择要删除的销售目标",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的销售目标",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long mine = service.create(targetCmd(P1, "我的目标", "2026-Q4"));
            assertNotNull(service.detail(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine), "逻辑删");
        }
    }

    @Test
    void 达成率_合计口径scale4不clamp() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSalesTargetCmd a = targetCmd(P1, "经销商A", "2026-Q4");
            a.setTarget(bd("100"));
            a.setAchieved(bd("60"));
            service.create(a);
            PartnerSalesTargetCmd b = targetCmd(P1, "经销商A", "2026-Q4");
            b.setTarget(bd("100"));
            b.setAchieved(bd("50"));
            service.create(b);
            assertEquals(bd("0.5500"), service.achievement(P1, "2026-Q4"), "110/200 scale4");

            PartnerSalesTargetCmd over = targetCmd(P1, "经销商A", "2026-Q4");
            over.setTarget(bd("100"));
            over.setAchieved(bd("200"));
            service.create(over);
            assertEquals(bd("1.0333"), service.achievement(P1, "2026-Q4"), "310/300 不 clamp，HALF_UP");

            assertEquals(BigDecimal.ZERO, service.achievement(999999L, "2026-Q4"), "无行返回 0");
            assertEquals(BigDecimal.ZERO, service.achievement(null, "2026-Q4"), "partnerId 空返回 0");

            PartnerSalesTargetCmd zero = targetCmd(90002L, "经销商B", "2026-Q4");
            zero.setTarget(BigDecimal.ZERO);
            zero.setAchieved(bd("10"));
            service.create(zero);
            assertEquals(BigDecimal.ZERO, service.achievement(90002L, "2026-Q4"), "target 合计<=0 返回 0");
        }
    }

    @Test
    void 分页_归属收敛与归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(targetCmd(P1, "我的目标", "2026-Q4"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(targetCmd(P1, "他人目标", "2026-Q4"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerSalesTargetQuery dept = new FePartnerSalesTargetQuery();
            dept.setScope("dept");
            assertEquals(1, service.page(1, 10, dept).getTotal());
            FePartnerSalesTargetQuery all = new FePartnerSalesTargetQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerSalesTarget> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerSalesTargetQuery all = new FePartnerSalesTargetQuery();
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

    private PartnerSalesTargetCmd targetCmd(Long partnerId, String dealer, String period) {
        PartnerSalesTargetCmd cmd = new PartnerSalesTargetCmd();
        cmd.setPartnerId(partnerId);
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

    private static final class FakeSalesTargetRepository implements FePartnerSalesTargetRepository {
        private final Map<Long, FePartnerSalesTarget> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerSalesTarget> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                     String keyword, String period, Long partnerId,
                                                     String sort, String orderDirection) {
            List<FePartnerSalesTarget> alive = new ArrayList<>();
            for (FePartnerSalesTarget o : rows.values()) {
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
        public FePartnerSalesTarget selectById(Long id) {
            FePartnerSalesTarget o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerSalesTarget> selectByPartnerIdAndPeriod(Long partnerId, String period) {
            if (partnerId == null) {
                return List.of();
            }
            List<FePartnerSalesTarget> out = new ArrayList<>();
            for (FePartnerSalesTarget o : rows.values()) {
                if ("1".equals(o.getDelFlag()) || !partnerId.equals(o.getPartnerId())) {
                    continue;
                }
                if (period != null && !period.equals(o.getPeriod())) {
                    continue;
                }
                out.add(copy(o));
            }
            return out;
        }

        @Override
        public Long insert(FePartnerSalesTarget entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerSalesTarget entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerSalesTarget stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerSalesTarget next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerSalesTarget o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerSalesTarget copy(FePartnerSalesTarget s) {
            FePartnerSalesTarget d = new FePartnerSalesTarget();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setDealer(s.getDealer());
            d.setPeriod(s.getPeriod());
            d.setTarget(s.getTarget());
            d.setAchieved(s.getAchieved());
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
package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerDealRegistrationCmd;
import org.flowengine.partner.application.service.impl.FePartnerDealRegistrationServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.domain.query.FePartnerDealRegistrationQuery;
import org.flowengine.partner.domain.repository.FePartnerDealRegistrationRepository;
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
 * 商机报备快照应用服务契约口径测试（契约 05 卷 §5.1 桥接 dealReg / 附录 A.44，owner 档）。
 * 钉住必填守卫序、amount 缺省 0、status 缺省 protected、枚举校验、日期透传、归属落登录人、
 * 部分更新 + version、越权 403、列表 mine/dept/all 三档收敛与降级。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerDealRegistrationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "商机报备不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该商机报备";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerDealRegistrationServiceImpl service = new FePartnerDealRegistrationServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("商机报备信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("伙伴名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerDealRegistrationCmd())).getMessage());
            PartnerDealRegistrationCmd cmd = cmd("华东伙伴", "甲方客户", "数字化项目");
            cmd.setPartner(null);
            assertEquals("伙伴名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPartner("华东伙伴");
            cmd.setCustomer(null);
            assertEquals("客户名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setCustomer("甲方客户");
            cmd.setProject(null);
            assertEquals("项目名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setProject("数字化项目");
            cmd.setStatus("unknown");
            assertEquals("商机报备状态不正确，应为 protected/expired/conflict/won",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setStatus(null);
            Long id = service.create(cmd);
            FePartnerDealRegistration e = repo.selectById(id);
            assertEquals("protected", e.getStatus(), "status 缺省 protected");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getAmount()), "amount 缺省 0");
            assertNull(e.getExpectedDate(), "expectedDate 未传为 null");
            assertNull(e.getProtectUntil(), "protectUntil 未传为 null");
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
            Long id = service.create(cmd("华东伙伴", "甲方客户", "数字化项目"));
            PartnerDealRegistrationCmd partial = new PartnerDealRegistrationCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setAmount(new BigDecimal("120"));
            partial.setStatus("won");
            partial.setExpectedDate("2026-12-31");
            service.update(partial);
            FePartnerDealRegistration after = repo.selectById(id);
            assertEquals(0, new BigDecimal("120").compareTo(after.getAmount()));
            assertEquals("won", after.getStatus());
            assertEquals("2026-12-31", after.getExpectedDate());
            assertEquals("数字化项目", after.getProject(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerDealRegistrationCmd wrongVersion = new PartnerDealRegistrationCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerDealRegistrationCmd blankProject = new PartnerDealRegistrationCmd();
            blankProject.setId(id);
            blankProject.setVersion(2);
            blankProject.setProject(" ");
            assertEquals("项目名称为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankProject)).getMessage());

            Long otherId = seedOther();
            PartnerDealRegistrationCmd cross = new PartnerDealRegistrationCmd();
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
            assertEquals("商机报备 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的商机报备",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的商机报备",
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

            Long id = service.create(cmd("华东伙伴", "甲方客户", "数字化项目"));
            assertNotNull(service.detail(id));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd("我的伙伴", "我的客户", "我的项目"));
            seedOther();
            seedColleague();

            PageResult<FePartnerDealRegistration> mine = service.page(1, 10, null);
            assertEquals(1, mine.getTotal());
            assertEquals("我的项目", mine.getRows().get(0).getProject());

            FePartnerDealRegistrationQuery deptQuery = new FePartnerDealRegistrationQuery();
            deptQuery.setScope("dept");
            assertEquals(2, service.page(1, 10, deptQuery).getTotal());

            FePartnerDealRegistrationQuery allQuery = new FePartnerDealRegistrationQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal());

            FePartnerDealRegistrationQuery unknown = new FePartnerDealRegistrationQuery();
            unknown.setScope("whatever");
            assertEquals(1, service.page(1, 10, unknown).getTotal());

            PageResult<FePartnerDealRegistration> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerDealRegistrationQuery allQuery = new FePartnerDealRegistrationQuery();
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

    private static PartnerDealRegistrationCmd cmd(String partner, String customer, String project) {
        PartnerDealRegistrationCmd cmd = new PartnerDealRegistrationCmd();
        cmd.setPartner(partner);
        cmd.setCustomer(customer);
        cmd.setProject(project);
        return cmd;
    }

    private Long seedOther() {
        FePartnerDealRegistration e = new FePartnerDealRegistration();
        e.setPartner("他人伙伴");
        e.setCustomer("他人客户");
        e.setProject("他人项目");
        e.setAmount(BigDecimal.ZERO);
        e.setStatus("protected");
        e.setOwnerId(OTHER);
        e.setOwnerName("其他人");
        e.setDeptId(OTHER_DEPT);
        e.setDeptName("其他部");
        e.setVersion(1);
        e.setDelFlag("0");
        return repo.insert(e);
    }

    private void seedColleague() {
        FePartnerDealRegistration e = new FePartnerDealRegistration();
        e.setPartner("同事伙伴");
        e.setCustomer("同事客户");
        e.setProject("同事项目");
        e.setAmount(BigDecimal.ZERO);
        e.setStatus("protected");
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

    private static final class FakeRepository implements FePartnerDealRegistrationRepository {
        private final Map<Long, FePartnerDealRegistration> rows = new LinkedHashMap<>();
        private long idSeq = 1980L;
        boolean failNextUpdate;

        private List<FePartnerDealRegistration> alive() {
            List<FePartnerDealRegistration> result = new ArrayList<>();
            for (FePartnerDealRegistration o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerDealRegistration> selectPage(int pageNum, int pageSize, FePartnerDealRegistrationQuery query) {
            List<FePartnerDealRegistration> visible = new ArrayList<>();
            for (FePartnerDealRegistration o : alive()) {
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
        public List<FePartnerDealRegistration> selectByPartner(String partner) {
            if (partner == null || partner.isBlank()) {
                return List.of();
            }
            List<FePartnerDealRegistration> result = new ArrayList<>();
            for (FePartnerDealRegistration o : alive()) {
                if (partner.equals(o.getPartner())) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public FePartnerDealRegistration selectById(Long id) {
            FePartnerDealRegistration o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerDealRegistration entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerDealRegistration entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerDealRegistration stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerDealRegistration next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerDealRegistration o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerDealRegistration copy(FePartnerDealRegistration s) {
            FePartnerDealRegistration d = new FePartnerDealRegistration();
            d.setId(s.getId());
            d.setPartner(s.getPartner());
            d.setCustomer(s.getCustomer());
            d.setProject(s.getProject());
            d.setAmount(s.getAmount());
            d.setExpectedDate(s.getExpectedDate());
            d.setProtectUntil(s.getProtectUntil());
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
package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerMdfApplyCmd;
import org.flowengine.partner.application.service.impl.FePartnerMdfApplyServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMdfApply;
import org.flowengine.partner.domain.query.FePartnerMdfApplyQuery;
import org.flowengine.partner.domain.repository.FePartnerMdfApplyRepository;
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
 * MDF 申请应用服务契约口径测试（契约 04 卷通用资源 mdf / 附录 A.39，owner 档）。
 * 钉住必填守卫序、amount 缺省 0、status 缺省 apply 与四值枚举、归属落登录人、
 * 部分更新 + version、越权 403、列表 mine/dept/all 收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerMdfApplyServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "MDF 申请不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该MDF 申请";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerMdfApplyServiceImpl service = new FePartnerMdfApplyServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("MDF 申请信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerMdfApplyCmd())).getMessage());
            PartnerMdfApplyCmd cmd = cmd("华东经销", "双十一联合促销");
            cmd.setActivity(null);
            assertEquals("活动名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setActivity("双十一联合促销");
            cmd.setStatus("unknown");
            assertEquals("MDF 申请状态不正确，应为 apply/approved/executed/reimbursed",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setStatus(null);
            Long id = service.create(cmd);
            FePartnerMdfApply e = repo.selectById(id);
            assertEquals("apply", e.getStatus(), "status 缺省 apply");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getAmount()), "amount 缺省 0");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 修改_部分更新与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd("华东经销", "双十一联合促销"));
            assertEquals("MDF 申请 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());

            PartnerMdfApplyCmd partial = new PartnerMdfApplyCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setAmount(new BigDecimal("8"));
            partial.setStatus("approved");
            service.update(partial);
            FePartnerMdfApply after = repo.selectById(id);
            assertEquals(0, new BigDecimal("8").compareTo(after.getAmount()));
            assertEquals("approved", after.getStatus());
            assertEquals("华东经销", after.getDealer(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerMdfApplyCmd wrongVersion = new PartnerMdfApplyCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerMdfApplyCmd badStatus = new PartnerMdfApplyCmd();
            badStatus.setId(id);
            badStatus.setVersion(2);
            badStatus.setStatus("unknown");
            assertEquals("MDF 申请状态不正确，应为 apply/approved/executed/reimbursed",
                    assertThrows(ServiceException.class, () -> service.update(badStatus)).getMessage());

            PartnerMdfApplyCmd conflict = new PartnerMdfApplyCmd();
            conflict.setId(id);
            conflict.setVersion(2);
            repo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
        }
    }

    @Test
    void 详情删除_存在性与越权守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("MDF 申请 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的 MDF 申请",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的 MDF 申请",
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

            Long id = service.create(cmd("华东经销", "双十一联合促销"));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd("我的申请", "双十一联合促销"));
            seedOther();

            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerMdfApplyQuery deptQuery = new FePartnerMdfApplyQuery();
            deptQuery.setScope("dept");
            assertEquals(1, service.page(1, 10, deptQuery).getTotal(), "他人不同部门不可见");
            FePartnerMdfApplyQuery allQuery = new FePartnerMdfApplyQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");

            PageResult<FePartnerMdfApply> capped = service.page(-1, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerMdfApplyQuery allQuery = new FePartnerMdfApplyQuery();
            allQuery.setScope("all");
            assertEquals(2, service.page(1, 10, allQuery).getTotal(), "超管 all 不收敛");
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

    private static PartnerMdfApplyCmd cmd(String dealer, String activity) {
        PartnerMdfApplyCmd cmd = new PartnerMdfApplyCmd();
        cmd.setDealer(dealer);
        cmd.setActivity(activity);
        return cmd;
    }

    private Long seedOther() {
        FePartnerMdfApply e = new FePartnerMdfApply();
        e.setDealer("他人经销");
        e.setActivity("他人活动");
        e.setAmount(BigDecimal.ZERO);
        e.setStatus("apply");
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

    private static final class FakeRepository implements FePartnerMdfApplyRepository {
        private final Map<Long, FePartnerMdfApply> rows = new LinkedHashMap<>();
        private long idSeq = 2000L;
        boolean failNextUpdate;

        private List<FePartnerMdfApply> alive() {
            List<FePartnerMdfApply> result = new ArrayList<>();
            for (FePartnerMdfApply o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerMdfApply> selectPage(int pageNum, int pageSize, FePartnerMdfApplyQuery query) {
            List<FePartnerMdfApply> visible = new ArrayList<>();
            for (FePartnerMdfApply o : alive()) {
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
        public FePartnerMdfApply selectById(Long id) {
            FePartnerMdfApply o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerMdfApply entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerMdfApply entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerMdfApply stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerMdfApply next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerMdfApply o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerMdfApply copy(FePartnerMdfApply s) {
            FePartnerMdfApply d = new FePartnerMdfApply();
            d.setId(s.getId());
            d.setDealer(s.getDealer());
            d.setActivity(s.getActivity());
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
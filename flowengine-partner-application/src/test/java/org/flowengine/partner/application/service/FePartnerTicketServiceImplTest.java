package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerTicketCmd;
import org.flowengine.partner.application.service.impl.FePartnerTicketServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTicket;
import org.flowengine.partner.domain.query.FePartnerTicketQuery;
import org.flowengine.partner.domain.repository.FePartnerTicketRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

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
 * 工单快照应用服务契约口径测试（契约 05 卷 §5.1 桥接 ticket / 附录 A.29，owner 档）。
 * 钉住必填守卫序、priority 缺省 medium、status 缺省 open、assignee 缺省空串、枚举校验、
 * 归属落登录人、部分更新 + version、越权 403、列表 mine/dept/all 三档收敛与降级。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerTicketServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "工单快照不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该工单快照";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerTicketServiceImpl service = new FePartnerTicketServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("工单快照信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("伙伴名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerTicketCmd())).getMessage());
            PartnerTicketCmd cmd = cmd("华东伙伴", "售后", "设备故障");
            cmd.setPartner(null);
            assertEquals("伙伴名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPartner("华东伙伴");
            cmd.setType(null);
            assertEquals("工单类型为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setType("售后");
            cmd.setTitle(null);
            assertEquals("工单标题为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setTitle("设备故障");
            cmd.setPriority("unknown");
            assertEquals("工单优先级不正确，应为 high/medium/low",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPriority(null);
            cmd.setStatus("unknown");
            assertEquals("工单状态不正确，应为 open/assigned/resolved",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setStatus(null);
            Long id = service.create(cmd);
            FePartnerTicket e = repo.selectById(id);
            assertEquals("medium", e.getPriority(), "priority 缺省 medium");
            assertEquals("open", e.getStatus(), "status 缺省 open");
            assertEquals("", e.getAssignee(), "assignee 缺省空串");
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
            Long id = service.create(cmd("华东伙伴", "售后", "设备故障"));
            PartnerTicketCmd partial = new PartnerTicketCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setStatus("assigned");
            partial.setAssignee("张工");
            service.update(partial);
            FePartnerTicket after = repo.selectById(id);
            assertEquals("assigned", after.getStatus());
            assertEquals("张工", after.getAssignee());
            assertEquals("设备故障", after.getTitle(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerTicketCmd wrongVersion = new PartnerTicketCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerTicketCmd blankTitle = new PartnerTicketCmd();
            blankTitle.setId(id);
            blankTitle.setVersion(2);
            blankTitle.setTitle(" ");
            assertEquals("工单标题为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankTitle)).getMessage());

            Long otherId = seedOther();
            PartnerTicketCmd cross = new PartnerTicketCmd();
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
            assertEquals("工单快照 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的工单快照",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的工单快照",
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

            Long id = service.create(cmd("华东伙伴", "售后", "设备故障"));
            assertNotNull(service.detail(id));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd("我的伙伴", "售后", "我的工单"));
            seedOther();
            seedColleague();

            PageResult<FePartnerTicket> mine = service.page(1, 10, null);
            assertEquals(1, mine.getTotal());
            assertEquals("我的工单", mine.getRows().get(0).getTitle());

            FePartnerTicketQuery deptQuery = new FePartnerTicketQuery();
            deptQuery.setScope("dept");
            assertEquals(2, service.page(1, 10, deptQuery).getTotal());

            FePartnerTicketQuery allQuery = new FePartnerTicketQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal());

            FePartnerTicketQuery unknown = new FePartnerTicketQuery();
            unknown.setScope("whatever");
            assertEquals(1, service.page(1, 10, unknown).getTotal());

            PageResult<FePartnerTicket> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerTicketQuery allQuery = new FePartnerTicketQuery();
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

    private static PartnerTicketCmd cmd(String partner, String type, String title) {
        PartnerTicketCmd cmd = new PartnerTicketCmd();
        cmd.setPartner(partner);
        cmd.setType(type);
        cmd.setTitle(title);
        return cmd;
    }

    private Long seedOther() {
        FePartnerTicket e = new FePartnerTicket();
        e.setPartner("他人伙伴");
        e.setType("售后");
        e.setTitle("他人工单");
        e.setPriority("medium");
        e.setStatus("open");
        e.setAssignee("");
        e.setOwnerId(OTHER);
        e.setOwnerName("其他人");
        e.setDeptId(OTHER_DEPT);
        e.setDeptName("其他部");
        e.setVersion(1);
        e.setDelFlag("0");
        return repo.insert(e);
    }

    private void seedColleague() {
        FePartnerTicket e = new FePartnerTicket();
        e.setPartner("同事伙伴");
        e.setType("售后");
        e.setTitle("同事工单");
        e.setPriority("medium");
        e.setStatus("open");
        e.setAssignee("");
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

    private static final class FakeRepository implements FePartnerTicketRepository {
        private final Map<Long, FePartnerTicket> rows = new LinkedHashMap<>();
        private long idSeq = 1980L;
        boolean failNextUpdate;

        private List<FePartnerTicket> alive() {
            List<FePartnerTicket> result = new ArrayList<>();
            for (FePartnerTicket o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerTicket> selectPage(int pageNum, int pageSize, FePartnerTicketQuery query) {
            List<FePartnerTicket> visible = new ArrayList<>();
            for (FePartnerTicket o : alive()) {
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
        public FePartnerTicket selectById(Long id) {
            FePartnerTicket o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerTicket entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerTicket entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerTicket stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerTicket next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerTicket o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerTicket copy(FePartnerTicket s) {
            FePartnerTicket d = new FePartnerTicket();
            d.setId(s.getId());
            d.setPartner(s.getPartner());
            d.setType(s.getType());
            d.setTitle(s.getTitle());
            d.setPriority(s.getPriority());
            d.setStatus(s.getStatus());
            d.setAssignee(s.getAssignee());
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
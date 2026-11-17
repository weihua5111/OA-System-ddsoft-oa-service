package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerChannelNodeCmd;
import org.flowengine.partner.application.service.impl.FePartnerChannelNodeServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChannelNode;
import org.flowengine.partner.domain.query.FePartnerChannelNodeQuery;
import org.flowengine.partner.domain.repository.FePartnerChannelNodeRepository;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 渠道结构节点应用服务契约口径测试（契约 03 卷通用资源 channelTree / 附录 A.33，owner 档）。
 * 钉住必填守卫序、子节点归属继承父节点、parentId 不可变更、部分更新 + version 乐观锁、
 * 删除 BFS 级联逻辑删子孙、分页只分根节点 + children 递归组装、owner/dept/all 范围收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerChannelNodeServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "渠道节点不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该渠道节点";

    private final FakeChannelNodeRepository repo = new FakeChannelNodeRepository();
    private final FePartnerChannelNodeServiceImpl service = new FePartnerChannelNodeServiceImpl(repo);

    // ==================== 创建 ====================

    @Test
    void 创建_根节点默认值与登录归属() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerChannelNodeCmd cmd = nodeCmd(null, " 华东总代 ", " province ", " 华东 ");
            Long id = service.create(cmd);
            FePartnerChannelNode e = repo.selectById(id);
            assertNotNull(e);
            assertNull(e.getParentId());
            assertEquals("华东总代", e.getName());
            assertEquals("province", e.getLevel());
            assertEquals("华东", e.getRegion());
            assertEquals(BigDecimal.ZERO, e.getAmount(), "金额缺省 0");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals("测试部", e.getDeptName());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_守卫序文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("渠道节点信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("节点名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(nodeCmd(null, " ", "province", "华东"))).getMessage());
            assertEquals("层级为必填项",
                    assertThrows(ServiceException.class, () -> service.create(nodeCmd(null, "华东总代", " ", "华东"))).getMessage());
            assertEquals("区域为必填项",
                    assertThrows(ServiceException.class, () -> service.create(nodeCmd(null, "华东总代", "province", " "))).getMessage());
            assertEquals("父节点不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.create(nodeCmd(999999L, "分销商", "city", "华东"))).getMessage());
        }
    }

    @Test
    void 创建_子节点归属继承父节点_越权父403() {
        Long myRoot;
        Long foreignRoot;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            myRoot = service.create(nodeCmd(null, "华东总代", "province", "华东"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignRoot = service.create(nodeCmd(null, "华南总代", "province", "华南"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long childId = service.create(nodeCmd(myRoot, " 上海分销 ", "city", " 华东 "));
            FePartnerChannelNode child = repo.selectById(childId);
            assertEquals(myRoot, child.getParentId());
            assertEquals(ME, child.getOwnerId(), "归属继承父节点");
            assertEquals(MY_DEPT, child.getDeptId());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.create(nodeCmd(foreignRoot, "广州分销", "city", "华南"))).getMessage());
        }
    }

    // ==================== 修改 ====================

    @Test
    void 修改_部分更新与version乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(nodeCmd(null, "华东总代", "province", "华东"));
            PartnerChannelNodeCmd cmd = nodeCmd(null, " 华东新名 ", null, null);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setAmount(bd("50"));
            service.update(cmd);
            FePartnerChannelNode e = repo.selectById(id);
            assertEquals("华东新名", e.getName());
            assertEquals("province", e.getLevel(), "null 字段不改");
            assertEquals("华东", e.getRegion());
            assertEquals(bd("50"), e.getAmount());
            assertEquals(2, e.getVersion());
            assertEquals("tester", e.getUpdateBy());

            PartnerChannelNodeCmd stale = nodeCmd(null, "再改", null, null);
            stale.setId(id);
            stale.setVersion(1);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            PartnerChannelNodeCmd noVersion = nodeCmd(null, "再改", null, null);
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());

            PartnerChannelNodeCmd blankName = nodeCmd(null, " ", null, null);
            blankName.setId(id);
            blankName.setVersion(2);
            assertEquals("节点名称为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankName)).getMessage());
        }
    }

    @Test
    void 修改_守卫序与parentId不可变更() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long root = service.create(nodeCmd(null, "华东总代", "province", "华东"));
            Long child = service.create(nodeCmd(root, "上海分销", "city", "华东"));

            assertEquals("渠道节点 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("渠道节点 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(new PartnerChannelNodeCmd())).getMessage());
            PartnerChannelNodeCmd unknown = nodeCmd(null, "x", null, null);
            unknown.setId(999999L);
            unknown.setVersion(1);
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.update(unknown)).getMessage());

            // 试图把子节点挂到别的根下：parentId 以存量为准
            PartnerChannelNodeCmd move = nodeCmd(null, null, null, null);
            move.setId(child);
            move.setVersion(1);
            move.setParentId(999999L);
            service.update(move);
            assertEquals(root, repo.selectById(child).getParentId(), "parentId 不可变更");
        }
    }

    @Test
    void 修改_越权403与仓储冲突() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(nodeCmd(null, "华南总代", "province", "华南"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerChannelNodeCmd cmd = nodeCmd(null, "改名", null, null);
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

            Long mine = service.create(nodeCmd(null, "华东总代", "province", "华东"));
            PartnerChannelNodeCmd ok = nodeCmd(null, "改名", null, null);
            ok.setId(mine);
            ok.setVersion(1);
            repo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
        }
    }

    // ==================== 删除 ====================

    @Test
    void 删除_BFS级联逻辑删子孙() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long root = service.create(nodeCmd(null, "华东总代", "province", "华东"));
            Long child = service.create(nodeCmd(root, "上海分销", "city", "华东"));
            Long grand = service.create(nodeCmd(child, "浦东门店", "store", "华东"));
            Long otherRoot = service.create(nodeCmd(null, "华南总代", "province", "华南"));

            assertEquals("请选择要删除的渠道节点",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的渠道节点",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(root, 999999L))).getMessage());
            assertNotNull(repo.selectById(root), "存在性校验先于删除，失败不删任何行");

            service.remove(List.of(root));
            assertNull(repo.selectById(root));
            assertNull(repo.selectById(child), "子节点级联删");
            assertNull(repo.selectById(grand), "孙节点级联删");
            assertNotNull(repo.selectById(otherRoot), "无关根不受影响");
        }
    }

    // ==================== 查询 ====================

    @Test
    void 详情_树组装与守卫() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long root = service.create(nodeCmd(null, "华东总代", "province", "华东"));
            Long child = service.create(nodeCmd(root, "上海分销", "city", "华东"));
            Long grand = service.create(nodeCmd(child, "浦东门店", "store", "华东"));

            FePartnerChannelNode detail = service.detail(root);
            assertEquals(1, detail.getChildren().size());
            assertEquals(child, detail.getChildren().get(0).getId());
            assertEquals(1, detail.getChildren().get(0).getChildren().size());
            assertEquals(grand, detail.getChildren().get(0).getChildren().get(0).getId());
            assertTrue(detail.getChildren().get(0).getChildren().get(0).getChildren().isEmpty());

            assertEquals("渠道节点 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
        }
    }

    @Test
    void 分页_只分根节点与归属收敛() {
        Long myRoot;
        Long myChild;
        Long foreignRoot;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            myRoot = service.create(nodeCmd(null, "华东总代", "province", "华东"));
            myChild = service.create(nodeCmd(myRoot, "上海分销", "city", "华东"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignRoot = service.create(nodeCmd(null, "华南总代", "province", "华南"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PageResult<FePartnerChannelNode> mine = service.page(1, 10, null);
            assertEquals(1, mine.getTotal(), "默认 mine，total=根数");
            assertEquals(myRoot, mine.getRows().get(0).getId());
            assertEquals(1, mine.getRows().get(0).getChildren().size(), "children 一次取回组装");
            assertEquals(myChild, mine.getRows().get(0).getChildren().get(0).getId());

            FePartnerChannelNodeQuery all = new FePartnerChannelNodeQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerChannelNode> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerChannelNodeQuery all = new FePartnerChannelNodeQuery();
            all.setScope("all");
            PageResult<FePartnerChannelNode> page = service.page(1, 10, all);
            assertEquals(2, page.getTotal(), "超管 all 不收敛，仍只分根");
            assertNotNull(foreignRoot);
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

    private PartnerChannelNodeCmd nodeCmd(Long parentId, String name, String level, String region) {
        PartnerChannelNodeCmd cmd = new PartnerChannelNodeCmd();
        cmd.setParentId(parentId);
        cmd.setName(name);
        cmd.setLevel(level);
        cmd.setRegion(region);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeChannelNodeRepository implements FePartnerChannelNodeRepository {
        private final Map<Long, FePartnerChannelNode> rows = new LinkedHashMap<>();
        private long idSeq = 900L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerChannelNode> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                     String keyword, String level, String sort, String orderDirection) {
            List<FePartnerChannelNode> alive = new ArrayList<>();
            for (FePartnerChannelNode o : rows.values()) {
                if ("1".equals(o.getDelFlag()) || o.getParentId() != null) {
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
        public FePartnerChannelNode selectById(Long id) {
            FePartnerChannelNode o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerChannelNode> selectByParentId(Long parentId) {
            if (parentId == null) {
                return List.of();
            }
            List<FePartnerChannelNode> out = new ArrayList<>();
            for (FePartnerChannelNode o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && parentId.equals(o.getParentId())) {
                    out.add(copy(o));
                }
            }
            return out;
        }

        @Override
        public List<FePartnerChannelNode> selectAllByOwner(Long ownerId, Long deptId) {
            List<FePartnerChannelNode> out = new ArrayList<>();
            for (FePartnerChannelNode o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                out.add(copy(o));
            }
            return out;
        }

        @Override
        public Long insert(FePartnerChannelNode entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerChannelNode entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerChannelNode stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerChannelNode next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerChannelNode o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerChannelNode copy(FePartnerChannelNode s) {
            FePartnerChannelNode d = new FePartnerChannelNode();
            d.setId(s.getId());
            d.setParentId(s.getParentId());
            d.setName(s.getName());
            d.setLevel(s.getLevel());
            d.setRegion(s.getRegion());
            d.setAmount(s.getAmount());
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
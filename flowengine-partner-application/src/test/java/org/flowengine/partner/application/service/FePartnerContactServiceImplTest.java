package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerContactCmd;
import org.flowengine.partner.application.service.impl.FePartnerContactServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerContact;
import org.flowengine.partner.domain.query.FePartnerContactQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerContactRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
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
 * 20261115-chenweihua：伙伴联系人应用服务契约口径测试（契约 01 卷资源 contact，owner 档子资源）。
 * 钉住：归属借父伙伴推导（列表收敛 + 单条 403）、isPrimary 服务端收敛、partnerId 不可变更、
 * version 纪律、固定文案逐字。仓储用内存 fake，登录态用 mockStatic(LoginHelper)。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerContactServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "联系人不存在或已删除";
    private static final String PARTNER_NOT_FOUND_MSG = "伙伴不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";

    private final FakeContactRepository repo = new FakeContactRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerContactServiceImpl service = new FePartnerContactServiceImpl(repo, partnerRepo);

    @Test
    void 新建_默认值版本置1_isPrimary默认false() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            PartnerContactCmd cmd = baseCmd(pid);
            Long id = service.create(cmd);
            FePartnerContact saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion());
            assertEquals(pid, saved.getPartnerId());
            assertFalse(saved.getIsPrimary(), "未传 isPrimary 默认 false");
            assertEquals("0", saved.getDelFlag());
            assertEquals("tester", saved.getCreateBy());
        }
    }

    @Test
    void 新建_父伙伴不存在_报文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerContactCmd cmd = baseCmd(424242L);
            assertEquals(PARTNER_NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        }
    }

    @Test
    void 新建_父伙伴越权_拒绝403() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
            PartnerContactCmd cmd = baseCmd(othersPartner);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(cmd));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    @Test
    void 新建_姓名缺失与非法决策角色_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            PartnerContactCmd noName = baseCmd(pid);
            noName.setName("  ");
            assertEquals("联系人姓名不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noName)).getMessage());

            PartnerContactCmd badRole = baseCmd(pid);
            badRole.setDecisionRole("vip");
            assertEquals("决策链角色取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.create(badRole)).getMessage());

            PartnerContactCmd noPartner = baseCmd(pid);
            noPartner.setPartnerId(null);
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());
        }
    }

    @Test
    void 新建_isPrimary收敛_置主清掉同伙伴其它主联系人() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            PartnerContactCmd c1 = baseCmd(pid);
            c1.setName("联系人1");
            c1.setIsPrimary(true);
            Long id1 = service.create(c1);
            assertTrue(repo.selectById(id1).getIsPrimary());

            PartnerContactCmd c2 = baseCmd(pid);
            c2.setName("联系人2");
            c2.setIsPrimary(true);
            Long id2 = service.create(c2);
            assertTrue(repo.selectById(id2).getIsPrimary(), "新置主联系人");
            assertFalse(repo.selectById(id1).getIsPrimary(), "同伙伴旧主联系人被收敛取消");
        }
    }

    @Test
    void 修改_缺version与陈旧version_报乐观锁文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));

            PartnerContactCmd noVer = baseCmd(pid);
            noVer.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerContactCmd stale = baseCmd(pid);
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion());
        }
    }

    @Test
    void 修改_partnerId不可变更_成功版本递增() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long otherPid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));

            PartnerContactCmd cmd = baseCmd(otherPid);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setName("改名后的联系人");
            service.update(cmd);
            FePartnerContact saved = repo.selectById(id);
            assertEquals("改名后的联系人", saved.getName());
            assertEquals(2, saved.getVersion());
            assertEquals(pid, saved.getPartnerId(), "partnerId 不可变更，以存量记录为准");
        }
    }

    @Test
    void 修改_父伙伴越权_拒绝403() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            id = service.create(baseCmd(pid));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PartnerContactCmd cmd = baseCmd(null);
            cmd.setId(id);
            cmd.setVersion(1);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    @Test
    void 删除_混入越权id_整批拒绝() {
        Long mine;
        Long others;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            others = service.create(baseCmd(partnerRepo.seed(OTHER, OTHER_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.remove(List.of(mine, others)));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(mine), "越权混批合法记录也不得被删");
            assertNotNull(repo.selectById(others));
        }
    }

    @Test
    void 删除_逻辑删除_不存在整批拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT)));
            assertEquals("请选择要删除的联系人",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(id, 424242L))).getMessage());
            assertNotNull(repo.selectById(id));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
            assertEquals("1", repo.raw(id).getDelFlag());
        }
    }

    @Test
    void 列表_默认scope收敛到我的伙伴集合() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long minePid = partnerRepo.seed(ME, MY_DEPT);
            partnerRepo.seed(OTHER, OTHER_DEPT);
            service.page(1, 10, null);
            assertEquals(List.of(minePid), repo.lastScopePartnerIds, "不传 scope 按 mine 收敛到本人伙伴");
        }
    }

    @Test
    void 列表_超管all不收敛() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            partnerRepo.seed(ME, MY_DEPT);
            service.page(1, 10, new FePartnerContactQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛（null 表示不加 partner_id 过滤）");
        }
    }

    @Test
    void 列表_无可访问伙伴_直接空页() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.seed(OTHER, OTHER_DEPT);
            PageResult<FePartnerContact> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds, "空集合时不应调用仓储分页（避免非法 IN ()）");
        }
    }

    // ==================== 工具 ====================

    private static PartnerContactCmd baseCmd(Long partnerId) {
        PartnerContactCmd cmd = new PartnerContactCmd();
        cmd.setPartnerId(partnerId);
        cmd.setName("测试联系人");
        cmd.setDecisionRole("decision");
        return cmd;
    }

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

    /** 主档仓储 fake：联系人服务只用 selectById 与 selectIdsForScope，其余方法不参与 */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        Long seed(Long ownerId, Long deptId) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setDelFlag("0");
            rows.put(id, p);
            return id;
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            FePartner copy = new FePartner();
            copy.setId(stored.getId());
            copy.setOwnerId(stored.getOwnerId());
            copy.setDeptId(stored.getDeptId());
            copy.setDelFlag(stored.getDelFlag());
            return copy;
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            List<Long> ids = new ArrayList<>();
            for (FePartner row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !Objects.equals(row.getOwnerId(), ownerId)) {
                    continue;
                }
                if (deptId != null && !Objects.equals(row.getDeptId(), deptId)) {
                    continue;
                }
                ids.add(row.getId());
            }
            return ids;
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("联系人测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("联系人测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("联系人测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("联系人测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("联系人测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("联系人测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("联系人测试不按归属查伙伴");
        }
    }

    /** 联系人仓储 fake：语义对齐 FePartnerContactRepositoryImpl（防御性拷贝 + 乐观锁 + 逻辑删 + clearPrimary） */
    private static final class FakeContactRepository implements FePartnerContactRepository {

        private final Map<Long, FePartnerContact> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerContact selectById(Long id) {
            FePartnerContact stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerContact> selectPage(int pageNum, int pageSize, FePartnerContactQuery query,
                                                       List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerContact> alive = new ArrayList<>();
            for (FePartnerContact row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && !scopePartnerIds.contains(row.getPartnerId())) {
                    continue;
                }
                alive.add(copy(row));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerContact entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerContact entity) {
            FePartnerContact stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerContact next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerContact stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public int clearPrimary(Long partnerId, Long excludeId) {
            int count = 0;
            for (FePartnerContact row : rows.values()) {
                if ("1".equals(row.getDelFlag()) || Objects.equals(row.getId(), excludeId)) {
                    continue;
                }
                if (Objects.equals(row.getPartnerId(), partnerId) && Boolean.TRUE.equals(row.getIsPrimary())) {
                    row.setIsPrimary(false);
                    count++;
                }
            }
            return count;
        }

        FePartnerContact raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerContact copy(FePartnerContact src) {
            FePartnerContact dst = new FePartnerContact();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setName(src.getName());
            dst.setTitle(src.getTitle());
            dst.setDecisionRole(src.getDecisionRole());
            dst.setPhone(src.getPhone());
            dst.setEmail(src.getEmail());
            dst.setIsPrimary(src.getIsPrimary());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setTenantId(src.getTenantId());
            dst.setCreateBy(src.getCreateBy());
            dst.setCreateTime(src.getCreateTime());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }
}
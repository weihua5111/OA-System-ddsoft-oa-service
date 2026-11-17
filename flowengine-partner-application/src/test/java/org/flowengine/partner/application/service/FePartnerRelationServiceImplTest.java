package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerRelationCmd;
import org.flowengine.partner.application.service.impl.FePartnerRelationServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerRelation;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerRelationQuery;
import org.flowengine.partner.domain.repository.FePartnerRelationRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 20261115-chenweihua：伙伴间关系应用服务契约口径测试（契约 01 卷资源 relation，owner 档子资源）。
 * 钉住：归属借父伙伴推导、relatedName 必填（relatedPartnerId 可空=外部未建档主体）、
 * relationType 枚举校验、partnerId 不可变更、version 纪律、固定文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerRelationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "关联关系不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";

    private final FakeRelationRepository repo = new FakeRelationRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerRelationServiceImpl service = new FePartnerRelationServiceImpl(repo, partnerRepo);

    @Test
    void 新建_默认值版本置1_关联外部主体可无id() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            PartnerRelationCmd cmd = baseCmd(pid);
            cmd.setRelatedPartnerId(null);
            Long id = service.create(cmd);
            FePartnerRelation saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion());
            assertNull(saved.getRelatedPartnerId(), "关联外部未建档主体时 relatedPartnerId 可空");
            assertEquals("外部关联公司", saved.getRelatedName());
            assertEquals("0", saved.getDelFlag());
        }
    }

    @Test
    void 新建_必填缺失与非法关系类型_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            PartnerRelationCmd noPartner = baseCmd(pid);
            noPartner.setPartnerId(null);
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());

            PartnerRelationCmd noName = baseCmd(pid);
            noName.setRelatedName("  ");
            assertEquals("关联伙伴名称不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noName)).getMessage());

            PartnerRelationCmd badType = baseCmd(pid);
            badType.setRelationType("friend");
            assertEquals("关系类型取值非法：friend",
                    assertThrows(ServiceException.class, () -> service.create(badType)).getMessage());
        }
    }

    @Test
    void 新建_父伙伴越权_拒绝403() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(baseCmd(othersPartner)));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    @Test
    void 修改_缺version与陈旧version_报乐观锁文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT)));

            PartnerRelationCmd noVer = baseCmd(null);
            noVer.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerRelationCmd stale = baseCmd(null);
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion());
        }
    }

    @Test
    void 修改_partnerId不可变更_desc透传版本递增() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long otherPid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));

            PartnerRelationCmd cmd = baseCmd(otherPid);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setDesc("母子公司，同一法人");
            cmd.setRelationType("parent_child");
            service.update(cmd);
            FePartnerRelation saved = repo.selectById(id);
            assertEquals("母子公司，同一法人", saved.getDesc());
            assertEquals("parent_child", saved.getRelationType());
            assertEquals(2, saved.getVersion());
            assertEquals(pid, saved.getPartnerId(), "partnerId 不可变更，以存量记录为准");
        }
    }

    @Test
    void 删除_逻辑删除_混入越权整批拒绝() {
        Long mine;
        Long others;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            others = service.create(baseCmd(partnerRepo.seed(OTHER, OTHER_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请选择要删除的关联关系",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.remove(List.of(mine, others)));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
            assertEquals("1", repo.raw(mine).getDelFlag());
        }
    }

    @Test
    void 列表_默认scope收敛_超管all不收敛() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long minePid = partnerRepo.seed(ME, MY_DEPT);
            partnerRepo.seed(OTHER, OTHER_DEPT);
            service.page(1, 10, null);
            assertEquals(List.of(minePid), repo.lastScopePartnerIds);
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            service.page(1, 10, new FePartnerRelationQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
        }
    }

    @Test
    void 列表_无可访问伙伴_直接空页() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.seed(OTHER, OTHER_DEPT);
            PageResult<FePartnerRelation> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds);
        }
    }

    // ==================== 工具 ====================

    private static PartnerRelationCmd baseCmd(Long partnerId) {
        PartnerRelationCmd cmd = new PartnerRelationCmd();
        cmd.setPartnerId(partnerId);
        cmd.setRelatedName("外部关联公司");
        cmd.setRelationType("equity");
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

    /** 主档仓储 fake：关系服务只用 selectById 与 selectIdsForScope */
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
            throw new UnsupportedOperationException("关系测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("关系测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("关系测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("关系测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("关系测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("关系测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("关系测试不按归属查伙伴");
        }
    }

    /** 关系仓储 fake：防御性拷贝 + 乐观锁 + 逻辑删 */
    private static final class FakeRelationRepository implements FePartnerRelationRepository {

        private final Map<Long, FePartnerRelation> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerRelation selectById(Long id) {
            FePartnerRelation stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerRelation> selectPage(int pageNum, int pageSize, FePartnerRelationQuery query,
                                                        List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerRelation> alive = new ArrayList<>();
            for (FePartnerRelation row : rows.values()) {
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
        public Long insert(FePartnerRelation entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerRelation entity) {
            FePartnerRelation stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerRelation next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerRelation stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<FePartnerRelation> selectByPartnerId(Long partnerId) {
            List<FePartnerRelation> matched = new ArrayList<>();
            for (FePartnerRelation row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    matched.add(copy(row));
                }
            }
            return matched;
        }

        FePartnerRelation raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerRelation copy(FePartnerRelation src) {
            FePartnerRelation dst = new FePartnerRelation();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setRelatedPartnerId(src.getRelatedPartnerId());
            dst.setRelatedName(src.getRelatedName());
            dst.setRelationType(src.getRelationType());
            dst.setDesc(src.getDesc());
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
package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerFollowCmd;
import org.flowengine.partner.application.service.impl.FePartnerFollowServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerFollow;
import org.flowengine.partner.domain.query.FePartnerFollowQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerFollowRepository;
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
 * 20261115-chenweihua：伙伴跟进记录应用服务契约口径测试（契约 01 卷资源 follow，owner 档子资源）。
 * 钉住：归属借父伙伴推导、followType 枚举（含空值均拒）、content 必填、followerName 缺省昵称、
 * createTime 系统维护、create 副作用维护父伙伴 lastFollowTime（版本冲突仅 warn 不回滚跟进）、
 * version 纪律、固定文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerFollowServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "跟进记录不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";

    private final FakeFollowRepository repo = new FakeFollowRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerFollowServiceImpl service = new FePartnerFollowServiceImpl(repo, partnerRepo);

    @Test
    void 新建_默认值版本置1_followerName缺省昵称_createTime系统维护() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));
            FePartnerFollow saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion());
            assertEquals("测试员", saved.getFollowerName(), "未传 followerName 缺省登录昵称");
            assertNotNull(saved.getCreateTime());
            assertTrue(saved.getCreateTime().matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"),
                    "createTime 是业务字段，系统维护为 yyyy-MM-dd HH:mm:ss");
            assertEquals("0", saved.getDelFlag());
        }
    }

    @Test
    void 新建_副作用维护父伙伴lastFollowTime() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));
            FePartnerFollow saved = repo.selectById(id);
            FePartner parent = partnerRepo.selectById(pid);
            assertEquals(saved.getCreateTime(), parent.getLastFollowTime(),
                    "新增跟进后父伙伴 lastFollowTime 维护为本次跟进时间");
        }
    }

    @Test
    void 新建_父伙伴版本冲突_跟进记录不回滚() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            // 模拟并发编辑主档：服务 selectById 之后、update 之前被其它会话抢先写入，
            // 服务持有的副本版本过期 ⇒ 下一次 update 乐观锁失败（fake 用 conflictNextUpdate 表达时序）
            partnerRepo.bumpVersion(pid);
            Long id = service.create(baseCmd(pid));
            assertNotNull(repo.selectById(id), "主档乐观锁冲突仅 warn，跟进事实已发生不回滚");
            assertNull(partnerRepo.selectById(pid).getLastFollowTime(), "冲突时 lastFollowTime 未被本次覆盖");
        }
    }

    @Test
    void 新建_跟进方式非法与内容缺失_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            PartnerFollowCmd noType = baseCmd(pid);
            noType.setFollowType(null);
            assertEquals("跟进方式非法",
                    assertThrows(ServiceException.class, () -> service.create(noType)).getMessage());

            PartnerFollowCmd badType = baseCmd(pid);
            badType.setFollowType("email");
            assertEquals("跟进方式非法",
                    assertThrows(ServiceException.class, () -> service.create(badType)).getMessage());

            PartnerFollowCmd noContent = baseCmd(pid);
            noContent.setContent("  ");
            assertEquals("请填写跟进内容",
                    assertThrows(ServiceException.class, () -> service.create(noContent)).getMessage());

            PartnerFollowCmd noPartner = baseCmd(pid);
            noPartner.setPartnerId(null);
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());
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
    void 修改_缺version报乐观锁_createTime不可被入参覆盖() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));
            String originalCreateTime = repo.selectById(id).getCreateTime();

            PartnerFollowCmd noVer = baseCmd(pid);
            noVer.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerFollowCmd cmd = baseCmd(pid);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setContent("二次跟进：报价已发");
            service.update(cmd);
            FePartnerFollow saved = repo.selectById(id);
            assertEquals("二次跟进：报价已发", saved.getContent());
            assertEquals(2, saved.getVersion());
            assertEquals(originalCreateTime, saved.getCreateTime(), "createTime 系统维护，修改不覆盖");
            assertEquals(pid, saved.getPartnerId(), "partnerId 不可变更");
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
            assertEquals("请选择要删除的跟进记录",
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
    void 列表_默认scope收敛_超管all不收敛_空集合直接空页() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long minePid = partnerRepo.seed(ME, MY_DEPT);
            partnerRepo.seed(OTHER, OTHER_DEPT);
            service.page(1, 10, null);
            assertEquals(List.of(minePid), repo.lastScopePartnerIds);
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            service.page(1, 10, new FePartnerFollowQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
        }
        try (MockedStatic<LoginHelper> login = loginAs(9999L, 9999L)) {
            PageResult<FePartnerFollow> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
        }
    }

    // ==================== 工具 ====================

    private static PartnerFollowCmd baseCmd(Long partnerId) {
        PartnerFollowCmd cmd = new PartnerFollowCmd();
        cmd.setPartnerId(partnerId);
        cmd.setFollowType("phone");
        cmd.setContent("电话沟通季度合作意向");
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

    /** 主档仓储 fake：跟进服务用 selectById / selectIdsForScope / update（维护 lastFollowTime） */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;
        /** 模拟「服务读取之后、更新之前」的并发写入：下一次 update 乐观锁失败 */
        private boolean conflictNextUpdate;

        Long seed(Long ownerId, Long deptId) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setStatus("qualified");
            p.setVersion(1);
            p.setDelFlag("0");
            rows.put(id, p);
            return id;
        }

        /**
         * 模拟并发编辑：抬版本号，并让服务「读取之后、更新之前」的那次 update 乐观锁失败。
         * 服务先 selectById 拿到副本、后 update，单纯提前抬版本会被读到新值而不冲突，
         * 故用一次性标志精确表达 read→(并发写)→update 的时序。
         */
        void bumpVersion(Long id) {
            FePartner stored = rows.get(id);
            stored.setVersion(stored.getVersion() + 1);
            conflictNextUpdate = true;
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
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
        public int update(FePartner entity) {
            FePartner stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (conflictNextUpdate) {
                conflictNextUpdate = false;
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartner next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("跟进测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("跟进测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("跟进测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("跟进测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("跟进测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("跟进测试不按归属查伙伴");
        }

        private static FePartner copy(FePartner src) {
            FePartner dst = new FePartner();
            dst.setId(src.getId());
            dst.setName(src.getName());
            dst.setOwnerId(src.getOwnerId());
            dst.setDeptId(src.getDeptId());
            dst.setStatus(src.getStatus());
            dst.setLastFollowTime(src.getLastFollowTime());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }

    /** 跟进仓储 fake：防御性拷贝 + 乐观锁 + 逻辑删 */
    private static final class FakeFollowRepository implements FePartnerFollowRepository {

        private final Map<Long, FePartnerFollow> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerFollow selectById(Long id) {
            FePartnerFollow stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerFollow> selectPage(int pageNum, int pageSize, FePartnerFollowQuery query,
                                                      List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerFollow> alive = new ArrayList<>();
            for (FePartnerFollow row : rows.values()) {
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
        public Long insert(FePartnerFollow entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerFollow entity) {
            FePartnerFollow stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerFollow next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerFollow stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<FePartnerFollow> selectByPartnerId(Long partnerId) {
            List<FePartnerFollow> matched = new ArrayList<>();
            for (FePartnerFollow row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    matched.add(copy(row));
                }
            }
            return matched;
        }

        @Override
        public int reassignPartnerId(Long fromPartnerId, Long toPartnerId) {
            int count = 0;
            for (FePartnerFollow row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), fromPartnerId)) {
                    row.setPartnerId(toPartnerId);
                    count++;
                }
            }
            return count;
        }

        FePartnerFollow raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerFollow copy(FePartnerFollow src) {
            FePartnerFollow dst = new FePartnerFollow();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setFollowType(src.getFollowType());
            dst.setContent(src.getContent());
            dst.setNextPlan(src.getNextPlan());
            dst.setNextTime(src.getNextTime());
            dst.setFollowerName(src.getFollowerName());
            dst.setCreateTime(src.getCreateTime());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setTenantId(src.getTenantId());
            dst.setCreateBy(src.getCreateBy());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }
}
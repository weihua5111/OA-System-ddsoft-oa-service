package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerBlacklistCmd;
import org.flowengine.partner.application.cmd.PartnerBlacklistReleaseCmd;
import org.flowengine.partner.application.service.impl.FePartnerBlacklistServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerBlacklist;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.query.FePartnerBlacklistQuery;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerBlacklistRepository;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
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
 * 20261115-chenweihua：伙伴黑名单/灰名单应用服务契约口径测试（契约 01 卷资源 blacklist，owner 档子资源）。
 * 钉住：列入副作用（主档 blacklisted + 流水原因码 blacklist，灰名单同口径——契约优先于 demo）、
 * 同伙伴 active 查重中文文案、解禁副作用（主档 blacklisted→frozen 而非 qualified）、
 * 仅 active 可解禁、通用 update 不碰 status、version 纪律、固定文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerBlacklistServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "黑名单记录不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";

    private final FakeBlacklistRepository repo = new FakeBlacklistRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FakeChangeLogRepository changeLogRepo = new FakeChangeLogRepository();
    private final FePartnerBlacklistServiceImpl service =
            new FePartnerBlacklistServiceImpl(repo, partnerRepo, changeLogRepo);

    @Test
    void 列入_默认值_主档blacklisted_流水原因码blacklist() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            Long id = service.create(baseCmd(pid));
            FePartnerBlacklist saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion());
            assertEquals("black", saved.getType(), "未传 type 缺省 black");
            assertEquals("active", saved.getStatus());
            assertEquals(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                    saved.getEffectiveDate(), "未传生效日期缺省当天");
            assertEquals("伙伴" + pid, saved.getPartnerName(), "未传名称缺省父伙伴名");

            assertEquals("blacklisted", partnerRepo.selectById(pid).getStatus(), "列入后主档置 blacklisted");
            List<FePartnerChangeLog> logs = changeLogRepo.all();
            assertEquals(1, logs.size());
            assertEquals("风险", logs.get(0).getChangeType());
            assertEquals("黑名单", logs.get(0).getFieldName());
            assertEquals("qualified", logs.get(0).getOldValue());
            assertEquals("blacklisted", logs.get(0).getNewValue());
            assertEquals("blacklist", logs.get(0).getReasonCode(), "状态流转原因码 N10");
        }
    }

    @Test
    void 列入_灰名单同样置blacklisted_契约优先于demo() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            PartnerBlacklistCmd cmd = baseCmd(pid);
            cmd.setType("gray");
            service.create(cmd);
            assertEquals("blacklisted", partnerRepo.selectById(pid).getStatus(),
                    "契约 §1.3 不分 type：灰名单列入也置 blacklisted（demo 的 frozen 是偏差）");
        }
    }

    @Test
    void 列入_原因必填与类型非法_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            PartnerBlacklistCmd noReason = baseCmd(pid);
            noReason.setReason("  ");
            assertEquals("请填写列入原因",
                    assertThrows(ServiceException.class, () -> service.create(noReason)).getMessage());

            PartnerBlacklistCmd badType = baseCmd(pid);
            badType.setType("white");
            assertEquals("黑名单类型非法",
                    assertThrows(ServiceException.class, () -> service.create(badType)).getMessage());

            PartnerBlacklistCmd noPartner = baseCmd(null);
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());
        }
    }

    @Test
    void 列入_同伙伴已有active记录_查重报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            service.create(baseCmd(pid));
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(baseCmd(pid)));
            assertEquals("伙伴「伙伴" + pid + "」已在黑名单中", ex.getMessage());
        }
    }

    @Test
    void 列入_父伙伴越权_拒绝403() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT, "qualified");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(baseCmd(othersPartner)));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    @Test
    void 解禁_主档blacklisted回frozen_留痕与操作人() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            Long id = service.create(baseCmd(pid));
            changeLogRepo.clear();

            service.release(releaseCmd(id, "整改完成，解除黑名单"));

            FePartnerBlacklist saved = repo.selectById(id);
            assertEquals("released", saved.getStatus());
            assertEquals("整改完成，解除黑名单", saved.getReleaseReason());
            assertEquals("测试员", saved.getReleaseBy());
            assertNotNull(saved.getReleaseTime());

            assertEquals("frozen", partnerRepo.selectById(pid).getStatus(),
                    "解禁回 frozen 而非 qualified（需重新准入审核，契约 §1.7.6）");
            List<FePartnerChangeLog> logs = changeLogRepo.all();
            assertEquals(1, logs.size());
            assertEquals("黑名单解禁", logs.get(0).getFieldName());
            assertEquals("blacklisted", logs.get(0).getOldValue());
            assertEquals("frozen", logs.get(0).getNewValue());
            assertEquals("manual", logs.get(0).getReasonCode());
        }
    }

    @Test
    void 解禁_原因必填_非active拒绝重复操作() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            Long id = service.create(baseCmd(pid));

            assertEquals("请填写解禁原因",
                    assertThrows(ServiceException.class, () -> service.release(releaseCmd(id, " "))).getMessage());

            service.release(releaseCmd(id, "整改完成"));
            assertEquals("该黑名单记录已解禁，无需重复操作",
                    assertThrows(ServiceException.class, () -> service.release(releaseCmd(id, "再解一次"))).getMessage());
        }
    }

    @Test
    void 解禁_主档非blacklisted_只改记录不动主档() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            // 直接播种一条 active 记录（主档未被列入动作改过）
            FePartnerBlacklist seed = new FePartnerBlacklist();
            seed.setPartnerId(pid);
            seed.setPartnerName("伙伴" + pid);
            seed.setType("black");
            seed.setReason("历史遗留");
            seed.setStatus("active");
            seed.setVersion(1);
            seed.setDelFlag("0");
            Long id = repo.insert(seed);
            changeLogRepo.clear();

            service.release(releaseCmd(id, "核实无误"));

            assertEquals("released", repo.selectById(id).getStatus());
            assertEquals("qualified", partnerRepo.selectById(pid).getStatus(), "主档非 blacklisted 时不改主档");
            assertTrue(changeLogRepo.all().isEmpty(), "主档未流转则不写流水");
        }
    }

    @Test
    void 修改_不碰status_version纪律() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            Long id = service.create(baseCmd(pid));

            PartnerBlacklistCmd noVer = baseCmd(pid);
            noVer.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerBlacklistCmd cmd = baseCmd(pid);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setReason("补充列入原因细节");
            service.update(cmd);
            FePartnerBlacklist saved = repo.selectById(id);
            assertEquals("active", saved.getStatus(), "通用 update 不碰 status（状态机）");
            assertEquals("补充列入原因细节", saved.getReason());
            assertEquals(2, saved.getVersion());
        }
    }

    @Test
    void 删除_逻辑删除_混入越权整批拒绝() {
        Long mine;
        Long others;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT, "qualified")));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            others = service.create(baseCmd(partnerRepo.seed(OTHER, OTHER_DEPT, "qualified")));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请选择要删除的黑名单记录",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.remove(List.of(mine, others)));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
        }
    }

    @Test
    void 列表_默认scope收敛_超管all不收敛() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long minePid = partnerRepo.seed(ME, MY_DEPT, "qualified");
            partnerRepo.seed(OTHER, OTHER_DEPT, "qualified");
            service.page(1, 10, null);
            assertEquals(List.of(minePid), repo.lastScopePartnerIds);
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            service.page(1, 10, new FePartnerBlacklistQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
        }
    }

    // ==================== 工具 ====================

    private static PartnerBlacklistCmd baseCmd(Long partnerId) {
        PartnerBlacklistCmd cmd = new PartnerBlacklistCmd();
        cmd.setPartnerId(partnerId);
        cmd.setReason("重大违约，列入黑名单");
        return cmd;
    }

    private static PartnerBlacklistReleaseCmd releaseCmd(Long id, String reason) {
        PartnerBlacklistReleaseCmd cmd = new PartnerBlacklistReleaseCmd();
        cmd.setId(id);
        cmd.setReason(reason);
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

    /** 主档仓储 fake：黑名单服务用 selectById / selectIdsForScope / update（列入/解禁改主档） */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        Long seed(Long ownerId, Long deptId, String status) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setStatus(status);
            p.setVersion(1);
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
            throw new UnsupportedOperationException("黑名单测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("黑名单测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("黑名单测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("黑名单测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("黑名单测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("黑名单测试不按归属查伙伴");
        }

        private static FePartner copy(FePartner src) {
            FePartner dst = new FePartner();
            dst.setId(src.getId());
            dst.setName(src.getName());
            dst.setOwnerId(src.getOwnerId());
            dst.setDeptId(src.getDeptId());
            dst.setStatus(src.getStatus());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }

    /** 黑名单仓储 fake：防御性拷贝 + 乐观锁 + 逻辑删 + active 查重（对齐部分唯一索引口径） */
    private static final class FakeBlacklistRepository implements FePartnerBlacklistRepository {

        private final Map<Long, FePartnerBlacklist> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerBlacklist selectById(Long id) {
            FePartnerBlacklist stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public FePartnerBlacklist selectActiveByPartnerId(Long partnerId) {
            for (FePartnerBlacklist row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (Objects.equals(row.getPartnerId(), partnerId) && "active".equals(row.getStatus())) {
                    return copy(row);
                }
            }
            return null;
        }

        @Override
        public PageResult<FePartnerBlacklist> selectPage(int pageNum, int pageSize, FePartnerBlacklistQuery query,
                                                         List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerBlacklist> alive = new ArrayList<>();
            for (FePartnerBlacklist row : rows.values()) {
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
        public Long insert(FePartnerBlacklist entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerBlacklist entity) {
            FePartnerBlacklist stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerBlacklist next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerBlacklist stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        private static FePartnerBlacklist copy(FePartnerBlacklist src) {
            FePartnerBlacklist dst = new FePartnerBlacklist();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setPartnerName(src.getPartnerName());
            dst.setType(src.getType());
            dst.setReason(src.getReason());
            dst.setEffectiveDate(src.getEffectiveDate());
            dst.setStatus(src.getStatus());
            dst.setScope(src.getScope());
            dst.setReleaseReason(src.getReleaseReason());
            dst.setReleaseBy(src.getReleaseBy());
            dst.setReleaseTime(src.getReleaseTime());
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

    /** 流水仓储 fake：副作用留痕断言用 */
    private static final class FakeChangeLogRepository implements FePartnerChangeLogRepository {

        private final Map<Long, FePartnerChangeLog> rows = new LinkedHashMap<>();
        private long idSeq = 9000L;

        List<FePartnerChangeLog> all() {
            return new ArrayList<>(rows.values());
        }

        void clear() {
            rows.clear();
        }

        @Override
        public FePartnerChangeLog selectById(Long id) {
            return rows.get(id);
        }

        @Override
        public PageResult<FePartnerChangeLog> selectPage(int pageNum, int pageSize, FePartnerChangeLogQuery query,
                                                         List<Long> scopePartnerIds) {
            throw new UnsupportedOperationException("黑名单测试不查流水分页");
        }

        @Override
        public Long insert(FePartnerChangeLog entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, entity);
            return id;
        }

        @Override
        public List<FePartnerChangeLog> selectByPartnerId(Long partnerId) {
            List<FePartnerChangeLog> matched = new ArrayList<>();
            for (FePartnerChangeLog row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    matched.add(row);
                }
            }
            return matched;
        }
    }
}
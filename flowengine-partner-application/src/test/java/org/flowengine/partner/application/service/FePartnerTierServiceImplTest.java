package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerTierCmd;
import org.flowengine.partner.application.cmd.PartnerTierUpdateCmd;
import org.flowengine.partner.application.service.impl.FePartnerTierServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerTierQuery;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerTierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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
 * 20261116-chenweihua：伙伴 Kraljic 分层应用服务的契约口径测试（契约 01 卷资源 partnerTier）。
 *
 * <p>钉住的关键规则：quadrant 缺省按采购额/风险分判定（demo quadrantOf）、
 * quadrant 触发 7 政策字段重算（显式政策字段被覆盖）、update 动作 reason 必填落 remark、
 * 每伙伴每角色至多一条分层、乐观锁固定文案、归属借父伙伴推导的越权守卫。
 * 仓储用内存 fake，登录态用 mockStatic(LoginHelper)，不起 Spring 上下文。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerTierServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "分层记录不存在或已删除";
    private static final String PARTNER_NOT_FOUND_MSG = "伙伴不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";

    private final FakeTierRepository repo = new FakeTierRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerTierServiceImpl service = new FePartnerTierServiceImpl(repo, partnerRepo);

    // ==================== create ====================

    @Test
    void 新建_缺省象限按主轴判定_政策字段落种子() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerTierCmd cmd = new PartnerTierCmd();
            cmd.setPartnerId(partnerId);
            cmd.setRoleType("supplier");
            cmd.setSpendAmount(new BigDecimal("900"));
            cmd.setRiskLevel(50);
            Long id = service.create(cmd);

            FePartnerTier saved = repo.selectById(id);
            assertEquals("strategic", saved.getQuadrant(), "高采购(≥800)+高风险(≥40) → strategic");
            assertEquals("T1", saved.getTierCode());
            assertEquals("战略伙伴", saved.getTierName());
            assertEquals("L4", saved.getGovernanceLevel());
            assertEquals(3, saved.getReviewCycle());
            assertEquals("总监 + 总经理", saved.getApprovalLevel());
            assertEquals(60, saved.getPaymentTerm());
            assertEquals(Boolean.TRUE, saved.getQbrEnabled());
            assertEquals(1, saved.getVersion(), "契约 A.0：新建版本号置 1");
            assertEquals("0", saved.getDelFlag());
            assertEquals("tester", saved.getCreateBy());
            assertNotNull(saved.getCreateTime());
        }
    }

    @Test
    void 新建_主轴缺省_低采购低风险落常规伙伴() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerTierCmd cmd = new PartnerTierCmd();
            cmd.setPartnerId(partnerId);
            cmd.setRoleType("supplier");
            Long id = service.create(cmd);

            FePartnerTier saved = repo.selectById(id);
            assertEquals(0, BigDecimal.ZERO.compareTo(saved.getSpendAmount()), "采购额缺省 0");
            assertEquals(0, saved.getRiskLevel(), "风险分缺省 0");
            assertEquals("routine", saved.getQuadrant());
            assertEquals("T3", saved.getTierCode());
            assertEquals("常规伙伴", saved.getTierName());
            assertEquals("L2", saved.getGovernanceLevel());
            assertEquals(12, saved.getReviewCycle());
            assertEquals("经理", saved.getApprovalLevel());
            assertEquals(30, saved.getPaymentTerm());
            assertEquals(Boolean.FALSE, saved.getQbrEnabled());
        }
    }

    @Test
    void 新建_显式象限优先于主轴判定() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerTierCmd cmd = new PartnerTierCmd();
            cmd.setPartnerId(partnerId);
            cmd.setRoleType("supplier");
            cmd.setQuadrant("leverage");
            Long id = service.create(cmd);
            FePartnerTier saved = repo.selectById(id);
            assertEquals("leverage", saved.getQuadrant(), "显式象限不被主轴判定覆盖");
            assertEquals("T2", saved.getTierCode());
            assertEquals("优选伙伴", saved.getTierName());

            PartnerTierCmd bad = new PartnerTierCmd();
            bad.setPartnerId(partnerId);
            bad.setRoleType("dealer");
            bad.setQuadrant("xxx");
            assertEquals("分层取值非法",
                    assertThrows(ServiceException.class, () -> service.create(bad)).getMessage());
        }
    }

    @Test
    void 新建_守卫序_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("分层信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());

            PartnerTierCmd noPartner = new PartnerTierCmd();
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerTierCmd noRole = new PartnerTierCmd();
            noRole.setPartnerId(partnerId);
            assertEquals("角色维度不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noRole)).getMessage());

            PartnerTierCmd badRole = new PartnerTierCmd();
            badRole.setPartnerId(partnerId);
            badRole.setRoleType("vip");
            assertEquals("角色取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.create(badRole)).getMessage());

            PartnerTierCmd badRisk = new PartnerTierCmd();
            badRisk.setPartnerId(partnerId);
            badRisk.setRoleType("supplier");
            badRisk.setRiskLevel(101);
            assertEquals("风险评分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.create(badRisk)).getMessage());
        }
    }

    @Test
    void 新建_同伙伴同角色查重_不同角色放行() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerTierCmd cmd = new PartnerTierCmd();
            cmd.setPartnerId(partnerId);
            cmd.setRoleType("supplier");
            service.create(cmd);
            assertEquals("该伙伴此角色已有分层记录，请直接调整",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            PartnerTierCmd otherRole = new PartnerTierCmd();
            otherRole.setPartnerId(partnerId);
            otherRole.setRoleType("dealer");
            assertNotNull(service.create(otherRole), "不同角色维度不冲突");
        }
    }

    @Test
    void 新建_父伙伴不存在与越权_区分文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTierCmd cmd = new PartnerTierCmd();
            cmd.setPartnerId(424242L);
            cmd.setRoleType("supplier");
            assertEquals(PARTNER_NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        }
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTierCmd cmd = new PartnerTierCmd();
            cmd.setPartnerId(othersPartner);
            cmd.setRoleType("supplier");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(cmd));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    // ==================== update（通用 PUT） ====================

    @Test
    void 修改_缺version与陈旧version_报固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerTierCmd noVersion = baseCmd(partnerId);
            noVersion.setId(id);
            noVersion.setVersion(null);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());

            PartnerTierCmd stale = baseCmd(partnerId);
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion(), "冲突不得改动库里的版本");
        }
    }

    @Test
    void 修改_quadrant触发政策重算_覆盖显式政策字段() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerTierCmd cmd = new PartnerTierCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setQuadrant("strategic");
            cmd.setTierName("自定义名");
            cmd.setGovernanceLevel("L1");
            cmd.setOwner("张三");
            service.update(cmd);

            FePartnerTier saved = repo.selectById(id);
            assertEquals("strategic", saved.getQuadrant());
            assertEquals("T1", saved.getTierCode());
            assertEquals("战略伙伴", saved.getTierName(), "显式 tierName 被政策重算覆盖");
            assertEquals("L4", saved.getGovernanceLevel(), "显式 governanceLevel 被政策重算覆盖");
            assertEquals(3, saved.getReviewCycle());
            assertEquals("总监 + 总经理", saved.getApprovalLevel());
            assertEquals(60, saved.getPaymentTerm());
            assertEquals(Boolean.TRUE, saved.getQbrEnabled());
            assertEquals("张三", saved.getOwner(), "非政策字段部分更新正常应用");
            assertEquals(0, BigDecimal.ZERO.compareTo(saved.getSpendAmount()), "未传字段保持原值");
            assertEquals(2, saved.getVersion());
        }
    }

    @Test
    void 修改_不存在与越权() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTierCmd cmd = new PartnerTierCmd();
            cmd.setId(424242L);
            cmd.setVersion(1);
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        }
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTierCmd cmd = baseCmd(othersPartner);
            cmd.setId(id);
            cmd.setVersion(1);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== adjust（update 动作） ====================

    @Test
    void 调整动作_reason必填落remark_返回固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerTierUpdateCmd cmd = new PartnerTierUpdateCmd();
            cmd.setId(id);
            PartnerTierCmd patch = new PartnerTierCmd();
            patch.setQuadrant("leverage");
            cmd.setPatch(patch);
            cmd.setReason(" 采购额上升 ");
            String msg = service.adjust(cmd);
            assertEquals("「优选伙伴」分层已更新", msg, "动作文案由服务返回");

            FePartnerTier saved = repo.selectById(id);
            assertEquals("leverage", saved.getQuadrant());
            assertEquals("T2", saved.getTierCode());
            assertEquals("采购额上升", saved.getRemark(), "reason 去空白落 remark 内部列");
            assertEquals(2, saved.getVersion(), "动作不带 version，用存量版本命中乐观锁");
        }
    }

    @Test
    void 调整动作_守卫序_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("分层记录 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.adjust(null)).getMessage());

            PartnerTierUpdateCmd notFound = new PartnerTierUpdateCmd();
            notFound.setId(424242L);
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.adjust(notFound)).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerTierUpdateCmd noReason = new PartnerTierUpdateCmd();
            noReason.setId(id);
            assertEquals("请填写分层调整原因",
                    assertThrows(ServiceException.class, () -> service.adjust(noReason)).getMessage());

            PartnerTierUpdateCmd noPatch = new PartnerTierUpdateCmd();
            noPatch.setId(id);
            noPatch.setReason("原因");
            assertEquals("分层调整内容不能为空",
                    assertThrows(ServiceException.class, () -> service.adjust(noPatch)).getMessage());
        }
    }

    @Test
    void 调整动作_越权拒绝() {
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTierUpdateCmd cmd = new PartnerTierUpdateCmd();
            cmd.setId(id);
            cmd.setReason("原因");
            cmd.setPatch(new PartnerTierCmd());
            ServiceException ex = assertThrows(ServiceException.class, () -> service.adjust(cmd));
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== detail / remove / page ====================

    @Test
    void 详情_不存在与越权() {
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner));
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.detail(424242L)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(id));
            assertEquals(403, ex.getCode());
        }
    }

    @Test
    void 删除_逻辑删除_不存在整批拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));
            assertEquals("请选择要删除的分层记录",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(id, 424242L))).getMessage());
            assertNotNull(repo.selectById(id), "整批拒绝时不得误删合法记录");

            service.remove(List.of(id));
            assertNull(repo.selectById(id));
            assertEquals("1", repo.raw(id).getDelFlag(), "库里留痕 del_flag=1");
        }
    }

    @Test
    void 列表_scope收敛_空scope短路_超管不收敛() {
        Long mine = partnerRepo.seed(ME, MY_DEPT);
        Long others = partnerRepo.seed(OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(baseCmd(mine));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(baseCmd(others));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PageResult<FePartnerTier> result = service.page(1, 10, null);
            assertEquals(List.of(mine), repo.lastScopePartnerIds, "默认 mine 收敛到我的伙伴");
            assertEquals(1, result.getTotal());
            assertEquals(mine, result.getRows().get(0).getPartnerId());
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            PageResult<FePartnerTier> result = service.page(1, 9999, new FePartnerTierQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
            assertEquals(2, result.getTotal());
            assertEquals(500, repo.lastPageSize, "契约 00 卷：pageSize 上限 500");
        }
    }

    @Test
    void 列表_无可访问伙伴_空页且不打仓储() {
        partnerRepo.seed(ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PageResult<FePartnerTier> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds, "空集合时不应调用仓储分页（避免非法 IN ()）");
        }
    }

    // ==================== 工具 ====================

    private static PartnerTierCmd baseCmd(Long partnerId) {
        PartnerTierCmd cmd = new PartnerTierCmd();
        cmd.setPartnerId(partnerId);
        cmd.setRoleType("supplier");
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

    /** 主档仓储 fake：分层服务只用 selectById 与 selectIdsForScope，其余方法不参与 */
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
            throw new UnsupportedOperationException("分层测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("分层测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("分层测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("分层测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("分层测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("分层测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("分层测试不按归属查伙伴");
        }
    }

    /** 分层仓储 fake：语义对齐 FePartnerTierRepositoryImpl（防御性拷贝 + 乐观锁 + 逻辑删） */
    private static final class FakeTierRepository implements FePartnerTierRepository {

        private final Map<Long, FePartnerTier> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;
        int lastPageNum;
        int lastPageSize;

        @Override
        public FePartnerTier selectById(Long id) {
            FePartnerTier stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerTier> selectPage(int pageNum, int pageSize, FePartnerTierQuery query,
                                                    List<Long> scopePartnerIds) {
            this.lastPageNum = pageNum;
            this.lastPageSize = pageSize;
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerTier> alive = new ArrayList<>();
            for (FePartnerTier row : rows.values()) {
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
        public Long insert(FePartnerTier entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerTier entity) {
            FePartnerTier stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerTier next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerTier stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<FePartnerTier> selectByPartnerId(Long partnerId) {
            List<FePartnerTier> result = new ArrayList<>();
            for (FePartnerTier row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    result.add(copy(row));
                }
            }
            return result;
        }

        @Override
        public List<FePartnerTier> selectByPartnerIds(List<Long> partnerIds) {
            List<FePartnerTier> result = new ArrayList<>();
            for (FePartnerTier row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (partnerIds == null || (row.getPartnerId() != null && partnerIds.contains(row.getPartnerId()))) {
                    result.add(copy(row));
                }
            }
            return result;
        }

        /** 绕过 del_flag 过滤看库里原始行（逻辑删留痕断言用） */
        FePartnerTier raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerTier copy(FePartnerTier src) {
            FePartnerTier dst = new FePartnerTier();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setRoleType(src.getRoleType());
            dst.setQuadrant(src.getQuadrant());
            dst.setTierCode(src.getTierCode());
            dst.setTierName(src.getTierName());
            dst.setSpendAmount(src.getSpendAmount());
            dst.setRiskLevel(src.getRiskLevel());
            dst.setGovernanceLevel(src.getGovernanceLevel());
            dst.setReviewCycle(src.getReviewCycle());
            dst.setApprovalLevel(src.getApprovalLevel());
            dst.setPaymentTerm(src.getPaymentTerm());
            dst.setQbrEnabled(src.getQbrEnabled());
            dst.setOwner(src.getOwner());
            dst.setUpdatedAt(src.getUpdatedAt());
            dst.setVersion(src.getVersion());
            dst.setRemark(src.getRemark());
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
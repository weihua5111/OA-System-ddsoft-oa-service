package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerEngagementMetricCmd;
import org.flowengine.partner.application.service.impl.FePartnerEngagementMetricServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.query.FePartnerEngagementMetricQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerEngagementMetricRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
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
 * 20261116-chenweihua：伙伴参与度指标应用服务的契约口径测试（契约 01 卷资源 engagementMetric）。
 *
 * <p>钉住的关键规则：create 缺省按 demo 种子公式算 activeScore
 * （min(100, round(loginDays*1.6 + profile*0.2 + training*0.25 + asset*0.2 − response*0.15))，
 * 只做上限不做下限 clamp）、level 缺省按阈值 80/62/45；显式 activeScore/level 是可编辑字段原样保存；
 * update 不强制重算（忠实 demo saveEngagement）；每伙伴每期间至多一条（trim 后判重、改自身排除自己）；
 * 乐观锁固定文案、归属借父伙伴推导的越权守卫。
 * 仓储用内存 fake，登录态用 mockStatic(LoginHelper)，不起 Spring 上下文。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerEngagementMetricServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "参与度指标不存在或已删除";
    private static final String PARTNER_NOT_FOUND_MSG = "伙伴不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";
    private static final String DUP_PERIOD_MSG = "该伙伴本期间已有参与度记录，请直接修改";

    private final FakeEngagementMetricRepository repo = new FakeEngagementMetricRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerEngagementMetricServiceImpl service =
            new FePartnerEngagementMetricServiceImpl(repo, partnerRepo);

    // ==================== create ====================

    @Test
    void 新建_缺省种子公式_97分excellent() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerEngagementMetricCmd cmd = baseCmd(partnerId, " 2026-Q3 ");
            cmd.setLoginDays(20);
            cmd.setProfileCompleteness(new BigDecimal("100"));
            cmd.setTrainingCompletion(new BigDecimal("100"));
            cmd.setAssetDownload(100);
            cmd.setResponseHours(BigDecimal.ZERO);
            Long id = service.create(cmd);

            FePartnerEngagementMetric saved = repo.selectById(id);
            assertEquals("2026-Q3", saved.getPeriod(), "期间去空白落库");
            // 20*1.6 + 100*0.2 + 100*0.25 + 100*0.2 − 0 = 32+20+25+20 = 97
            assertEquals(0, new BigDecimal("97").compareTo(saved.getActiveScore()), "种子公式 97");
            assertEquals("excellent", saved.getLevel(), "97 ≥ 80 → excellent");
            assertEquals(1, saved.getVersion(), "契约 A.0：新建版本号置 1");
            assertEquals("0", saved.getDelFlag());
            assertEquals("tester", saved.getCreateBy());
            assertEquals("tester", saved.getUpdateBy());
            assertNotNull(saved.getCreateTime());
            assertNotNull(saved.getUpdateTime());
        }
    }

    @Test
    void 新建_种子公式_四舍五入与上限clamp() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerEngagementMetricCmd round = baseCmd(partnerId, "2026-Q3");
            round.setLoginDays(30);
            round.setProfileCompleteness(new BigDecimal("50"));
            round.setTrainingCompletion(new BigDecimal("40"));
            round.setAssetDownload(20);
            round.setResponseHours(new BigDecimal("10"));
            // 30*1.6 + 50*0.2 + 40*0.25 + 20*0.2 − 10*0.15 = 48+10+10+4−1.5 = 70.5 → round 71
            FePartnerEngagementMetric savedRound = repo.selectById(service.create(round));
            assertEquals(0, new BigDecimal("71").compareTo(savedRound.getActiveScore()), "70.5 四舍五入 71");
            assertEquals("good", savedRound.getLevel(), "71 ∈ [62,80) → good");

            PartnerEngagementMetricCmd cap = baseCmd(partnerId, "2026-Q4");
            cap.setLoginDays(30);
            cap.setProfileCompleteness(new BigDecimal("100"));
            cap.setTrainingCompletion(new BigDecimal("100"));
            cap.setAssetDownload(100);
            // 48+20+25+20 = 113 → min(100, 113) = 100
            FePartnerEngagementMetric savedCap = repo.selectById(service.create(cap));
            assertEquals(0, new BigDecimal("100").compareTo(savedCap.getActiveScore()), "上限 clamp 100");
            assertEquals("excellent", savedCap.getLevel());
        }
    }

    @Test
    void 新建_种子公式_不下限clamp_负分落risk() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerEngagementMetricCmd cmd = baseCmd(partnerId, "2026-Q3");
            cmd.setResponseHours(new BigDecimal("100"));
            Long id = service.create(cmd);

            FePartnerEngagementMetric saved = repo.selectById(id);
            assertEquals(0, saved.getLoginDays(), "登录天数缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(saved.getProfileCompleteness()), "档案完整度缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(saved.getTrainingCompletion()), "培训完成度缺省 0");
            assertEquals(0, saved.getAssetDownload(), "资产下载缺省 0");
            // 0 − 100*0.15 = −15，demo 只做上限不做下限 clamp，忠实保留负分
            assertEquals(0, new BigDecimal("-15").compareTo(saved.getActiveScore()), "负分不下限 clamp");
            assertEquals("risk", saved.getLevel(), "−15 < 45 → risk");
        }
    }

    @Test
    void 新建_显式总分与等级原样保存_越界与非法拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerEngagementMetricCmd explicit = baseCmd(partnerId, "2026-Q3");
            explicit.setActiveScore(new BigDecimal("55"));
            explicit.setLevel("watch");
            FePartnerEngagementMetric saved = repo.selectById(service.create(explicit));
            assertEquals(0, new BigDecimal("55").compareTo(saved.getActiveScore()),
                    "显式总分不被种子公式覆盖（缺省指标算出来是 0）");
            assertEquals("watch", saved.getLevel(), "显式等级不被阈值覆盖");

            PartnerEngagementMetricCmd negative = baseCmd(partnerId, "2026-Q4");
            negative.setActiveScore(new BigDecimal("-1"));
            assertEquals("参与度总分须在 0-100 之间",
                    assertThrows(ServiceException.class, () -> service.create(negative)).getMessage());

            PartnerEngagementMetricCmd over = baseCmd(partnerId, "2026-Q4");
            over.setActiveScore(new BigDecimal("101"));
            assertEquals("参与度总分须在 0-100 之间",
                    assertThrows(ServiceException.class, () -> service.create(over)).getMessage());

            PartnerEngagementMetricCmd badLevel = baseCmd(partnerId, "2026-Q4");
            badLevel.setLevel("vip");
            assertEquals("健康度等级取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.create(badLevel)).getMessage());
        }
    }

    @Test
    void 新建_守卫序_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("参与度指标信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());

            PartnerEngagementMetricCmd noPartner = new PartnerEngagementMetricCmd();
            noPartner.setPeriod("2026-Q3");
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());

            PartnerEngagementMetricCmd blankPeriod = new PartnerEngagementMetricCmd();
            blankPeriod.setPartnerId(424242L);
            blankPeriod.setPeriod(" ");
            assertEquals("统计期间不能为空",
                    assertThrows(ServiceException.class, () -> service.create(blankPeriod)).getMessage());
        }
    }

    @Test
    void 新建_同伙伴同期间查重_trim后判重_不同期间与不同伙伴放行() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            service.create(baseCmd(partnerId, "2026-Q3"));
            assertEquals(DUP_PERIOD_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.create(baseCmd(partnerId, "2026-Q3"))).getMessage());
            assertEquals(DUP_PERIOD_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.create(baseCmd(partnerId, " 2026-Q3 "))).getMessage(),
                    "trim 后相同也算重复");

            assertNotNull(service.create(baseCmd(partnerId, "2026-Q4")), "不同期间不冲突");
            Long partner2 = partnerRepo.seed(ME, MY_DEPT);
            assertNotNull(service.create(baseCmd(partner2, "2026-Q3")), "不同伙伴同期间不冲突");
        }
    }

    @Test
    void 新建_父伙伴不存在与越权_区分文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(PARTNER_NOT_FOUND_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.create(baseCmd(424242L, "2026-Q3"))).getMessage());
        }
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.create(baseCmd(othersPartner, "2026-Q3")));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    // ==================== update ====================

    @Test
    void 修改_缺id缺version陈旧version_固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("参与度指标 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("参与度指标 id 不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.update(new PartnerEngagementMetricCmd())).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId, "2026-Q3"));

            PartnerEngagementMetricCmd noVersion = baseCmd(partnerId, "2026-Q3");
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());

            PartnerEngagementMetricCmd stale = baseCmd(partnerId, "2026-Q3");
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion(), "冲突不得改动库里的版本");
        }
    }

    @Test
    void 修改_不强制重算_传什么存什么() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerEngagementMetricCmd seed = baseCmd(partnerId, "2026-Q3");
            seed.setLoginDays(20);
            seed.setProfileCompleteness(new BigDecimal("100"));
            seed.setTrainingCompletion(new BigDecimal("100"));
            seed.setAssetDownload(100);
            Long id = service.create(seed);
            assertEquals(0, new BigDecimal("97").compareTo(repo.selectById(id).getActiveScore()));

            PartnerEngagementMetricCmd cmd = new PartnerEngagementMetricCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setLoginDays(5);
            cmd.setActiveScore(new BigDecimal("50"));
            cmd.setLevel("watch");
            service.update(cmd);

            FePartnerEngagementMetric saved = repo.selectById(id);
            assertEquals(5, saved.getLoginDays());
            assertEquals(0, new BigDecimal("50").compareTo(saved.getActiveScore()),
                    "不重算：若按新指标重算应为 73，实际保存显式 50");
            assertEquals("watch", saved.getLevel(), "显式等级不被阈值重算覆盖");
            assertEquals(0, new BigDecimal("100").compareTo(saved.getProfileCompleteness()), "未传字段保持原值");
            assertEquals("2026-Q3", saved.getPeriod(), "未传期间保持原值");
            assertEquals(2, saved.getVersion());
            assertEquals("tester", saved.getUpdateBy());
            assertNotNull(saved.getUpdateTime());
        }
    }

    @Test
    void 修改_期间变更查重_排除自身() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id1 = service.create(baseCmd(partnerId, "2026-Q3"));
            Long id2 = service.create(baseCmd(partnerId, "2026-Q4"));

            PartnerEngagementMetricCmd same = new PartnerEngagementMetricCmd();
            same.setId(id1);
            same.setVersion(1);
            same.setPeriod(" 2026-Q3 ");
            service.update(same);
            assertEquals("2026-Q3", repo.selectById(id1).getPeriod(), "trim 后与自身相同不触发查重");
            assertEquals(2, repo.selectById(id1).getVersion());

            PartnerEngagementMetricCmd clash = new PartnerEngagementMetricCmd();
            clash.setId(id2);
            clash.setVersion(1);
            clash.setPeriod("2026-Q3");
            assertEquals(DUP_PERIOD_MSG,
                    assertThrows(ServiceException.class, () -> service.update(clash)).getMessage());

            PartnerEngagementMetricCmd clash2 = new PartnerEngagementMetricCmd();
            clash2.setId(id1);
            clash2.setVersion(2);
            clash2.setPeriod("2026-Q4");
            assertEquals(DUP_PERIOD_MSG,
                    assertThrows(ServiceException.class, () -> service.update(clash2)).getMessage(),
                    "改到别人占用的期间同样拒绝");

            PartnerEngagementMetricCmd fresh = new PartnerEngagementMetricCmd();
            fresh.setId(id1);
            fresh.setVersion(2);
            fresh.setPeriod("2027-Q1");
            service.update(fresh);
            assertEquals("2027-Q1", repo.selectById(id1).getPeriod());
            assertEquals(3, repo.selectById(id1).getVersion());
        }
    }

    @Test
    void 修改_非法总分与等级_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId, "2026-Q3"));

            PartnerEngagementMetricCmd over = new PartnerEngagementMetricCmd();
            over.setId(id);
            over.setVersion(1);
            over.setActiveScore(new BigDecimal("101"));
            assertEquals("参与度总分须在 0-100 之间",
                    assertThrows(ServiceException.class, () -> service.update(over)).getMessage());

            PartnerEngagementMetricCmd badLevel = new PartnerEngagementMetricCmd();
            badLevel.setId(id);
            badLevel.setVersion(1);
            badLevel.setLevel("vip");
            assertEquals("健康度等级取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.update(badLevel)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion(), "校验失败不得改动版本");
        }
    }

    @Test
    void 修改_不存在与越权() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerEngagementMetricCmd notFound = new PartnerEngagementMetricCmd();
            notFound.setId(424242L);
            notFound.setVersion(1);
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.update(notFound)).getMessage());
        }
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner, "2026-Q3"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerEngagementMetricCmd cmd = new PartnerEngagementMetricCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== detail / remove / page ====================

    @Test
    void 详情_id空守卫_不存在与越权() {
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner, "2026-Q3"));
            assertEquals("参与度指标 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.detail(424242L)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(id));
            assertEquals(403, ex.getCode());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            assertEquals(id, service.detail(id).getId(), "归属人可查自己的记录");
        }
    }

    @Test
    void 删除_逻辑删除_不存在与越权整批拒绝() {
        Long mine;
        Long others;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT), "2026-Q3"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            others = service.create(baseCmd(partnerRepo.seed(OTHER, OTHER_DEPT), "2026-Q3"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请选择要删除的参与度指标",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.remove(List.of(mine, 424242L))).getMessage());
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.remove(List.of(mine, others)));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(mine), "整批拒绝时不得误删合法记录");

            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
            assertEquals("1", repo.raw(mine).getDelFlag(), "库里留痕 del_flag=1");
        }
    }

    @Test
    void 列表_scope收敛_空scope短路_超管不收敛() {
        Long mine = partnerRepo.seed(ME, MY_DEPT);
        Long others = partnerRepo.seed(OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(baseCmd(mine, "2026-Q3"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(baseCmd(others, "2026-Q3"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PageResult<FePartnerEngagementMetric> result = service.page(1, 10, null);
            assertEquals(List.of(mine), repo.lastScopePartnerIds, "默认 mine 收敛到我的伙伴");
            assertEquals(1, result.getTotal());
            assertEquals(mine, result.getRows().get(0).getPartnerId());
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            PageResult<FePartnerEngagementMetric> result =
                    service.page(1, 9999, new FePartnerEngagementMetricQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
            assertEquals(2, result.getTotal());
            assertEquals(500, repo.lastPageSize, "契约 00 卷：pageSize 上限 500");
        }
    }

    @Test
    void 列表_无可访问伙伴_空页且不打仓储() {
        partnerRepo.seed(ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PageResult<FePartnerEngagementMetric> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds, "空集合时不应调用仓储分页（避免非法 IN ()）");
        }
    }

    // ==================== 工具 ====================

    private static PartnerEngagementMetricCmd baseCmd(Long partnerId, String period) {
        PartnerEngagementMetricCmd cmd = new PartnerEngagementMetricCmd();
        cmd.setPartnerId(partnerId);
        cmd.setPeriod(period);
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

    /** 主档仓储 fake：参与度服务只用 selectById 与 selectIdsForScope，其余方法不参与 */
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
            throw new UnsupportedOperationException("参与度测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("参与度测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("参与度测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("参与度测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("参与度测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("参与度测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("参与度测试不按归属查伙伴");
        }
    }

    /** 参与度仓储 fake：语义对齐 FePartnerEngagementMetricRepositoryImpl（防御性拷贝 + 乐观锁 + 逻辑删） */
    private static final class FakeEngagementMetricRepository implements FePartnerEngagementMetricRepository {

        private final Map<Long, FePartnerEngagementMetric> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;
        int lastPageNum;
        int lastPageSize;

        @Override
        public FePartnerEngagementMetric selectById(Long id) {
            FePartnerEngagementMetric stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerEngagementMetric> selectPage(int pageNum, int pageSize,
                                                                FePartnerEngagementMetricQuery query,
                                                                List<Long> scopePartnerIds) {
            this.lastPageNum = pageNum;
            this.lastPageSize = pageSize;
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerEngagementMetric> alive = new ArrayList<>();
            for (FePartnerEngagementMetric row : rows.values()) {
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
        public Long insert(FePartnerEngagementMetric entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerEngagementMetric entity) {
            FePartnerEngagementMetric stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerEngagementMetric next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerEngagementMetric stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<FePartnerEngagementMetric> selectByPartnerIds(List<Long> partnerIds) {
            List<FePartnerEngagementMetric> result = new ArrayList<>();
            for (FePartnerEngagementMetric row : rows.values()) {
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
        FePartnerEngagementMetric raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerEngagementMetric copy(FePartnerEngagementMetric src) {
            FePartnerEngagementMetric dst = new FePartnerEngagementMetric();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setPeriod(src.getPeriod());
            dst.setLoginDays(src.getLoginDays());
            dst.setProfileCompleteness(src.getProfileCompleteness());
            dst.setTrainingCompletion(src.getTrainingCompletion());
            dst.setAssetDownload(src.getAssetDownload());
            dst.setResponseHours(src.getResponseHours());
            dst.setActiveScore(src.getActiveScore());
            dst.setLevel(src.getLevel());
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
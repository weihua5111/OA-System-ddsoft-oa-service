package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerCmd;
import org.flowengine.partner.application.service.impl.FePartnerInfoServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.query.FePartnerQuery;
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
 * 20261115-chenweihua：伙伴主档应用服务的契约口径测试（契约 01 卷资源 info）。
 *
 * <p>与 8084 实机验证（32/32）互补：实机证明「整条链路通」，这里把关键业务规则
 * 钉成可回归的断言 —— 固定文案逐字、version 纪律、状态机/归属保护、数据范围守卫。
 * 仓储用内存 fake（与 okr 的 OkrTest*Repos 同手法），登录态用 mockStatic(LoginHelper)，
 * 不起 Spring 上下文、不碰数据库。
 *
 * <p>fake 的 selectById 返回<b>防御性拷贝</b>：真实仓储每次查询都经 Converter 新建实体，
 * 若 fake 返回同一引用，「陈旧 version」用例里服务改的就是库里那份，冲突永远测不出来。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerInfoServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    /** 契约 A.0 固定文案：前端原样弹用户，逐字钉住 */
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "伙伴不存在或已删除";
    private static final String DUP_CREDIT_MSG = "信用代码已存在，请检查";

    private final FakePartnerRepository repo = new FakePartnerRepository();
    private final FePartnerInfoServiceImpl service = new FePartnerInfoServiceImpl(repo);

    // ==================== create ====================

    @Test
    void 新建_默认值与系统维护字段符合契约() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd cmd = baseCmd();
            Long id = service.create(cmd);

            FePartner saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion(), "契约 A.0：新建版本号置 1");
            assertTrue(saved.getPartnerNo().startsWith("HB"), "编号服务端生成 HB 前缀");
            assertEquals("potential", saved.getStatus(), "未传 status 默认潜在");
            assertEquals("manual", saved.getSource(), "未传 source 默认手动建档");
            assertEquals("[]", saved.getRoles(), "角色空数组而不是 null");
            assertEquals("[]", saved.getTagIds());
            assertEquals("[]", saved.getCategoryIds());
            assertEquals("0", saved.getDelFlag());
            assertEquals(BigDecimal.ZERO, saved.getRegisterCapital(), "注册资本缺省 0");
            assertEquals(BigDecimal.ZERO, saved.getAnnualAmount(), "年度金额缺省 0");
            assertEquals(0, saved.getRiskScore(), "风险评分缺省 0");
            assertNull(saved.getLastFollowTime(), "新建还没有跟进记录");
            assertEquals(ME, saved.getOwnerId(), "归属缺省落当前登录人");
            assertEquals("测试员", saved.getOwnerName());
            assertEquals(MY_DEPT, saved.getDeptId());
            assertEquals("测试部", saved.getDeptName());
            assertEquals("tester", saved.getCreateBy(), "审计列存登录账号");
            assertEquals("tester", saved.getUpdateBy());
            assertNotNull(saved.getCreateTime());
        }
    }

    @Test
    void 新建_信用代码重复_报固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(baseCmd());
            PartnerCmd again = baseCmd();
            again.setName("另一家伙伴");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(again));
            assertEquals(DUP_CREDIT_MSG, ex.getMessage());
        }
    }

    @Test
    void 新建_非法状态或来源_报中文业务异常() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd badStatus = baseCmd();
            badStatus.setStatus("vip");
            assertEquals("状态取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());

            PartnerCmd badSource = baseCmd();
            badSource.setSource("unknown");
            assertEquals("来源取值非法：unknown",
                    assertThrows(ServiceException.class, () -> service.create(badSource)).getMessage());
        }
    }

    @Test
    void 新建_风险评分越界_报区间文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd high = baseCmd();
            high.setRiskScore(101);
            assertEquals("风险评分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.create(high)).getMessage());

            PartnerCmd low = baseCmd();
            low.setRiskScore(-1);
            assertEquals("风险评分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.create(low)).getMessage());
        }
    }

    @Test
    void 新建_角色逐项校验_缺省状态补active() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd ok = baseCmd();
            PartnerRoleItem role = new PartnerRoleItem();
            role.setType("supplier");
            role.setGrade("A");
            role.setQualifiedDate("2026-01-01");
            ok.setRoles(List.of(role));
            FePartner saved = repo.selectById(service.create(ok));
            assertTrue(saved.getRoles().contains("\"status\":\"active\""), "缺省角色状态补 active");
            assertTrue(saved.getRoles().contains("\"type\":\"supplier\""));

            // 每个非法用例换不同信用代码：服务先查重后校角色，
            // 复用 baseCmd 的代码会先撞「信用代码已存在」，测不到角色校验本身
            PartnerCmd badType = baseCmd();
            badType.setCreditCode("91350200MA34XXXX0B");
            PartnerRoleItem r2 = new PartnerRoleItem();
            r2.setType("vip");
            r2.setGrade("A");
            badType.setRoles(List.of(r2));
            assertEquals("伙伴角色取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.create(badType)).getMessage());

            PartnerCmd badGrade = baseCmd();
            badGrade.setCreditCode("91350200MA34XXXX0C");
            PartnerRoleItem r3 = new PartnerRoleItem();
            r3.setType("supplier");
            r3.setGrade("S");
            badGrade.setRoles(List.of(r3));
            assertEquals("等级取值非法：S",
                    assertThrows(ServiceException.class, () -> service.create(badGrade)).getMessage());

            PartnerCmd badDate = baseCmd();
            badDate.setCreditCode("91350200MA34XXXX0D");
            PartnerRoleItem r4 = new PartnerRoleItem();
            r4.setType("supplier");
            r4.setGrade("A");
            r4.setQualifiedDate("2026/01/01");
            badDate.setRoles(List.of(r4));
            assertEquals("角色资格日期格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.create(badDate)).getMessage());
        }
    }

    @Test
    void 新建_必填缺失_报对应文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("伙伴信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());

            PartnerCmd noName = baseCmd();
            noName.setName("  ");
            assertEquals("伙伴名称不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noName)).getMessage());

            PartnerCmd noCredit = baseCmd();
            noCredit.setCreditCode(null);
            assertEquals("信用代码不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noCredit)).getMessage());
        }
    }

    @Test
    void 新建_无登录态且未传归属_拒绝而不是落空归属() {
        // 必须显式 stub null：Mockito 对未 stub 的 Long 返回值默认给 0L 而非 null，
        // 不显式置 null 会让归属默认值拿到 0、绕过非空守卫（20261115 诊断实测 getUserId=0）
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(null);
            login.when(LoginHelper::getDeptId).thenReturn(null);
            PartnerCmd cmd = baseCmd();
            assertEquals("伙伴归属人不能为空",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        }
    }

    // ==================== update ====================

    @Test
    void 修改_缺version_报乐观锁固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            PartnerCmd cmd = baseCmd();
            cmd.setId(id);
            cmd.setVersion(null);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        }
    }

    @Test
    void 修改_陈旧version_报乐观锁固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            PartnerCmd cmd = baseCmd();
            cmd.setId(id);
            cmd.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion(), "冲突不得改动库里的版本");
        }
    }

    @Test
    void 修改_成功时版本递增_且忽略status与归属入参() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            PartnerCmd cmd = baseCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setName("改名后的伙伴");
            // 状态机与归属保护：通用 update 带了也不生效
            cmd.setStatus("qualified");
            cmd.setOwnerId(OTHER);
            cmd.setOwnerName("别人");
            cmd.setDeptId(OTHER_DEPT);
            cmd.setPartnerNo("HB999");
            cmd.setLastFollowTime("2026-11-15 10:00:00");
            service.update(cmd);

            FePartner saved = repo.selectById(id);
            assertEquals("改名后的伙伴", saved.getName());
            assertEquals(2, saved.getVersion(), "命中后版本 +1");
            assertEquals("potential", saved.getStatus(), "status 是状态机，通用编辑不碰");
            assertEquals(ME, saved.getOwnerId(), "归属变更走专用动作，通用编辑不碰");
            assertEquals("测试员", saved.getOwnerName());
            assertEquals(MY_DEPT, saved.getDeptId());
            assertTrue(saved.getPartnerNo().startsWith("HB"), "编号系统维护");
            assertNull(saved.getLastFollowTime(), "最后跟进时间由跟进记录维护");
        }
    }

    @Test
    void 修改_不存在_报固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd cmd = baseCmd();
            cmd.setId(424242L);
            cmd.setVersion(1);
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        }
    }

    @Test
    void 修改_信用代码与他人重复_报固定文案_改自身放行() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long first = service.create(baseCmd());
            PartnerCmd second = baseCmd();
            second.setName("第二家");
            second.setCreditCode("91350200MA34XXXX0B");
            Long secondId = service.create(second);

            PartnerCmd clash = baseCmd();
            clash.setId(secondId);
            clash.setVersion(1);
            clash.setCreditCode("91350200MA34XXXX0A");
            assertEquals(DUP_CREDIT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(clash)).getMessage());

            // 信用代码没变（改自身资料）不应被自己挡住
            PartnerCmd self = baseCmd();
            self.setId(first);
            self.setVersion(1);
            self.setName("第一家改名");
            service.update(self);
            assertEquals("第一家改名", repo.selectById(first).getName());
        }
    }

    @Test
    void 修改_别人的数据_拒绝403() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id = service.create(baseCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PartnerCmd cmd = baseCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该伙伴", ex.getMessage());
        }
    }

    // ==================== detail / remove ====================

    @Test
    void 详情_不存在与越权_文案区分开() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id = service.create(baseCmd());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.detail(424242L)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(id));
            assertEquals(403, ex.getCode());
        }
    }

    @Test
    void 删除_逻辑删除_不存在整批拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            assertEquals("请选择要删除的伙伴",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());

            // 混入不存在的 id：整批拒绝，合法 id 也不得被删
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(id, 424242L))).getMessage());
            assertNotNull(repo.selectById(id), "整批拒绝时不得误删合法记录");

            service.remove(List.of(id));
            assertNull(repo.selectById(id), "逻辑删除后按 id 查不到");
            assertEquals("1", repo.raw(id).getDelFlag(), "库里留痕 del_flag=1");
        }
    }

    @Test
    void 删除_混入越权id_整批拒绝() {
        Long mine;
        Long others;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PartnerCmd cmd = baseCmd();
            cmd.setName("别人的伙伴");
            cmd.setCreditCode("91350200MA34XXXX0C");
            others = service.create(cmd);
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.remove(List.of(mine, others)));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(mine), "越权混批时合法记录也不得被删");
            assertNotNull(repo.selectById(others));
        }
    }

    // ==================== page ====================

    @Test
    void 列表_pageSize上限500_缺省回正() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.page(1, 9999, new FePartnerQuery().setScope("all"));
            assertEquals(500, repo.lastPageSize, "契约 00 卷：pageSize 上限 500");

            service.page(0, 0, new FePartnerQuery().setScope("all"));
            assertEquals(10, repo.lastPageSize, "未传 pageSize 默认 10");
            assertEquals(1, repo.lastPageNum, "非法页码回正为 1");
        }
    }

    @Test
    void 列表_非法筛选枚举_报中文而不是静默空集() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("状态取值非法：vip",
                    assertThrows(ServiceException.class,
                            () -> service.page(1, 10, new FePartnerQuery().setStatus("vip"))).getMessage());
            assertEquals("角色取值非法：vip",
                    assertThrows(ServiceException.class,
                            () -> service.page(1, 10, new FePartnerQuery().setRole("vip"))).getMessage());
            assertEquals("等级取值非法：S",
                    assertThrows(ServiceException.class,
                            () -> service.page(1, 10, new FePartnerQuery().setGrade("S"))).getMessage());
        }
    }

    @Test
    void 列表_默认scope收敛到我的_非超管all降级() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.page(1, 10, null);
            assertEquals(ME, repo.lastQuery.getOwnerId(), "不传 scope 按 mine 收敛");

            service.page(1, 10, new FePartnerQuery().setScope("all"));
            assertEquals(ME, repo.lastQuery.getOwnerId(), "非超管请求 all 降级为 mine");

            service.page(1, 10, new FePartnerQuery().setScope("dept"));
            assertEquals(MY_DEPT, repo.lastQuery.getDeptId(), "dept 档收敛部门");
        }
    }

    @Test
    void 列表_超管all不收敛() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            service.page(1, 10, new FePartnerQuery().setScope("all"));
            assertNull(repo.lastQuery.getOwnerId(), "超管 all 不叠加归属条件");
            assertNull(repo.lastQuery.getDeptId());
        }
    }

    // ==================== 工具 ====================

    /** 最小合法入参：名称 + 信用代码，其余走缺省 */
    private static PartnerCmd baseCmd() {
        PartnerCmd cmd = new PartnerCmd();
        cmd.setName("测试伙伴");
        cmd.setCreditCode("91350200MA34XXXX0A");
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

    /**
     * 内存仓储 fake：语义对齐 FePartnerRepositoryImpl ——
     * selectById 只查未删除且返回新实例；update 走乐观锁（WHERE version=入参，命中 +1）；
     * deleteByIds 逻辑删；countByCreditCode 只算未删除且排除自身。
     */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        int lastPageNum;
        int lastPageSize;
        FePartnerQuery lastQuery;

        @Override
        public FePartner selectById(Long id) {
            FePartner stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            this.lastPageNum = pageNum;
            this.lastPageSize = pageSize;
            this.lastQuery = query;
            List<FePartner> alive = new ArrayList<>();
            for (FePartner row : rows.values()) {
                if (!"1".equals(row.getDelFlag())) {
                    alive.add(copy(row));
                }
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartner entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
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
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartner stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            long count = 0;
            for (FePartner row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (Objects.equals(row.getId(), excludeId)) {
                    continue;
                }
                if (Objects.equals(row.getCreditCode(), creditCode)) {
                    count++;
                }
            }
            return count;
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

        /** 绕过 del_flag 过滤看库里原始行（逻辑删留痕断言用） */
        FePartner raw(Long id) {
            return rows.get(id);
        }

        /** 防御性拷贝：对齐真实仓储「每次查询新建实体」的语义 */
        private static FePartner copy(FePartner src) {
            FePartner dst = new FePartner();
            dst.setId(src.getId());
            dst.setPartnerNo(src.getPartnerNo());
            dst.setName(src.getName());
            dst.setShortName(src.getShortName());
            dst.setCreditCode(src.getCreditCode());
            dst.setLegalPerson(src.getLegalPerson());
            dst.setRegisterCapital(src.getRegisterCapital());
            dst.setEstablishDate(src.getEstablishDate());
            dst.setIndustry(src.getIndustry());
            dst.setScale(src.getScale());
            dst.setProvince(src.getProvince());
            dst.setCity(src.getCity());
            dst.setAddress(src.getAddress());
            dst.setWebsite(src.getWebsite());
            dst.setStatus(src.getStatus());
            dst.setSource(src.getSource());
            dst.setOwnerId(src.getOwnerId());
            dst.setOwnerName(src.getOwnerName());
            dst.setDeptId(src.getDeptId());
            dst.setDeptName(src.getDeptName());
            dst.setRoles(src.getRoles());
            dst.setTagIds(src.getTagIds());
            dst.setCategoryIds(src.getCategoryIds());
            dst.setLastFollowTime(src.getLastFollowTime());
            dst.setAnnualAmount(src.getAnnualAmount());
            dst.setRiskScore(src.getRiskScore());
            dst.setRemark(src.getRemark());
            dst.setDelFlag(src.getDelFlag());
            dst.setTenantId(src.getTenantId());
            dst.setVersion(src.getVersion());
            dst.setCreateBy(src.getCreateBy());
            dst.setCreateTime(src.getCreateTime());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }
}
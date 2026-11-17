package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerCmd;
import org.flowengine.partner.application.cmd.PartnerDuplicateCheckCmd;
import org.flowengine.partner.application.cmd.PartnerMergeCmd;
import org.flowengine.partner.application.cmd.PartnerRoleGradeCmd;
import org.flowengine.partner.application.cmd.PartnerStatusCmd;
import org.flowengine.partner.application.dto.Partner360VO;
import org.flowengine.partner.application.dto.PartnerDuplicateCheckVO;
import org.flowengine.partner.application.dto.PartnerHealthRowDTO;
import org.flowengine.partner.application.dto.PartnerStatsVO;
import org.flowengine.partner.application.service.impl.FePartnerInfoServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.entity.FePartnerFollow;
import org.flowengine.partner.domain.entity.FePartnerGradeLog;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.entity.FePartnerRelation;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerAdmissionRepository;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerContractRelRepository;
import org.flowengine.partner.domain.repository.FePartnerEngagementMetricRepository;
import org.flowengine.partner.domain.repository.FePartnerFollowRepository;
import org.flowengine.partner.domain.repository.FePartnerGradeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerQualificationRepository;
import org.flowengine.partner.domain.repository.FePartnerRelationRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerSensitiveChangeRepository;
import org.flowengine.partner.domain.repository.FePartnerTierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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

    /** 360/统计/健康度/合并等专用端点要跨表读写：辅助仓储用 Mockito mock，
     *  默认应答 List→空列表、int→0、Long→null，多数用例零 stub 只 verify 副作用。 */
    private final FePartnerQualificationRepository qualificationRepo = mock(FePartnerQualificationRepository.class);
    private final FePartnerContractRelRepository contractRelRepo = mock(FePartnerContractRelRepository.class);
    private final FePartnerFollowRepository followRepo = mock(FePartnerFollowRepository.class);
    private final FePartnerChangeLogRepository changeLogRepo = mock(FePartnerChangeLogRepository.class);
    private final FePartnerRelationRepository relationRepo = mock(FePartnerRelationRepository.class);
    private final FePartnerAdmissionRepository admissionRepo = mock(FePartnerAdmissionRepository.class);
    private final FePartnerGradeLogRepository gradeLogRepo = mock(FePartnerGradeLogRepository.class);
    private final FePartnerTierRepository tierRepo = mock(FePartnerTierRepository.class);
    private final FePartnerReviewPlanRepository reviewPlanRepo = mock(FePartnerReviewPlanRepository.class);
    private final FePartnerSensitiveChangeRepository sensitiveChangeRepo = mock(FePartnerSensitiveChangeRepository.class);
    private final FePartnerEngagementMetricRepository engagementMetricRepo = mock(FePartnerEngagementMetricRepository.class);

    private final FePartnerInfoServiceImpl service = new FePartnerInfoServiceImpl(
            repo, qualificationRepo, contractRelRepo, followRepo, changeLogRepo, relationRepo,
            admissionRepo, gradeLogRepo, tierRepo, reviewPlanRepo, sensitiveChangeRepo, engagementMetricRepo);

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

    // ==================== 360 视图 ====================

    @Test
    void 视图360_合同客户按类型拆分_占位空数组() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id = service.create(baseCmd());
        }
        FePartnerContractRel contract = new FePartnerContractRel()
                .setPartnerId(id).setContractType("contract").setContractNo("HT-1");
        FePartnerContractRel customer = new FePartnerContractRel()
                .setPartnerId(id).setContractType("customer").setContractNo("KH-1");
        FePartnerContractRel otherType = new FePartnerContractRel()
                .setPartnerId(id).setContractType("other");
        when(contractRelRepo.selectByPartnerId(id))
                .thenReturn(Arrays.asList(contract, customer, otherType, null));
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Partner360VO vo = service.view360(id);
            assertEquals(id, vo.getPartner().getId());
            assertEquals(1, vo.getContracts().size(), "contractType=contract 进 contracts");
            assertEquals("HT-1", vo.getContracts().get(0).getContractNo());
            assertEquals(1, vo.getCustomers().size(), "contractType=customer 进 customers");
            assertEquals("KH-1", vo.getCustomers().get(0).getContractNo());
            assertTrue(vo.getSrm().isEmpty(), "SRM 域 P1/P2 空数组占位");
            assertTrue(vo.getDrm().isEmpty());
            assertTrue(vo.getPrm().isEmpty());
            // 其余表各查一次（常数次查询，禁止 N+1），Mockito 默认应答空列表
            assertTrue(vo.getQualifications().isEmpty());
            assertTrue(vo.getFollows().isEmpty());
            assertTrue(vo.getChangelogs().isEmpty());
            assertTrue(vo.getRelations().isEmpty());
            verify(qualificationRepo, times(1)).selectByPartnerId(id);
            verify(followRepo, times(1)).selectByPartnerId(id);
            verify(changeLogRepo, times(1)).selectByPartnerId(id);
            verify(relationRepo, times(1)).selectByPartnerId(id);
        }
    }

    @Test
    void 视图360_不存在与越权_文案区分开() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id = service.create(baseCmd());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.view360(424242L)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.view360(id));
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== 统计卡片 ====================

    @Test
    void 统计_demo口径_合格数待审数临期数与金额() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd ca = baseCmd();
            ca.setStatus("qualified");
            ca.setAnnualAmount(new BigDecimal("100"));
            Long a = service.create(ca);
            PartnerCmd cb = baseCmd();
            cb.setName("潜在伙伴");
            cb.setCreditCode("91350200MA34XXXX0B");
            cb.setAnnualAmount(new BigDecimal("50"));
            Long b = service.create(cb);

            when(admissionRepo.selectByPartnerIds(any())).thenReturn(List.of(
                    new FePartnerAdmission().setPartnerId(a).setStatus("submitted"),
                    new FePartnerAdmission().setPartnerId(b).setStatus("submitted"),
                    new FePartnerAdmission().setPartnerId(a).setStatus("approved")));
            when(qualificationRepo.selectByPartnerIds(any())).thenReturn(List.of(
                    new FePartnerQualification().setPartnerId(a).setStatus("expiring"),
                    new FePartnerQualification().setPartnerId(a).setStatus("expired"),
                    new FePartnerQualification().setPartnerId(b).setStatus("valid")));

            PartnerStatsVO vo = service.stats(null);
            assertEquals(2, vo.getTotal());
            assertEquals(1, vo.getQualified(), "qualified 数主档状态，不是准入状态");
            assertEquals(2, vo.getPending(), "pending 数准入 submitted，不是伙伴状态");
            assertEquals(2, vo.getExpiring(), "expiring 含临期与过期两类");
            assertEquals(0, new BigDecimal("150").compareTo(vo.getAmount()), "金额=Σ annualAmount（万元）");
        }
    }

    @Test
    void 统计_空scope_全零且不查子资源() {
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PartnerStatsVO vo = service.stats(null);
            assertEquals(0, vo.getTotal());
            assertEquals(0, vo.getQualified());
            assertEquals(0, vo.getPending());
            assertEquals(0, vo.getExpiring());
            assertEquals(0, BigDecimal.ZERO.compareTo(vo.getAmount()));
            verifyNoInteractions(admissionRepo, qualificationRepo);
        }
    }

    @Test
    void 统计_超管all_不收敛() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd ca = baseCmd();
            ca.setStatus("qualified");
            ca.setAnnualAmount(new BigDecimal("100"));
            service.create(ca);
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PartnerCmd cb = baseCmd();
            cb.setName("别家伙伴");
            cb.setCreditCode("91350200MA34XXXX0B");
            cb.setAnnualAmount(new BigDecimal("50"));
            service.create(cb);
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            PartnerStatsVO vo = service.stats("all");
            assertEquals(2, vo.getTotal(), "超管 all 跨归属统计");
            assertEquals(1, vo.getQualified());
            assertEquals(0, new BigDecimal("150").compareTo(vo.getAmount()));
        }
    }

    // ==================== 状态流转 ====================

    @Test
    void 状态流转_合法链与流水留痕() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            transition(id, "registered", "完成注册", null);
            assertEquals("registered", repo.selectById(id).getStatus());
            assertEquals(2, repo.selectById(id).getVersion(), "流转命中乐观锁版本 +1");

            ArgumentCaptor<FePartnerChangeLog> captor = ArgumentCaptor.forClass(FePartnerChangeLog.class);
            verify(changeLogRepo, times(1)).insert(captor.capture());
            FePartnerChangeLog log = captor.getValue();
            assertEquals(id, log.getPartnerId());
            assertEquals("状态", log.getChangeType());
            assertEquals("生命周期", log.getFieldName());
            assertEquals("potential", log.getOldValue());
            assertEquals("registered（完成注册）", log.getNewValue(), "reason 拼进 newValue");
            assertNull(log.getReasonCode(), "非冻结/退出/黑名单不带原因码");
            assertEquals("测试员", log.getOperator());

            transition(id, "auditing", "提交审核", null);
            transition(id, "qualified", "审核通过", null);
            assertEquals("qualified", repo.selectById(id).getStatus());
        }
    }

    @Test
    void 状态流转_非法流转与终态_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            transition(id, "registered", "完成注册", null);
            PartnerStatusCmd jump = new PartnerStatusCmd();
            jump.setId(id);
            jump.setStatus("qualified");
            jump.setReason("想跳级");
            assertEquals("不允许从「已注册」流转到「合格」",
                    assertThrows(ServiceException.class, () -> service.transitionStatus(jump)).getMessage());

            transition(id, "auditing", "提交审核", null);
            transition(id, "qualified", "审核通过", null);
            transition(id, "exited", "终止合作", "no_business");
            jump.setStatus("registered");
            assertEquals("不允许从「已退出」流转到「已注册」",
                    assertThrows(ServiceException.class, () -> service.transitionStatus(jump)).getMessage());
        }
    }

    @Test
    void 状态流转_原因与枚举守卫() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("伙伴 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.transitionStatus(null)).getMessage());

            Long id = service.create(baseCmd());
            PartnerStatusCmd noReason = new PartnerStatusCmd();
            noReason.setId(id);
            noReason.setStatus("registered");
            assertEquals("请填写状态流转原因",
                    assertThrows(ServiceException.class, () -> service.transitionStatus(noReason)).getMessage());
            noReason.setReason("   ");
            assertEquals("请填写状态流转原因",
                    assertThrows(ServiceException.class, () -> service.transitionStatus(noReason)).getMessage());

            PartnerStatusCmd badStatus = new PartnerStatusCmd();
            badStatus.setId(id);
            badStatus.setStatus("vip");
            badStatus.setReason("原因");
            assertEquals("状态取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.transitionStatus(badStatus)).getMessage());

            // frozen 目标必须带合法原因码（N10）
            transition(id, "registered", "完成注册", null);
            transition(id, "auditing", "提交审核", null);
            transition(id, "qualified", "审核通过", null);
            PartnerStatusCmd frozen = new PartnerStatusCmd();
            frozen.setId(id);
            frozen.setStatus("frozen");
            frozen.setReason("合规冻结");
            assertEquals("请选择状态流转原因码",
                    assertThrows(ServiceException.class, () -> service.transitionStatus(frozen)).getMessage());
            frozen.setReasonCode("not_a_code");
            assertEquals("请选择状态流转原因码",
                    assertThrows(ServiceException.class, () -> service.transitionStatus(frozen)).getMessage());
        }
    }

    @Test
    void 状态流转_冻结与合格_角色启停联动() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd cmd = baseCmd();
            PartnerRoleItem role = new PartnerRoleItem();
            role.setType("supplier");
            role.setGrade("B");
            cmd.setRoles(List.of(role));
            Long id = service.create(cmd);

            transition(id, "registered", "完成注册", null);
            transition(id, "auditing", "提交审核", null);
            transition(id, "qualified", "审核通过", null);
            assertTrue(repo.selectById(id).getRoles().contains("\"status\":\"active\""),
                    "合格目标：角色全部 active");

            transition(id, "frozen", "合规冻结", "compliance_frozen");
            assertEquals("frozen", repo.selectById(id).getStatus());
            assertTrue(repo.selectById(id).getRoles().contains("\"status\":\"suspended\""),
                    "冻结目标：角色全部 suspended");

            transition(id, "qualified", "解冻恢复", null);
            assertTrue(repo.selectById(id).getRoles().contains("\"status\":\"active\""),
                    "冻结→合格：角色恢复 active");

            ArgumentCaptor<FePartnerChangeLog> captor = ArgumentCaptor.forClass(FePartnerChangeLog.class);
            verify(changeLogRepo, times(5)).insert(captor.capture());
            FePartnerChangeLog frozenLog = captor.getAllValues().get(3);
            assertEquals("compliance_frozen", frozenLog.getReasonCode(), "原因码落流水内部列");
            assertEquals("frozen（合规冻结）", frozenLog.getNewValue());
        }
    }

    // ==================== 查重 ====================

    @Test
    void 查重_名称相似度命中_全局不收敛() {
        Long b;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd ca = baseCmd();
            ca.setName("厦门测试伙伴有限公司");
            service.create(ca);
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PartnerCmd cb = baseCmd();
            cb.setName("厦门测试伙伴股份有限公司");
            cb.setCreditCode("91350200MA34XXXX0B");
            b = service.create(cb);
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerDuplicateCheckCmd cmd = new PartnerDuplicateCheckCmd();
            cmd.setName("厦门测试伙伴有限公司");
            PartnerDuplicateCheckVO vo = service.duplicateCheck(cmd);
            assertFalse(vo.isExact(), "只有名称命中时 exact=false");
            assertEquals(2, vo.getHits().size(), "自身相似 1.0 + 他人相似 0.8333 都命中（全局不收敛）");
            PartnerDuplicateCheckVO.Hit hitB = vo.getHits().stream()
                    .filter(h -> h.getId().equals(b)).findFirst().orElseThrow();
            assertEquals("厦门测试伙伴股份有限公司", hitB.getName());
            assertEquals(1.0 - 2.0 / 12, hitB.getSimilarity(), 1e-9, "相似度=1−levenshtein/maxLen");
        }
    }

    @Test
    void 查重_信用代码精确命中_similarity为1且exact() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long a = service.create(baseCmd());
            PartnerDuplicateCheckCmd cmd = new PartnerDuplicateCheckCmd();
            cmd.setCreditCode("91350200MA34XXXX0A");
            PartnerDuplicateCheckVO vo = service.duplicateCheck(cmd);
            assertTrue(vo.isExact());
            assertEquals(1, vo.getHits().size());
            assertEquals(a, vo.getHits().get(0).getId());
            assertEquals(1.0, vo.getHits().get(0).getSimilarity());
        }
    }

    @Test
    void 查重_并集去重_精确命中不被相似度覆盖() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd ca = baseCmd();
            ca.setName("厦门测试伙伴有限公司甲");
            Long a = service.create(ca);
            PartnerCmd cb = baseCmd();
            cb.setName("厦门测试伙伴股份有限公司");
            cb.setCreditCode("91350200MA34XXXX0B");
            service.create(cb);

            PartnerDuplicateCheckCmd cmd = new PartnerDuplicateCheckCmd();
            cmd.setCreditCode("91350200MA34XXXX0A");
            cmd.setName("厦门测试伙伴有限公司");
            PartnerDuplicateCheckVO vo = service.duplicateCheck(cmd);
            assertTrue(vo.isExact());
            assertEquals(2, vo.getHits().size(), "并集按 id 去重");
            PartnerDuplicateCheckVO.Hit hitA = vo.getHits().stream()
                    .filter(h -> h.getId().equals(a)).findFirst().orElseThrow();
            assertEquals(1.0, hitA.getSimilarity(), "精确命中先入映射，名称相似度不得覆盖");
        }
    }

    @Test
    void 查重_空入参_空结果() {
        assertTrue(service.duplicateCheck(null).getHits().isEmpty());
        assertFalse(service.duplicateCheck(null).isExact());
        PartnerDuplicateCheckCmd blank = new PartnerDuplicateCheckCmd();
        blank.setName("   ");
        blank.setCreditCode("");
        assertTrue(service.duplicateCheck(blank).getHits().isEmpty());
    }

    // ==================== 档案合并 ====================

    @Test
    void 合并_merge策略_转移并逻辑删_流水两侧留痕() {
        Long master;
        Long merged;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            master = service.create(baseCmd());
            PartnerCmd cm = baseCmd();
            cm.setName("被合并伙伴");
            cm.setCreditCode("91350200MA34XXXX0B");
            merged = service.create(cm);

            PartnerMergeCmd cmd = new PartnerMergeCmd();
            cmd.setMasterId(master);
            cmd.setMergedIds(List.of(merged, merged));
            cmd.setStrategy("merge");
            service.merge(cmd);
        }
        assertNull(repo.selectById(merged), "被合并方逻辑删除");
        assertEquals("1", repo.raw(merged).getDelFlag());
        assertNotNull(repo.selectById(master), "主档保留");
        verify(qualificationRepo, times(1)).reassignPartnerId(merged, master);
        verify(contractRelRepo, times(1)).reassignPartnerId(merged, master);
        verify(followRepo, times(1)).reassignPartnerId(merged, master);

        ArgumentCaptor<FePartnerChangeLog> captor = ArgumentCaptor.forClass(FePartnerChangeLog.class);
        verify(changeLogRepo, times(2)).insert(captor.capture());
        List<FePartnerChangeLog> logs = captor.getAllValues();
        assertEquals(master, logs.get(0).getPartnerId());
        assertEquals("合并", logs.get(0).getChangeType());
        assertEquals("档案合并", logs.get(0).getFieldName());
        assertNull(logs.get(0).getOldValue());
        assertEquals("并入伙伴「被合并伙伴」", logs.get(0).getNewValue());
        assertEquals(merged, logs.get(1).getPartnerId());
        assertEquals("并入主档「测试伙伴」", logs.get(1).getNewValue());
    }

    @Test
    void 合并_keep_separate_只建关系不删档() {
        Long master;
        Long merged;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            master = service.create(baseCmd());
            PartnerCmd cm = baseCmd();
            cm.setName("被合并伙伴");
            cm.setCreditCode("91350200MA34XXXX0B");
            merged = service.create(cm);

            PartnerMergeCmd cmd = new PartnerMergeCmd();
            cmd.setMasterId(master);
            cmd.setMergedIds(List.of(merged));
            cmd.setStrategy("keep_separate");
            service.merge(cmd);
        }
        assertNotNull(repo.selectById(merged), "keep_separate 不删档");
        verifyNoInteractions(qualificationRepo, contractRelRepo, followRepo);

        ArgumentCaptor<FePartnerRelation> relCaptor = ArgumentCaptor.forClass(FePartnerRelation.class);
        verify(relationRepo, times(1)).insert(relCaptor.capture());
        FePartnerRelation rel = relCaptor.getValue();
        assertEquals(master, rel.getPartnerId());
        assertEquals(merged, rel.getRelatedPartnerId());
        assertEquals("被合并伙伴", rel.getRelatedName());
        assertEquals("other", rel.getRelationType());
        assertEquals("档案合并：保留独立档案", rel.getDesc());
        assertEquals(1, rel.getVersion());

        ArgumentCaptor<FePartnerChangeLog> logCaptor = ArgumentCaptor.forClass(FePartnerChangeLog.class);
        verify(changeLogRepo, times(2)).insert(logCaptor.capture());
        assertEquals("关联伙伴「被合并伙伴」", logCaptor.getAllValues().get(0).getNewValue());
        assertEquals("并入主档「测试伙伴」", logCaptor.getAllValues().get(1).getNewValue());
    }

    @Test
    void 合并_合格被合并方_须显式确认() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long master = service.create(baseCmd());
            PartnerCmd cm = baseCmd();
            cm.setName("合格被合并方");
            cm.setCreditCode("91350200MA34XXXX0C");
            cm.setStatus("qualified");
            Long merged = service.create(cm);

            PartnerMergeCmd cmd = new PartnerMergeCmd();
            cmd.setMasterId(master);
            cmd.setMergedIds(List.of(merged));
            cmd.setStrategy("merge");
            assertEquals("伙伴「合格被合并方」为合格状态，合并前请先确认",
                    assertThrows(ServiceException.class, () -> service.merge(cmd)).getMessage());
            assertNotNull(repo.selectById(merged), "拒绝时不得删档");

            cmd.setConfirmQualified(true);
            service.merge(cmd);
            assertNull(repo.selectById(merged));
        }
    }

    @Test
    void 合并_入参守卫_文案逐字() {
        assertEquals("主档伙伴 id 不能为空",
                assertThrows(ServiceException.class, () -> service.merge(null)).getMessage());
        PartnerMergeCmd noMaster = new PartnerMergeCmd();
        assertEquals("主档伙伴 id 不能为空",
                assertThrows(ServiceException.class, () -> service.merge(noMaster)).getMessage());

        PartnerMergeCmd noMerged = new PartnerMergeCmd();
        noMerged.setMasterId(1L);
        assertEquals("请选择要合并的伙伴",
                assertThrows(ServiceException.class, () -> service.merge(noMerged)).getMessage());
        noMerged.setMergedIds(List.of());
        assertEquals("请选择要合并的伙伴",
                assertThrows(ServiceException.class, () -> service.merge(noMerged)).getMessage());

        PartnerMergeCmd self = new PartnerMergeCmd();
        self.setMasterId(1L);
        self.setMergedIds(List.of(1L));
        assertEquals("待合并伙伴不能包含主档本身",
                assertThrows(ServiceException.class, () -> service.merge(self)).getMessage());

        self.setMergedIds(List.of(2L));
        self.setStrategy("xxx");
        assertEquals("合并策略取值非法：xxx",
                assertThrows(ServiceException.class, () -> service.merge(self)).getMessage());
    }

    @Test
    void 合并_越权被合并方_拒绝403() {
        Long master;
        Long merged;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            master = service.create(baseCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PartnerCmd cm = baseCmd();
            cm.setName("别人的伙伴");
            cm.setCreditCode("91350200MA34XXXX0B");
            merged = service.create(cm);
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerMergeCmd cmd = new PartnerMergeCmd();
            cmd.setMasterId(master);
            cmd.setMergedIds(List.of(merged));
            cmd.setStrategy("merge");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.merge(cmd));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(merged));
            verifyNoInteractions(qualificationRepo, contractRelRepo, followRepo, relationRepo, changeLogRepo);
        }
    }

    // ==================== 按角色调级 ====================

    @Test
    void 调级_成功_角色回写与双留痕() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd create = baseCmd();
            PartnerRoleItem role = new PartnerRoleItem();
            role.setType("supplier");
            role.setGrade("B");
            create.setRoles(List.of(role));
            Long id = service.create(create);

            PartnerRoleGradeCmd cmd = new PartnerRoleGradeCmd();
            cmd.setPartnerId(id);
            cmd.setRoleType("supplier");
            cmd.setGrade("A");
            cmd.setReason(" 绩效优秀 ");
            service.adjustRoleGrade(cmd);

            FePartner saved = repo.selectById(id);
            assertTrue(saved.getRoles().contains("\"grade\":\"A\""), "roles[].grade 同步回写");
            assertEquals(2, saved.getVersion());

            ArgumentCaptor<FePartnerGradeLog> gradeCaptor = ArgumentCaptor.forClass(FePartnerGradeLog.class);
            verify(gradeLogRepo, times(1)).insert(gradeCaptor.capture());
            FePartnerGradeLog gradeLog = gradeCaptor.getValue();
            assertEquals(id, gradeLog.getPartnerId());
            assertEquals("supplier", gradeLog.getRoleId(), "roleId 存角色代码");
            assertEquals("B", gradeLog.getOldGrade());
            assertEquals("A", gradeLog.getNewGrade());
            assertEquals("绩效优秀", gradeLog.getReason(), "reason 去首尾空白");
            assertEquals(1, gradeLog.getVersion());
            assertTrue(gradeLog.getCreateTime().matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"),
                    "grade_log.createTime 是业务 String 字段 yyyy-MM-dd HH:mm:ss");

            ArgumentCaptor<FePartnerChangeLog> logCaptor = ArgumentCaptor.forClass(FePartnerChangeLog.class);
            verify(changeLogRepo, times(1)).insert(logCaptor.capture());
            FePartnerChangeLog log = logCaptor.getValue();
            assertEquals("分级", log.getChangeType());
            assertEquals("supplier 等级", log.getFieldName());
            assertEquals("B", log.getOldValue());
            assertEquals("A（绩效优秀）", log.getNewValue());
        }
    }

    @Test
    void 调级_入参守卫与缺角色_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("伙伴 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.adjustRoleGrade(null)).getMessage());

            Long id = service.create(baseCmd());
            PartnerRoleGradeCmd cmd = new PartnerRoleGradeCmd();
            cmd.setPartnerId(id);
            cmd.setRoleType("supplier");
            cmd.setGrade("S");
            cmd.setReason("原因");
            assertEquals("等级取值非法：S",
                    assertThrows(ServiceException.class, () -> service.adjustRoleGrade(cmd)).getMessage());

            cmd.setGrade("A");
            cmd.setReason("   ");
            assertEquals("请填写调级原因",
                    assertThrows(ServiceException.class, () -> service.adjustRoleGrade(cmd)).getMessage());

            cmd.setReason("原因");
            cmd.setRoleType("vip");
            assertEquals("角色取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.adjustRoleGrade(cmd)).getMessage());

            cmd.setRoleType("dealer");
            assertEquals("伙伴「测试伙伴」没有「经销商」角色，无法调级",
                    assertThrows(ServiceException.class, () -> service.adjustRoleGrade(cmd)).getMessage());
        }
    }

    // ==================== 健康度 ====================

    @Test
    void 健康度_demo公式逐字_四象限与issues() {
        Long partnerId;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCmd cmd = baseCmd();
            cmd.setShortName("测试简称");
            cmd.setStatus("qualified");
            PartnerRoleItem role = new PartnerRoleItem();
            role.setType("supplier");
            role.setGrade("A");
            cmd.setRoles(List.of(role));
            partnerId = service.create(cmd);
        }
        FePartnerEngagementMetric metric = new FePartnerEngagementMetric()
                .setId(501L).setPartnerId(partnerId).setPeriod("2026-Q3")
                .setLoginDays(20).setProfileCompleteness(new BigDecimal("100"))
                .setTrainingCompletion(new BigDecimal("100")).setAssetDownload(100)
                .setResponseHours(BigDecimal.ZERO).setActiveScore(new BigDecimal("97"))
                .setLevel("excellent");
        // 无主档的孤儿指标行：绩效占位「—」、名称回退 partnerId 字符串
        FePartnerEngagementMetric orphan = new FePartnerEngagementMetric()
                .setId(502L).setPartnerId(999999L).setPeriod("2026-Q3").setLevel("risk");
        when(engagementMetricRepo.selectByPartnerIds(any())).thenReturn(List.of(metric, orphan));
        when(tierRepo.selectByPartnerIds(any())).thenReturn(List.of(
                new FePartnerTier().setPartnerId(partnerId).setRoleType("supplier").setRiskLevel(20)));
        when(qualificationRepo.selectByPartnerIds(any())).thenReturn(List.of(
                new FePartnerQualification().setPartnerId(partnerId).setStatus("expired")));
        when(reviewPlanRepo.selectByPartnerIds(any())).thenReturn(List.of(
                new FePartnerReviewPlan().setPartnerId(partnerId).setStatus("overdue")));
        when(sensitiveChangeRepo.selectByPartnerIds(any())).thenReturn(List.of(
                new FePartnerSensitiveChange().setPartnerId(partnerId).setStatus("pending")));

        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            List<PartnerHealthRowDTO> rows = service.health(null);
            assertEquals(2, rows.size());

            PartnerHealthRowDTO row = rows.get(0);
            assertEquals(501L, row.getId(), "行键=参与度指标 id");
            assertEquals(partnerId, row.getPartnerId());
            assertEquals("测试简称", row.getPartnerName());
            assertEquals("2026-Q3", row.getPeriod());
            assertEquals("excellent", row.getLevel(), "level 取数据层参与度等级");
            assertEquals("A", row.getPerfGrade(), "tier.roleType 匹配角色取 grade A");
            // perf=95；compliance=100−20(失效)−20(逾期复审)−15(pending敏感)=45；risk=20×0.3=6
            assertEquals(64, row.getHealthScore(), "0.5×95+0.5×45−6=64");
            assertEquals("watch", row.getQuadrant(), "活跃但健康分<70 → watch");
            assertEquals(List.of("1 项资质失效/吊销", "1 项复审逾期", "1 条敏感变更待复核"), row.getIssues());

            PartnerHealthRowDTO orphanRow = rows.get(1);
            assertEquals(502L, orphanRow.getId());
            assertEquals("999999", orphanRow.getPartnerName(), "无主档回退 partnerId 字符串");
            assertEquals("—", orphanRow.getPerfGrade());
            assertEquals(50, orphanRow.getHealthScore(), "0.5×0+0.5×100−0=50");
            assertEquals("risk", orphanRow.getQuadrant());
            assertTrue(orphanRow.getIssues().isEmpty());
        }
    }

    @Test
    void 健康度_空scope_不打子资源库() {
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            assertTrue(service.health(null).isEmpty());
            verifyNoInteractions(engagementMetricRepo, tierRepo, qualificationRepo,
                    reviewPlanRepo, sensitiveChangeRepo);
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

    /** 状态流转快捷入口（reason 必填，reasonCode 仅冻结/退出/黑名单需要） */
    private void transition(Long id, String status, String reason, String reasonCode) {
        PartnerStatusCmd cmd = new PartnerStatusCmd();
        cmd.setId(id);
        cmd.setStatus(status);
        cmd.setReason(reason);
        cmd.setReasonCode(reasonCode);
        service.transitionStatus(cmd);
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

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            if (ids == null || ids.isEmpty()) {
                return List.of();
            }
            List<FePartner> result = new ArrayList<>();
            for (Long id : ids) {
                FePartner stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    result.add(copy(stored));
                }
            }
            return result;
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            List<FePartner> result = new ArrayList<>();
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
                result.add(copy(row));
            }
            return result;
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
            dst.setBankAccount(src.getBankAccount());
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
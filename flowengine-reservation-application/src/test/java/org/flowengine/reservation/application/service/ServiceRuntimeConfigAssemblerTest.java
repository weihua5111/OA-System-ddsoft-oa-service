package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.reservation.api.vo.ServiceRuntimeConfigVO;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.entity.FeRsvScene;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.domain.repository.FeRsvPortalRepository;
import org.flowengine.reservation.domain.repository.FeRsvSceneRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlaPolicyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 运行时配置聚合测试。
 * 20261007-chenweihua：重点验三处口径翻译——时段模型、needDoubleConfirm 合成、
 * featureFlags 的场景/门户优先级。这是 A4 唯一数据来源，翻译错了前端整站渲染都错。
 */
@Tag("dev")
@DisplayName("服务运行时配置聚合")
class ServiceRuntimeConfigAssemblerTest {

    private ServiceRuntimeConfigAssembler assembler;
    private FeRsvService service;
    private FeRsvServiceRule rule;
    private FeRsvScene scene;
    private FeRsvPortal portal;
    private FeRsvSlaPolicy slaPolicy;
    private Map<String, FeRsvFormDef> formDefs;

    /** 保留为字段以便断言 assemble 对门户/场景各只查一次 */
    private StubSceneRepository sceneRepository;
    private StubPortalRepository portalRepository;

    @BeforeEach
    void setUp() {
        service = baseService();
        rule = new FeRsvServiceRule();
        scene = new FeRsvScene();
        portal = new FeRsvPortal();
        slaPolicy = new FeRsvSlaPolicy();
        formDefs = new java.util.HashMap<>();
        sceneRepository = new StubSceneRepository();
        portalRepository = new StubPortalRepository();
        assembler = new ServiceRuntimeConfigAssembler(
                new StubServiceRepository(), new StubRuleRepository(), new StubFormDefRepository(),
                sceneRepository, portalRepository, new StubSlaRepository(),
                new ObjectMapper());
    }

    // ===== 时段模型翻译 =====

    @Test
    @DisplayName("fixed_session 翻译为契约的 session")
    void fixedSessionToSession() {
        service.setSlotModel("fixed_session");
        assertEquals("session", assembler.assemble(1L).getSlotMode());
    }

    @Test
    @DisplayName("rolling 翻译为契约的 interval")
    void rollingToInterval() {
        service.setSlotModel("rolling");
        assertEquals("interval", assembler.assemble(1L).getSlotMode());
    }

    @Test
    @DisplayName("date_only 翻译为契约的 quota")
    void dateOnlyToQuota() {
        service.setSlotModel("date_only");
        assertEquals("quota", assembler.assemble(1L).getSlotMode());
    }

    @Test
    @DisplayName("未知时段模型退化为 quota 而非原样透传")
    void unknownSlotModelFallsBackToQuota() {
        // quota 是三种模式里限制最强的：配错时宁可少卖，
        // 也不能把同一份库存卖超——时段库存是防超卖的最后一道闸
        service.setSlotModel("something_new");
        assertEquals("quota", assembler.assemble(1L).getSlotMode());
    }

    @Test
    @DisplayName("service_type 库值与契约一致不翻译")
    void serviceTypePassedThrough() {
        service.setServiceType("asset");
        assertEquals("asset", assembler.assemble(1L).getResourceType());
    }

    // ===== needDoubleConfirm 合成 =====

    @Test
    @DisplayName("两列都为 0 时 needDoubleConfirm 为 false")
    void doubleConfirmBothOff() {
        service.setNeedProviderConfirm("0");
        service.setNeedApplicantConfirm("0");
        assertFalse(assembler.assemble(1L).getNeedDoubleConfirm());
    }

    @Test
    @DisplayName("仅服务方确认时也为 true")
    void doubleConfirmProviderOnly() {
        service.setNeedProviderConfirm("1");
        service.setNeedApplicantConfirm("0");
        assertTrue(assembler.assemble(1L).getNeedDoubleConfirm());
    }

    @Test
    @DisplayName("仅申请人确认时也为 true")
    void doubleConfirmApplicantOnly() {
        service.setNeedProviderConfirm("0");
        service.setNeedApplicantConfirm("1");
        assertTrue(assembler.assemble(1L).getNeedDoubleConfirm());
    }

    @Test
    @DisplayName("空值按 false 处理")
    void switchNullTreatedAsFalse() {
        // 列都有 NOT NULL DEFAULT '0'，读到空说明是脏数据；
        // 按 true 处理会让没配过的服务凭空多出审批节点
        service.setNeedAccept(null);
        assertFalse(assembler.assemble(1L).getNeedAccept());
    }

    // ===== needPay 推导 =====

    @Test
    @DisplayName("金额大于 0 时需要缴费")
    void needPayWhenAmountPositive() {
        service.setPayAmount(new BigDecimal("88.00"));
        assertTrue(assembler.assemble(1L).getNeedPay());
    }

    @Test
    @DisplayName("金额为 0 或空时不需要缴费")
    void needPayWhenFree() {
        service.setPayAmount(BigDecimal.ZERO);
        assertFalse(assembler.assemble(1L).getNeedPay());
        service.setPayAmount(null);
        assertFalse(assembler.assemble(1L).getNeedPay());
    }

    // ===== 改约规则 =====

    @Test
    @DisplayName("取服务级规则的改约摘要")
    void rescheduleFromRule() {
        rule.setAllowReschedule("1");
        rule.setRescheduleFields("time,resource");
        rule.setRescheduleDeadlineMin(90);
        rule.setRescheduleLimit(2);
        ServiceRuntimeConfigVO config = assembler.assemble(1L);
        assertTrue(config.getAllowReschedule());
        assertEquals(List.of("time", "resource"), config.getRescheduleFields());
        assertEquals(90, config.getRescheduleDeadlineMin());
        assertEquals(2, config.getRescheduleLimit());
    }

    @Test
    @DisplayName("改约字段去重保序")
    void rescheduleFieldsDeduped() {
        // 配置成time,time,resource 时前端会拿到重复项，
        // 渲染出两个「时间」勾选框而用户不知该选哪个
        rule.setRescheduleFields("time, time ,resource,time");
        assertEquals(List.of("time", "resource"), assembler.assemble(1L).getRescheduleFields());
    }

    @Test
    @DisplayName("规则字段为 null 时逐字段兜底而非整块置空")
    void rescheduleNullFieldsFallBackIndividually() {
        // 历史数据或部分写入会让规则行存在但字段为空。
        // 整块判空会把已填好的 deadline/limit 一起丢掉，
        // 逐字段兜底才能保住其余字段的正确值
        rule.setAllowReschedule(null);
        rule.setRescheduleFields(null);
        rule.setRescheduleDeadlineMin(null);
        rule.setRescheduleLimit(null);
        ServiceRuntimeConfigVO config = assembler.assemble(1L);
        // allow_reschedule 的 DDL 默认是 '1'，按 false 处理会让用户凭空失去改约入口
        assertTrue(config.getAllowReschedule());
        assertEquals(List.of("time", "resource"), config.getRescheduleFields());
        assertEquals(120, config.getRescheduleDeadlineMin());
        assertEquals(1, config.getRescheduleLimit());
    }

    @Test
    @DisplayName("改约字段为空串时滤掉")
    void rescheduleFieldsBlankFiltered() {
        rule.setRescheduleFields("time,,resource,");
        assertEquals(List.of("time", "resource"), assembler.assemble(1L).getRescheduleFields());
    }

    @Test
    @DisplayName("改约字段整体为空时回落到 DDL 默认而非空列表")
    void rescheduleFieldsEmptyList() {
        rule.setRescheduleFields(null);
        // 返回空数组会让前端渲染出没有任何可勾选项的改约表单，
        // 用户会以为不支持改约而直接放弃；DDL 的默认是 time,resource
        assertEquals(List.of("time", "resource"), assembler.assemble(1L).getRescheduleFields());
    }

    @Test
    @DisplayName("没有规则时给与 DDL 列默认值一致的保守默认")
    void rescheduleDefaultWhenNoRule() {
        FeRsvServiceRule empty = new FeRsvServiceRule();
        ServiceRuntimeConfigAssembler noRule = new ServiceRuntimeConfigAssembler(
                new StubServiceRepository(), new StubRuleRepository(empty),
                new StubFormDefRepository(), new StubSceneRepository(), new StubPortalRepository(),
                new StubSlaRepository(), new ObjectMapper());
        ServiceRuntimeConfigVO config = noRule.assemble(1L);
        // 前端因字段缺失渲染出无意义的空表单，比给一套保守默认更糟
        assertTrue(config.getAllowReschedule());
        assertEquals(120, config.getRescheduleDeadlineMin());
        assertEquals(1, config.getRescheduleLimit());
    }

    // ===== 表单 =====

    @Test
    @DisplayName("读三类表单定义")
    void formsLoaded() {
        formDefs.put("apply", formDef(1L, "apply", "[{\"type\":\"input\",\"prop\":\"name\"}]"));
        formDefs.put("service", formDef(2L, "service", "[{\"type\":\"textarea\",\"prop\":\"note\"}]"));
        formDefs.put("review", formDef(3L, "review", "[{\"type\":\"rate\",\"prop\":\"score\"}]"));
        ServiceRuntimeConfigVO config = assembler.assemble(1L);
        assertEquals(1, config.getApplyForm().size());
        assertEquals(1, config.getServiceForm().size());
        assertEquals(1, config.getReviewForm().size());
    }

    @Test
    @DisplayName("表单不存在时为 null")
    void formsAbsentAreNull() {
        // 契约里这三项都是可选的，返回空数组会让前端以为「配了个空表单」
        ServiceRuntimeConfigVO config = assembler.assemble(1L);
        assertNull(config.getApplyForm());
        assertNull(config.getServiceForm());
        assertNull(config.getReviewForm());
    }

    @Test
    @DisplayName("表单内容非法时按空处理而不抛异常")
    void formIllegalJsonTolerated() {
        // 表单坏了不该让整个服务页打不开，用户仍应能看服务信息
        formDefs.put("apply", formDef(1L, "apply", "not-json"));
        assertNull(assembler.assemble(1L).getApplyForm());
    }

    @Test
    @DisplayName("表单存成 {rule:[...]} 包装形式时兼容")
    void formWrappedRuleSupported() {
        formDefs.put("apply", formDef(1L, "apply", "{\"rule\":[{\"type\":\"input\"}]}"));
        assertEquals(1, assembler.assemble(1L).getApplyForm().size());
    }

    // ===== 凭证 =====

    @Test
    @DisplayName("凭证默认不自动签发且用静态二维码")
    void credentialDefaults() {
        ServiceRuntimeConfigVO config = assembler.assemble(1L);
        assertFalse(config.getAutoIssueCredential());
        assertEquals("static_inline", config.getQrMode());
        assertEquals(30, config.getDynamicRefreshSec());
        assertEquals("service_voucher", config.getCredentialType());
    }

    @Test
    @DisplayName("featureFlags 可覆盖凭证默认值")
    void credentialOverriddenByFlags() {
        scene.setFeatureFlags("{\"auto_issue_credential\":true,\"qr_mode\":\"dynamic\",\"dynamic_refresh_sec\":15}");
        ServiceRuntimeConfigVO config = assembler.assemble(1L);
        assertTrue(config.getAutoIssueCredential());
        assertEquals("dynamic", config.getQrMode());
        assertEquals(15, config.getDynamicRefreshSec());
    }

    @Test
    @DisplayName("featureFlags 里的字符串型布尔按真处理")
    void stringBooleanFlagAccepted() {
        // 运营在后台手写 JSON 时把 true 写成 "true" 很常见
        scene.setFeatureFlags("{\"auto_issue_credential\":\"true\"}");
        assertTrue(assembler.assemble(1L).getAutoIssueCredential());
    }

    @Test
    @DisplayName("featureFlags 里的数值型布尔按非 0 处理")
    void numericBooleanFlagAccepted() {
        scene.setFeatureFlags("{\"auto_issue_credential\":1}");
        assertTrue(assembler.assemble(1L).getAutoIssueCredential());
    }

    @Test
    @DisplayName("刷新间隔配了非数字时按默认值")
    void invalidRefreshSecFallsBack() {
        scene.setFeatureFlags("{\"dynamic_refresh_sec\":\"abc\"}");
        assertEquals(30, assembler.assemble(1L).getDynamicRefreshSec());
    }

    // ===== featureFlags 优先级 =====

    @Test
    @DisplayName("场景级覆盖门户级")
    void sceneOverridesPortal() {
        portal.setFeatureFlags("{\"deposit\":100,\"period_booking\":true}");
        scene.setFeatureFlags("{\"deposit\":200}");
        Map<String, Object> flags = assembler.assemble(1L).getFeatureFlags();
        // 更具体的场景级应该赢；顺序反了会让全站默认覆盖单场景差异
        assertEquals(200, flags.get("deposit"));
        // 门户独有、场景没配的键要保留
        assertEquals(true, flags.get("period_booking"));
    }

    @Test
    @DisplayName("只配门户时取门户的值")
    void portalOnlyFlags() {
        portal.setFeatureFlags("{\"eval_enabled\":true}");
        assertEquals(true, assembler.assemble(1L).getFeatureFlags().get("eval_enabled"));
    }

    @Test
    @DisplayName("feature_flags 非法时按空处理")
    void illegalFlagsTolerated() {
        scene.setFeatureFlags("not-json");
        assertTrue(assembler.assemble(1L).getFeatureFlags().isEmpty());
    }

    @Test
    @DisplayName("feature_flags 非对象时按空处理")
    void nonObjectFlagsTolerated() {
        scene.setFeatureFlags("[1,2,3]");
        assertTrue(assembler.assemble(1L).getFeatureFlags().isEmpty());
    }

    @Test
    @DisplayName("布尔与数值开关转成标量而非 JsonNode")
    void flagsArePlainValues() {
        // 直接把 JsonNode 塞进 Map，序列化出去会变成
        // {"checkinMode":{"textValue":"qrcode"}} 这种前端读不懂的结构
        scene.setFeatureFlags("{\"eval_enabled\":true,\"deposit\":100}");
        Map<String, Object> flags = assembler.assemble(1L).getFeatureFlags();
        assertTrue(flags.get("eval_enabled") instanceof Boolean);
        assertTrue(flags.get("deposit") instanceof Number);
    }

    @Test
    @DisplayName("单次聚合对门户与场景各只查一次")
    void assembleQueriesPortalAndSceneOnce() {
        // featureFlags 会被凭证配置和最终输出各用一次。若 collectFeatureFlags
        // 接收服务而不是已查好的实体，一次聚合就会对这两张表各发两遍查询
        service.setPortalId(1L);
        service.setSceneId(1L);
        assembler.assemble(1L);
        assertEquals(1, portalRepository.selectByIdCount);
        assertEquals(1, sceneRepository.selectByIdCount);
    }

    @Test
    @DisplayName("凭证默认值与 featureFlags 覆盖在一次聚合内同时生效")
    void credentialFlagsAndDefaultsInSinglePass() {
        // 与上面的查询次数用例配套：去重查询后，两处读的是同一份 flags，
        // 不能出现「输出里的 featureFlags 有值而凭证配置没读到」的分裂
        scene.setFeatureFlags("{\"auto_issue_credential\":true}");
        ServiceRuntimeConfigVO config = assembler.assemble(1L);
        assertTrue(config.getAutoIssueCredential());
        assertEquals(true, config.getFeatureFlags().get("auto_issue_credential"));
    }

    // ===== SLA =====

    @Test
    @DisplayName("工单形态返回双时钟 SLA")
    void slaDualClockForWorkorder() {
        service.setBizForm("workorder");
        slaPolicy.setFirstResponseMin(30);
        slaPolicy.setResolveMin(480);
        slaPolicy.setPriority("P1");
        ServiceRuntimeConfigVO.Sla sla = assembler.assemble(1L).getSla();
        assertNotNull(sla);
        assertEquals("dual", sla.getClockType());
        assertEquals(30, sla.getFirstResponseMin());
        assertEquals(480, sla.getResolveMin());
        assertEquals("P1", sla.getPrio());
    }

    @Test
    @DisplayName("只配了解决时限时为单时钟")
    void slaSingleClock() {
        service.setBizForm("repair");
        slaPolicy.setFirstResponseMin(null);
        slaPolicy.setResolveMin(240);
        assertEquals("single", assembler.assemble(1L).getSla().getClockType());
    }

    @Test
    @DisplayName("两个时钟都为 0 时判为单时钟")
    void slaBothZeroIsSingle() {
        // 配了 0 表示不计时，不是双时钟；按 dual 报出去会让前端显示一个不动的倒计时
        service.setBizForm("onsite");
        slaPolicy.setFirstResponseMin(0);
        slaPolicy.setResolveMin(0);
        assertEquals("single", assembler.assemble(1L).getSla().getClockType());
    }

    @Test
    @DisplayName("预约与报名形态不返回 SLA")
    void slaAbsentForBookingAndSignup() {
        slaPolicy.setFirstResponseMin(30);
        slaPolicy.setResolveMin(480);
        service.setBizForm("booking");
        // 预约没有「受理后多久必须响应」的业务压力，
        // 硬塞一份默认 SLA 只会让前端多显示一个无意义的倒计时
        assertNull(assembler.assemble(1L).getSla());
        service.setBizForm("signup");
        assertNull(assembler.assemble(1L).getSla());
    }

    @Test
    @DisplayName("没配 SLA 策略时该字段为 null")
    void slaNullWhenNoPolicy() {
        service.setBizForm("workorder");
        slaPolicy = null;
        assertNull(assembler.assemble(1L).getSla());
    }

    // ===== 其他 =====

    @Test
    @DisplayName("serviceId 以字符串返回")
    void serviceIdAsString() {
        // 雪花 ID 超出 JS Number 安全整数范围，用 Long 会被前端静默截断末位变 0
        assertEquals("1", assembler.assemble(1L).getServiceId());
    }

    @Test
    @DisplayName("服务不存在时返回 null")
    void assembleNullWhenServiceMissing() {
        assertNull(assembler.assemble(999L));
    }

    @Test
    @DisplayName("portalKey 从门户取")
    void portalKeyResolved() {
        assertEquals("default", assembler.assemble(1L).getPortalKey());
    }

    @Test
    @DisplayName("未关联门户时 portalKey 为 null")
    void portalKeyNullWhenNoPortal() {
        service.setPortalId(null);
        assertNull(assembler.assemble(1L).getPortalKey());
    }

    // ===== 数据 =====

    private FeRsvService baseService() {
        FeRsvService s = new FeRsvService();
        s.setId(1L);
        s.setSceneId(10L);
        s.setPortalId(100L);
        s.setCode("VISITOR");
        s.setName("访客预约");
        s.setBizForm("booking");
        s.setServiceType("person");
        s.setSlotModel("fixed_session");
        s.setStatus("published");
        s.setDelFlag("0");
        s.setNeedAccept("1");
        s.setNeedDispatch("1");
        s.setNeedProviderConfirm("1");
        s.setNeedApplicantConfirm("0");
        s.setNeedServiceForm("0");
        s.setNeedStart("1");
        s.setNeedFinish("1");
        s.setNeedResultConfirm("1");
        s.setNeedReview("1");
        s.setNeedApproval("0");
        s.setHostCanModify("1");
        s.setPayAmount(BigDecimal.ZERO);
        s.setCredentialType("service_voucher");
        return s;
    }

    private FeRsvFormDef formDef(Long id, String formType, String content) {
        FeRsvFormDef def = new FeRsvFormDef();
        def.setId(id);
        def.setServiceId(1L);
        def.setFormType(formType);
        def.setFormContent(content);
        def.setStatus("0");
        def.setDelFlag("0");
        return def;
    }

    // ===== 替身 =====

    private class StubServiceRepository implements FeRsvServiceRepository {
        @Override
        public FeRsvService selectById(Long id) {
            return "1".equals(String.valueOf(id)) ? service : null;
        }

        @Override
        public FeRsvService selectByCode(String code) {
            return null;
        }

        @Override
        public List<FeRsvService> listPublishedByScene(Long sceneId) {
            return List.of(service);
        }

        @Override
        public List<FeRsvService> listByScene(Long sceneId) {
            return List.of(service);
        }

        @Override
        public List<FeRsvService> listPublished(Long sceneId, String bizForm, String keyword) {
            return List.of(service);
        }

        @Override
        public List<FeRsvService> listByParentId(Long parentId) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listByCategoryPrefix(String categoryPath) {
            return List.of();
        }

        @Override
        public boolean existsChild(Long parentId) {
            return false;
        }

        @Override
        public PageResult<FeRsvService> selectPage(int pageNum, int pageSize, Long sceneId, String bizForm,
                                              String status, String keyword) {
            return PageResult.of(List.of(service), 1, pageNum, pageSize);
        }

        @Override
        public int insert(FeRsvService service) {
            return 1;
        }

        @Override
        public int update(FeRsvService service) {
            return 1;
        }

        @Override
        public int bumpVersion(Long id, Integer version) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public boolean existsByCode(String code, Long excludeId) {
            return false;
        }
    }

    private class StubRuleRepository implements FeRsvServiceRuleRepository {
        private final FeRsvServiceRule fixed;

        StubRuleRepository() {
            this(rule);
        }

        StubRuleRepository(FeRsvServiceRule fixed) {
            this.fixed = fixed;
        }

        @Override
        public List<FeRsvServiceRule> listByServiceId(Long serviceId) {
            return fixed == null ? List.of() : List.of(fixed);
        }

        @Override
        public List<FeRsvServiceRule> listByResourceId(Long serviceId, Long resourceId) {
            return List.of();
        }

        @Override
        public FeRsvServiceRule resolveEffective(Long serviceId, Long resourceId) {
            return fixed;
        }

        @Override
        public FeRsvServiceRule selectById(Long id) {
            return fixed;
        }

        @Override
        public int insert(FeRsvServiceRule rule) {
            return 1;
        }

        @Override
        public int update(FeRsvServiceRule rule) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public boolean existsByServiceId(Long serviceId) {
            return fixed != null;
        }
    }

    private class StubFormDefRepository implements FeRsvFormDefRepository {
        @Override
        public FeRsvFormDef selectByServiceAndType(Long serviceId, String formType) {
            return formDefs.get(formType);
        }

        @Override
        public List<FeRsvFormDef> listByServiceId(Long serviceId) {
            return new ArrayList<>(formDefs.values());
        }

        @Override
        public FeRsvFormDef selectVersion(Long serviceId, String formType, Integer version) {
            return formDefs.get(formType);
        }

        @Override
        public FeRsvFormDef selectById(Long id) {
            return null;
        }

        @Override
        public int insert(FeRsvFormDef formDef) {
            return 1;
        }

        @Override
        public int update(FeRsvFormDef formDef) {
            return 1;
        }

        @Override
        public int maxVersion(Long serviceId, String formType) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        /** 本类用例只测聚合装配，分页检索不在覆盖面内，返回空页即可 */
        @Override
        public PageResult<FeRsvFormDef> selectPage(int pageNum, int pageSize, Long serviceId, String formType, String keyword) {
            return PageResult.empty(pageNum, pageSize);
        }
    }

    private class StubSceneRepository implements FeRsvSceneRepository {
        /** selectById 调用次数：用来钉住 assemble 不重复查同一张表 */
        private int selectByIdCount;

        @Override
        public FeRsvScene selectById(Long id) {
            selectByIdCount++;
            return scene;
        }

        @Override
        public List<FeRsvScene> listEnabled() {
            return List.of(scene);
        }

        @Override
        public List<FeRsvScene> listByParentId(Long parentId) {
            return List.of();
        }

        /** 本类用例只测聚合装配，分页检索不在覆盖面内，返回空页即可 */
        @Override
        public PageResult<FeRsvScene> selectPage(int pageNum, int pageSize, String keyword) {
            return PageResult.empty(pageNum, pageSize);
        }

        /** 本类用例不涉及场景写入 */
        @Override
        public Long insert(FeRsvScene scene) {
            return scene.getId();
        }

        /** 本类用例不涉及场景写入 */
        @Override
        public int update(FeRsvScene scene) {
            return 0;
        }

        /** 本类用例不涉及删除场景 */
        @Override
        public int deleteById(Long id) {
            return 0;
        }
    }

    private class StubPortalRepository implements FeRsvPortalRepository {
        /** selectById 调用次数：用来钉住 assemble 不重复查同一张表 */
        private int selectByIdCount;

        @Override
        public FeRsvPortal selectByPortalKey(String portalKey) {
            return portal;
        }

        @Override
        public FeRsvPortal selectById(Long id) {
            selectByIdCount++;
            portal.setPortalKey("default");
            return portal;
        }

        @Override
        public List<FeRsvPortal> listByBizForm(String bizForm) {
            return List.of(portal);
        }

        @Override
        public PageResult<FeRsvPortal> selectPage(int pageNum, int pageSize, String bizForm, String keyword) {
            return PageResult.of(List.of(portal), 1, pageNum, pageSize);
        }

        @Override
        public int insert(FeRsvPortal portal) {
            return 1;
        }

        @Override
        public int update(FeRsvPortal portal) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public boolean existsByPortalKey(String portalKey, Long excludePortalId) {
            return false;
        }

        @Override
        public boolean existsChild(Long parentId) {
            return false;
        }
    }

    private class StubSlaRepository implements FeRsvSlaPolicyRepository {
        @Override
        public FeRsvSlaPolicy resolveEffective(Long serviceId, String priority) {
            return slaPolicy;
        }

        @Override
        public FeRsvSlaPolicy selectById(Long id) {
            return slaPolicy;
        }

        @Override
        public List<FeRsvSlaPolicy> listByServiceId(Long serviceId) {
            return slaPolicy == null ? List.of() : List.of(slaPolicy);
        }

        @Override
        public PageResult<FeRsvSlaPolicy> selectPage(int pageNum, int pageSize, Long serviceId, String status, String keyword) {
            return PageResult.of(List.of(), 0, pageNum, pageSize);
        }

        @Override
        public Long insert(FeRsvSlaPolicy policy) {
            return 1L;
        }

        @Override
        public int update(FeRsvSlaPolicy policy) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public boolean existsByCode(String code, Long excludeId) {
            return false;
        }
    }
}

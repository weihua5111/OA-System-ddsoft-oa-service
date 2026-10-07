package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.api.vo.ServiceRuntimeConfigVO;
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
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 服务运行时配置聚合器。
 * 20261007-chenweihua：P2-27。<b>这是 A4 前端渲染的唯一数据来源</b>——
 * 前台所有页面只允许读这里判断「要不要显示审批节点」「要不要给评价入口」，
 * 严禁页面自己写 {@code if (bizForm === 'workorder')} 这类分支。
 * 一旦前端开始自己判断，五形态合一会立刻退化成五套代码。
 *
 * <p><b>三处命名口径差异必须在本类翻译，不能改枚举或改契约</b>：
 * <ol>
 *   <li>{@code slot_model} 库里是 {@code fixed_session/rolling/date_only}（{@code SlotModelEnum}），
 *       前端契约要 {@code session/interval/quota}；</li>
 *   <li>{@code service_type} 库里是 {@code person/asset/virtual}，与契约一致，无需翻译；</li>
 *   <li>{@code need_provider_confirm / need_applicant_confirm} 两列
 *       合成契约里的单个 {@code needDoubleConfirm}。</li>
 * </ol>
 * 改枚举去迁就前端会让存量数据全成非法值；改契约会让已冻结的 A4 取值落空。
 * 翻译点收在这一处，是唯一可控的位置。
 *
 * <p><b>三处配置表里没有对应列的字段</b>（{@code autoIssueCredential} /
 * {@code qrMode} / {@code dynamicRefreshSec}）给默认值并允许 featureFlags 覆盖：
 * 它们只在签发后的凭证实例上有意义，服务级配置表里刻意没建列。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceRuntimeConfigAssembler {

    private final FeRsvServiceRepository serviceRepository;
    private final FeRsvServiceRuleRepository ruleRepository;
    private final FeRsvFormDefRepository formDefRepository;
    private final FeRsvSceneRepository sceneRepository;
    private final FeRsvPortalRepository portalRepository;
    private final FeRsvSlaPolicyRepository slaPolicyRepository;
    private final ObjectMapper objectMapper;

    // ===== 库内枚举值 → 前端契约值 =====

    /** 库内时段模型 → 契约时段模型 */
    private static final String SLOT_FIXED_SESSION = "fixed_session";
    private static final String SLOT_ROLLING = "rolling";
    private static final String SLOT_DATE_ONLY = "date_only";

    private static final String SLOT_CONTRACT_SESSION = "session";
    private static final String SLOT_CONTRACT_INTERVAL = "interval";
    private static final String SLOT_CONTRACT_QUOTA = "quota";

    /** 库内 SLA 时钟模式 → 契约时钟模式 */
    private static final String SLA_CLOCK_DUAL = "dual";
    private static final String SLA_CLOCK_SINGLE = "single";

    // ===== 开关与凭证相关的 featureFlags 键名（DDL 注释点名的那些） =====
    private static final String FLAG_AUTO_ISSUE_CREDENTIAL = "auto_issue_credential";
    private static final String FLAG_QR_MODE = "qr_mode";
    private static final String FLAG_DYNAMIC_REFRESH_SEC = "dynamic_refresh_sec";

    /** 动态二维码默认刷新间隔，与前端兜底一致 */
    private static final int DEFAULT_DYNAMIC_REFRESH_SEC = 30;

    // ===== 改约规则的兜底值，与 DDL 的列默认值逐一对齐 =====
    private static final List<String> DEFAULT_RESCHEDULE_FIELDS = List.of("time", "resource");
    private static final int DEFAULT_RESCHEDULE_DEADLINE_MIN = 120;
    private static final int DEFAULT_RESCHEDULE_LIMIT = 1;

    // ===== 表单类型 =====
    private static final String FORM_TYPE_APPLY = "apply";
    private static final String FORM_TYPE_SERVICE = "service";
    private static final String FORM_TYPE_REVIEW = "review";

    /**
     * form-create rule 数组的目标类型。
     *
     * <p>用 TypeReference 而不是 {@code List.class}：后者是裸类型，
     * 转换结果整个降级成 unchecked，元素类型退化为Object，
     * 编译器无法校验、告警也会淹掉真正的类型问题。
     */
    private static final TypeReference<List<Object>> FORM_RULE_TYPE = new TypeReference<>() {
    };

    /**
     * 聚合服务运行时配置。
     *
     * @param serviceId 服务主键
     * @return 运行时配置；服务不存在或已删除返回 null
     */
    public ServiceRuntimeConfigVO assemble(Long serviceId) {
        FeRsvService service = serviceRepository.selectById(serviceId);
        if (service == null) {
            return null;
        }
        ServiceRuntimeConfigVO config = new ServiceRuntimeConfigVO();
        config.setServiceId(String.valueOf(service.getId()));
        config.setBizForm(service.getBizForm());
        // portalKey 与 featureFlags 都要读门户/场景，各查一次缓存下来复用，
        // 否则 assemble 会对同两个仓储各发两遍查询
        FeRsvPortal portal = service.getPortalId() == null ? null : portalRepository.selectById(service.getPortalId());
        FeRsvScene scene = service.getSceneId() == null ? null : sceneRepository.selectById(service.getSceneId());
        config.setPortalKey(portal == null ? null : portal.getPortalKey());

        fillSwitches(config, service);
        fillReschedule(config, service.getId());
        fillSlotAndResource(config, service);
        fillForms(config, service.getId());
        fillCredential(config, service, portal, scene);
        fillSla(config, service.getId(), service.getBizForm());
        config.setFeatureFlags(collectFeatureFlags(portal, scene));
        return config;
    }

    /**
     * 环节开关：九项 + 附加两项。
     *
     * <p><b>needDoubleConfirm 由两列合成</b>：库里把「服务方确认」与「申请人确认」分成两列，
     * 前端只需要知道「要不要二次确认」这一个开关。任一为 1 即需要——
     * 只让服务方确认而不让申请人确认，对访客预约这类场景等于没确认环节。
     */
    private void fillSwitches(ServiceRuntimeConfigVO config, FeRsvService service) {
        config.setNeedAccept(flag(service.getNeedAccept()));
        config.setNeedDispatch(flag(service.getNeedDispatch()));
        config.setNeedDoubleConfirm(flag(service.getNeedProviderConfirm()) || flag(service.getNeedApplicantConfirm()));
        config.setNeedServiceForm(flag(service.getNeedServiceForm()));
        config.setNeedStart(flag(service.getNeedStart()));
        config.setNeedFinish(flag(service.getNeedFinish()));
        config.setNeedResultConfirm(flag(service.getNeedResultConfirm()));
        config.setNeedReview(flag(service.getNeedReview()));
        // needPay 库里没有独立列：按「缴费金额大于 0 即需要缴费」推导，
        // 避免出现「配了金额但页面不给付款入口」或反之
        config.setNeedPay(service.getPayAmount() != null && service.getPayAmount().signum() > 0);
        config.setNeedApproval(flag(service.getNeedApproval()));
        config.setHostCanModify(flag(service.getHostCanModify()));
    }

    /**
     * 改约规则摘要。
     *
     * <p>取服务级规则：改约是用户可感知的行为，同一服务下不同资源给不同改约规则
     * 会让用户在同一页面看到时宽时窄，实际不可预期。
     * 真正的可改判定在后端，这里只给摘要供前端展示与前置校验。
     *
     * <p><b>三个字段各自兜底而不是整块走默认</b>：规则行存在但某个字段为 null 时
     * （历史数据、部分写入），逐字段兜底才能保住其余两个字段的正确值；
     * 整块判空又会把已经填好的值一起丢掉。
     * 兜底值取 DDL 的列默认值——allow_reschedule DEFAULT '1' /
     * reschedule_fields DEFAULT 'time,resource' / deadline DEFAULT 120 / limit DEFAULT 1。
     */
    private void fillReschedule(ServiceRuntimeConfigVO config, Long serviceId) {
        FeRsvServiceRule rule = ruleRepository.resolveEffective(serviceId, null);
        if (rule == null) {
            // 没配规则时给一套保守默认：允许改约但只能改时间、提前 2 小时、最多 1 次，
            // 与 DDL 的列默认值一致，避免前端因字段缺失而渲染出无意义的空表单
            applyRescheduleDefault(config);
            return;
        }
        // 开关列是 NOT NULL DEFAULT '0'/'1'，读到 null 说明是脏数据；
        // 这里按 DDL 默认的「允许」处理——宁可多给用户一个改约入口，
        // 真正能不能改一律由后端裁决，不靠这个字段拦截
        config.setAllowReschedule(rule.getAllowReschedule() == null || flag(rule.getAllowReschedule()));
        List<String> fields = splitFields(rule.getRescheduleFields());
        config.setRescheduleFields(fields.isEmpty() ? DEFAULT_RESCHEDULE_FIELDS : fields);
        config.setRescheduleDeadlineMin(rule.getRescheduleDeadlineMin() == null
                ? DEFAULT_RESCHEDULE_DEADLINE_MIN : rule.getRescheduleDeadlineMin());
        config.setRescheduleLimit(rule.getRescheduleLimit() == null
                ? DEFAULT_RESCHEDULE_LIMIT : rule.getRescheduleLimit());
    }

    private void applyRescheduleDefault(ServiceRuntimeConfigVO config) {
        config.setAllowReschedule(true);
        config.setRescheduleFields(DEFAULT_RESCHEDULE_FIELDS);
        config.setRescheduleDeadlineMin(DEFAULT_RESCHEDULE_DEADLINE_MIN);
        config.setRescheduleLimit(DEFAULT_RESCHEDULE_LIMIT);
    }

    /**
     * 资源与时段模型。
     */
    private void fillSlotAndResource(ServiceRuntimeConfigVO config, FeRsvService service) {
        config.setSlotMode(toContractSlotMode(service.getSlotModel()));
        // service_type 库值与契约一致（person/asset/virtual），无需翻译
        config.setResourceType(service.getServiceType());
    }

    /**
     * 表单定义：form-create rule 数组。
     *
     * <p>取服务当前版本（{@code selectByServiceAndType} 内部已按 version 取最新），
     * 不按 fe_rsv_service 上那三个 form_*_id 取——那两个 id 可能是历史版本，
     * 而订单里存的是下单时的完整快照，改版不该影响存量单。
     */
    private void fillForms(ServiceRuntimeConfigVO config, Long serviceId) {
        config.setApplyForm(readFormRule(serviceId, FORM_TYPE_APPLY));
        config.setServiceForm(readFormRule(serviceId, FORM_TYPE_SERVICE));
        config.setReviewForm(readFormRule(serviceId, FORM_TYPE_REVIEW));
    }

    /**
     * 凭证相关：类型、是否自动签发、二维码模式与刷新间隔。
     *
     * <p>后三项在配置表里没有列——它们是签发行为而非服务属性，
     * 所以给默认值（不自动签发 / 内联静态 / 30 秒）并允许 featureFlags 覆盖。
     */
    private void fillCredential(ServiceRuntimeConfigVO config, FeRsvService service,
                                FeRsvPortal portal, FeRsvScene scene) {
        config.setCredentialType(service.getCredentialType());
        Map<String, Object> flags = collectFeatureFlags(portal, scene);
        config.setAutoIssueCredential(boolFlag(flags.get(FLAG_AUTO_ISSUE_CREDENTIAL), false));
        config.setQrMode(strFlag(flags.get(FLAG_QR_MODE), "static_inline"));
        config.setDynamicRefreshSec(intFlag(flags.get(FLAG_DYNAMIC_REFRESH_SEC), DEFAULT_DYNAMIC_REFRESH_SEC));
    }

    /**
     * SLA：只有工单/报修/上门三类形态才有。
     *
     * <p>预约与报名不挂SLA——它们没有「受理后多久必须响应」的业务压力，
     * 硬塞一份默认 SLA 只会让前端多显示一个无意义的超时倒计时。
     *
     * <p>刻意<b>不</b>走 {@code SlaPolicyApplicationService#resolveByService}：
     * 那条路径是运行期算某个订单的截止时间，需要传入开始时刻；
     * 而这里要的是「这个服务配了什么 SLA」这一静态描述。
     * 两者混用会让配置页显示出某个具体时刻的截止时间，语义就错了。
     */
    private void fillSla(ServiceRuntimeConfigVO config, Long serviceId, String bizForm) {
        if (!isSlaBizForm(bizForm)) {
            return;
        }
        FeRsvSlaPolicy policy = slaPolicyRepository.resolveEffective(serviceId, null);
        if (policy == null) {
            return;
        }
        ServiceRuntimeConfigVO.Sla sla = new ServiceRuntimeConfigVO.Sla();
        sla.setClockType(hasBothClock(policy) ? SLA_CLOCK_DUAL : SLA_CLOCK_SINGLE);
        sla.setFirstResponseMin(policy.getFirstResponseMin());
        sla.setResolveMin(policy.getResolveMin());
        sla.setPrio(policy.getPriority());
        config.setSla(sla);
    }

    /**
     * 收集场景级与门户级的 featureFlags。
     *
     * <p><b>合并而非只取一层</b>：门户级是全站默认（换一个门户改一次），
     * 场景级是这一类服务的差异。场景优先——更具体的配置应该赢。
     * 用 {@code putAll} 让后写入的场景值覆盖门户值，顺序不能反。
     *
     * <p>入参是已查好的门户与场景实体而不是服务：一次 assemble 里
     * featureFlags 会被凭证配置和最终输出各用一次，接收服务就得重查一遍仓储。
     */
    private Map<String, Object> collectFeatureFlags(FeRsvPortal portal, FeRsvScene scene) {
        Map<String, Object> flags = new HashMap<>();
        if (portal != null) {
            flags.putAll(readJsonObject(portal.getFeatureFlags(), "门户", portal.getId()));
        }
        if (scene != null) {
            // 后写入即覆盖：场景级比门户级更具体
            flags.putAll(readJsonObject(scene.getFeatureFlags(), "场景", scene.getId()));
        }
        return flags;
    }

    /**
     * 读表单的 form-create rule 数组。
     *
     * <p>返回 {@code List<Object>}：表单字段随业务演进，
     * 定义死类型等于给自己埋改不动的债。解析失败返回空列表——
     * 表单坏了不该让整个服务页打不开，用户仍应能看服务信息。
     */
    private List<Object> readFormRule(Long serviceId, String formType) {
        FeRsvFormDef formDef = formDefRepository.selectByServiceAndType(serviceId, formType);
        if (formDef == null || formDef.getFormContent() == null || formDef.getFormContent().isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(formDef.getFormContent());
            if (!node.isArray()) {
                // 存量数据可能存成 {"rule":[...]} 的包装形式，兼容一下
                JsonNode rule = node.get("rule");
                if (rule == null || !rule.isArray()) {
                    return null;
                }
                return objectMapper.convertValue(rule, FORM_RULE_TYPE);
            }
            return objectMapper.convertValue(node, FORM_RULE_TYPE);
        } catch (Exception ex) {
            log.warn("表单定义解析失败，该表单按空处理 formId={} formType={}", formDef.getId(), formType);
            return null;
        }
    }

    /**
     * 库内时段模型 → 契约时段模型。
     *
     * <p>未知值退化成 quota（只计总量）：这是三种模式里限制最强的一种，
     * 配错时宁可少卖也不要把同一份库存卖超——时段库存是防超卖的最后一道闸。
     */
    private String toContractSlotMode(String slotModel) {
        if (SLOT_FIXED_SESSION.equals(slotModel)) {
            return SLOT_CONTRACT_SESSION;
        }
        if (SLOT_ROLLING.equals(slotModel)) {
            return SLOT_CONTRACT_INTERVAL;
        }
        if (SLOT_DATE_ONLY.equals(slotModel)) {
            return SLOT_CONTRACT_QUOTA;
        }
        return SLOT_CONTRACT_QUOTA;
    }

    private boolean isSlaBizForm(String bizForm) {
        return "workorder".equals(bizForm) || "repair".equals(bizForm) || "onsite".equals(bizForm);
    }

    private boolean hasBothClock(FeRsvSlaPolicy policy) {
        return policy.getFirstResponseMin() != null && policy.getFirstResponseMin() > 0
                && policy.getResolveMin() != null && policy.getResolveMin() > 0;
    }

    /**
     * 拆改约字段列表。
     *
     * <p>去重保序：配置里写成 {@code time,time,resource} 时前端拿到重复项，
     * 渲染出的勾选框会出现两个「时间」而用户不知该选哪个。
     * 非法字段名不拦（契约里是开放字符串），但空串要滤掉。
     */
    private List<String> splitFields(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        Set<String> fields = new LinkedHashSet<>();
        for (String item : Arrays.asList(raw.split(","))) {
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) {
                fields.add(trimmed);
            }
        }
        return new ArrayList<>(fields);
    }

    private Map<String, Object> readJsonObject(String json, String ownerType, Long ownerId) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            if (!node.isObject()) {
                return Map.of();
            }
            Map<String, Object> result = new HashMap<>();
            // properties() 而非已弃用的 fields()：后者在新版 Jackson 标记为过时。
            // 返回的是 Set<Entry>，forEach 接的是单参数 Consumer，不是 BiConsumer
            node.properties().forEach(entry -> result.put(entry.getKey(), toPlainValue(entry.getValue())));
            return result;
        } catch (Exception ex) {
            log.warn("{}级 feature_flags 解析失败，按空处理 id={} json={}", ownerType, ownerId, json);
            return Map.of();
        }
    }

    /**
     * JsonNode → 普通 Java 值。
     *
     * <p>必须转成Boolean/String/Integer 等标量再返回：
     * 直接把 {@code JsonNode} 塞进 Map，序列化出去会变成
     * {@code {"checkinMode":{"textValue":"qrcode"}}} 这种前端读不懂的结构。
     */
    private Object toPlainValue(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        if (node.isNumber()) {
            return node.numberValue();
        }
        if (node.isTextual()) {
            return node.asText();
        }
        return node.toString();
    }

    private boolean boolFlag(Object value, boolean defaultValue) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof String s) {
            return "true".equalsIgnoreCase(s) || "1".equals(s);
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        return defaultValue;
    }

    private String strFlag(Object value, String defaultValue) {
        return value == null ? defaultValue : String.valueOf(value);
    }

    private Integer intFlag(Object value, int defaultValue) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ex) {
                log.warn("feature_flags 里的数值配置不是合法整数，按默认值处理 value={}", s);
            }
        }
        return defaultValue;
    }

    /**
     * char(1) 开关转boolean。
     *
     * <p>空值按 false：列都有 NOT NULL DEFAULT '0'，读到空说明是脏数据，
     * 按 true 处理会让一个没配过的服务凭空多出审批节点。
     */
    private boolean flag(String value) {
        return "1".equals(value);
    }
}

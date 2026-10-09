package org.flowengine.reservation.infrastructure.gateway;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvDispatchRule;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.enums.BizFormEnum;
import org.flowengine.reservation.domain.enums.DataScopeEnum;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.repository.FeRsvDispatchRuleRepository;
import org.flowengine.reservation.domain.repository.FeRsvPortalRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.flowengine.reservation.domain.valueobject.DispatchRuleProfile;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.flowengine.reservation.domain.valueobject.ServiceFlowConfig;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 服务配置端口的默认实现。
 * 20261007-chenweihua：运行域要跑起来必须能读到服务的九项开关与规则，
 * 而配置域（P2）尚未提供运行域视角的端口，故在此装配。
 *
 * <p><b>为什么不直读 Mapper</b>：本实现只注入配置域的<b>仓储接口</b>
 * （FeRsvServiceRepository / FeRsvServiceRuleRepository / FeRsvDispatchRuleRepository），
 * 不碰它们的表结构。这样配置域改表只改它自己的实现，运行域一行不动。
 *
 * <p>实现仅此一份，直接注册为单例（全局懒加载下该条件注解在普通组件上评估不可靠，曾致 Bean 静默丢失）。
 *
 * <p><b>规则缺失时的取值口径</b>：服务级规则表为空（未配置规则）时用宽松默认，
 * 宁可让用户能约上，也不要因为缺配置把所有人挡在门外——后者属于系统故障，
 * 前者最多是运营没配好。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefaultServiceConfigGateway implements ServiceConfigGateway {

    private final FeRsvServiceRepository serviceRepository;
    private final FeRsvServiceRuleRepository serviceRuleRepository;
    private final FeRsvDispatchRuleRepository dispatchRuleRepository;
    /**
     * 20261009-audit：新增依赖，用于读门户 default_config 里的单号前缀。
     * 原先前缀硬取形态默认值，运营在门户后台改noPrefix 不生效。
     */
    private final FeRsvPortalRepository portalRepository;
    private final ObjectMapper objectMapper;

    /** 未配置单号前缀时的兜底，与形态无关，保证单号永远有前缀可读 */
    private static final String DEFAULT_ORDER_NO_PREFIX = "RSV";

    private static final int DEFAULT_BOOK_WINDOW_DAYS = 30;
    private static final int DEFAULT_CANCEL_BEFORE_MINUTES = 60;
    private static final int DEFAULT_RESCHEDULE_DEADLINE_MIN = 120;
    private static final int DEFAULT_RESCHEDULE_LIMIT = 1;
    private static final int DEFAULT_CHECKIN_BEFORE_MIN = 30;
    private static final int DEFAULT_CHECKIN_AFTER_MIN = 15;
    private static final int DEFAULT_WAITLIST_CONFIRM_MIN = 15;

    @Override
    public ServiceBookingProfile load(Long serviceId) {
        if (serviceId == null) {
            return null;
        }
        FeRsvService service = serviceRepository.selectById(serviceId);
        if (service == null) {
            // 返回 null 而不是兜底档案：服务不存在时下单必须失败，
            // 用兜底档案会让一张「服务已删除」的单凭空建出来
            log.warn("服务 {} 不存在或已删除，无法构建可约档案", serviceId);
            return null;
        }
        FeRsvServiceRule rule = serviceRuleRepository.resolveEffective(serviceId, null);
        BizFormEnum bizForm = BizFormEnum.ofCode(service.getBizForm());
        return ServiceBookingProfile.builder()
            .serviceId(service.getId())
            .serviceName(service.getName())
            .bizForm(bizForm)
            .portalId(service.getPortalId())
            .sceneId(service.getSceneId())
            .serviceType(StringUtils.isNotBlank(service.getServiceType())
                ? service.getServiceType() : "person")
            .dataScope(DataScopeEnum.ofCode(service.getDataScope()))
            .dispatchMode(StringUtils.isNotBlank(service.getDispatchMode())
                ? service.getDispatchMode() : "none")
            .orderNoPrefix(resolveOrderNoPrefix(service, bizForm))
            .flowConfig(buildFlowConfig(service))
            .leadTimeMin(intOf(rule == null ? null : rule.getLeadTimeMin(), 0))
            .bookWindowDays(intOf(rule == null ? null : rule.getBookWindowDays(),
                DEFAULT_BOOK_WINDOW_DAYS))
            .quantityMax(intOf(rule == null ? null : rule.getQuantityMax(), 1))
            .maxPerUserDay(intOf(rule == null ? null : rule.getMaxPerUserDay(), 0))
            .maxPerUserWeek(intOf(rule == null ? null : rule.getMaxPerUserWeek(), 0))
            .maxPendingPerUser(intOf(rule == null ? null : rule.getMaxPendingPerUser(), 0))
            .cancelBeforeMinutes(intOf(rule == null ? null : rule.getCancelBeforeMinutes(),
                DEFAULT_CANCEL_BEFORE_MINUTES))
            .allowReschedule(isOn(rule == null ? null : rule.getAllowReschedule(), true))
            .rescheduleFields(splitCsv(rule == null ? null : rule.getRescheduleFields(),
                List.of("time", "resource")))
            .rescheduleDeadlineMin(intOf(rule == null ? null : rule.getRescheduleDeadlineMin(),
                DEFAULT_RESCHEDULE_DEADLINE_MIN))
            .rescheduleLimit(intOf(rule == null ? null : rule.getRescheduleLimit(),
                DEFAULT_RESCHEDULE_LIMIT))
            .checkinEnabled(isOn(rule == null ? null : rule.getCheckinEnabled(), true))
            .checkinMode(StringUtils.isNotBlank(rule == null ? null : rule.getCheckinMode())
                ? rule.getCheckinMode() : "qrcode")
            .checkinBeforeMin(intOf(rule == null ? null : rule.getCheckinBeforeMin(),
                DEFAULT_CHECKIN_BEFORE_MIN))
            .checkinAfterMin(intOf(rule == null ? null : rule.getCheckinAfterMin(),
                DEFAULT_CHECKIN_AFTER_MIN))
            .noshowLimit(intOf(rule == null ? null : rule.getNoshowLimit(), 3))
            .noshowPeriodDays(intOf(rule == null ? null : rule.getNoshowPeriodDays(), 90))
            .blacklistDays(intOf(rule == null ? null : rule.getBlacklistDays(), 180))
            .blacklistEnabled(isOn(rule == null ? null : rule.getIsBlacklistEnabled(), true))
            .passedPolicy(StringUtils.isNotBlank(rule == null ? null : rule.getPassedPolicy())
                ? rule.getPassedPolicy() : "requeue")
            .waitlistEnabled(isOn(rule == null ? null : rule.getWaitlistEnabled(), true))
            .waitlistConfirmMin(intOf(rule == null ? null : rule.getWaitlistConfirmMin(),
                DEFAULT_WAITLIST_CONFIRM_MIN))
            .needApproval("1".equals(service.getNeedApproval()))
            .needPay(service.getPayAmount() != null
                && service.getPayAmount().signum() > 0)
            .payAmount(service.getPayAmount() == null
                ? java.math.BigDecimal.ZERO : service.getPayAmount())
            .credentialType(StringUtils.isNotBlank(service.getCredentialType())
                ? service.getCredentialType() : "service_voucher")
            // 是否自动签发凭证取决于服务是否配了凭证类型且已开启双确认之后的环节，
            // 这里按「配了凭证类型即签发」处理，运行域在 confirmed 时再判一次开关
            .autoIssueCredential(StringUtils.isNotBlank(service.getCredentialType()))
            .hostCanModify("1".equals(service.getHostCanModify()))
            .build();
    }

    @Override
    public DispatchRuleProfile loadDispatchRule(Long serviceId) {
        if (serviceId == null) {
            return DispatchRuleProfile.none();
        }
        List<FeRsvDispatchRule> rules = dispatchRuleRepository.listEnabledByServiceId(serviceId);
        if (rules == null || rules.isEmpty()) {
            return DispatchRuleProfile.none();
        }
        // 一个服务可能配了多条规则，取第一条启用中的作为生效规则：
        // 规则链的编排（哪条优先）应由配置域的规则优先级决定，
        // 运行域不猜顺序，只认配置域给出的顺序
        FeRsvDispatchRule rule = rules.get(0);
        return DispatchRuleProfile.builder()
            .mode(StringUtils.isNotBlank(rule.getMode()) ? rule.getMode() : "manual")
            .strategy(StringUtils.isNotBlank(rule.getStrategy()) ? rule.getStrategy() : "round_robin")
            .matchTags(splitJsonArray(rule.getMatchTags()))
            .fixedResourceId(rule.getFixedResourceId())
            .maxDailyPerResource(intOf(rule.getMaxDailyPerResource(), 0))
            .timeoutMin(intOf(rule.getTimeoutMin(), 30))
            .deferTimes(intOf(rule.getDeferTimes(), 2))
            .claimPoolEnabled("1".equals(rule.getClaimPoolEnabled()))
            .claimQualifyRule(StringUtils.isNotBlank(rule.getClaimQualifyRule())
                ? rule.getClaimQualifyRule() : "service")
            .claimMinutes(intOf(rule.getClaimMinutes(), 5))
            .claimMaxPerPerson(intOf(rule.getClaimMaxPerPerson(), 0))
            .fallbackMode(StringUtils.isNotBlank(rule.getFallbackMode())
                ? rule.getFallbackMode() : "to_manual")
            .cursorValue(rule.getCursorValue())
            .build();
    }

    /**
     * 解析单号前缀：门户 default_config 优先，其次形态默认，最后常量兜底。
     *
     * <p>20261009-audit：原先这里只有形态默认一档，{@code fe_rsv_portal.default_config}
     * 里的 {@code noPrefix} 从来没被读过——运营在门户后台把前缀改掉不生效，
     * 而 {@code BizFormEnum} 与 {@code ServiceBookingProfile} 的注释都写着
     * 「二者取其一，门户优先」。注释承诺了口径，代码没兑现。
     *
     * <p>解析失败（JSON 损坏、键不存在、门户查不到）一律回落到形态默认而不是抛异常：
     * 配置数据坏掉时让单号少个自定义前缀仍然可用，好过整个下单 500。
     * 任何一层都不能返回空串——单号失去前缀后既不可读也无法按前缀排查。
     *
     * @param service 服务实体，用于取所属门户
     * @param bizForm 业务形态，可空（服务未配形态时）
     * @return 永不返回 null 或空串的单号前缀
     */
    private String resolveOrderNoPrefix(FeRsvService service, BizFormEnum bizForm) {
        String fromPortal = readPortalOrderNoPrefix(service.getPortalId());
        if (StringUtils.isNotBlank(fromPortal)) {
            return fromPortal;
        }
        return bizForm == null ? DEFAULT_ORDER_NO_PREFIX : bizForm.getOrderNoPrefix();
    }

    /** 读门户 default_config.noPrefix；任何异常路径都返回 null 交调用方回落 */
    private String readPortalOrderNoPrefix(Long portalId) {
        if (portalId == null) {
            return null;
        }
        FeRsvPortal portal = portalRepository.selectById(portalId);
        if (portal == null || StringUtils.isBlank(portal.getDefaultConfig())) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(portal.getDefaultConfig());
            JsonNode prefix = node.get("noPrefix");
            return prefix == null || prefix.isNull() ? null : prefix.asText();
        } catch (Exception e) {
            log.warn("门户 {} 的 default_config 解析失败，单号前缀回落到形态默认", portalId);
            return null;
        }
    }

    /**
     * 由服务行装配九项环节开关。
     * 20261007-chenweihua：用 {@code ServiceFlowConfig.of} 而不是直接 new，
     * 是为了让「'1' 才算开、null 与脏值都算关」这条口径只有一处实现。
     */
    private ServiceFlowConfig buildFlowConfig(FeRsvService service) {
        return ServiceFlowConfig.of(service.getNeedAccept(), service.getNeedDispatch(),
            service.getNeedProviderConfirm(), service.getNeedApplicantConfirm(),
            service.getNeedServiceForm(), service.getNeedStart(), service.getNeedFinish(),
            service.getNeedResultConfirm(), service.getNeedReview());
    }

    private static int intOf(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    /** char(1) 开关：仅 '1' 为开，null 与脏值按默认值处理 */
    private static boolean isOn(String flag, boolean defaultValue) {
        if (flag == null) {
            return defaultValue;
        }
        return "1".equals(flag);
    }

    private static List<String> splitCsv(String csv, List<String> defaultValue) {
        if (StringUtils.isBlank(csv)) {
            return defaultValue;
        }
        List<String> result = new ArrayList<>();
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result.isEmpty() ? defaultValue : result;
    }

    /**
     * 解析 jsonb 数组字符串为标签列表。
     * 20261007-chenweihua：这里用最朴素的分隔而不是引 Jackson：
     * 标签值是运营手填的短字符串，不含转义引号，为它引入一次完整反序列化
     * 会让每次派单都付一次对象树构建的代价，且异常路径还得处理。
     */
    private static List<String> splitJsonArray(String json) {
        if (StringUtils.isBlank(json)) {
            return List.of();
        }
        String body = json.trim();
        if (body.startsWith("[")) {
            body = body.substring(1);
        }
        if (body.endsWith("]")) {
            body = body.substring(0, body.length() - 1);
        }
        if (body.isBlank()) {
            return List.of();
        }
        return Arrays.stream(body.split(","))
            .map(s -> s.replace("\"", "").trim())
            .filter(s -> !s.isEmpty())
            .toList();
    }
}

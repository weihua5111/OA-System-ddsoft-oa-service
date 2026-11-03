package org.flowengine.crm.application.service;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.api.vo.CrmBlessingConfigVO;
import org.flowengine.crm.api.vo.CrmBlessingCustomerFilterVO;
import org.flowengine.crm.application.cmd.BlessingConfigCmd;
import org.flowengine.crm.domain.entity.FeCrmBlessingConfig;
import org.flowengine.crm.domain.enums.BlessingContactModeEnum;
import org.flowengine.crm.domain.enums.BlessingKindEnum;
import org.flowengine.crm.domain.enums.BlessingScopeTypeEnum;
import org.flowengine.crm.domain.repository.FeCrmBlessingConfigRepository;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 自动祝福功能设置应用服务（BP-07）。
 *
 * <p>20261102-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>一档一条</b>：生日一条、节假日一条（库上有 config_kind 的部分唯一索引）。
 * 保存按档位 upsert —— 页面上只有「保存」一个动作，没有「新增」，
 * 所以传不传 id 都得落到同一条记录上；传一个与档位不匹配的 id 反而会写串行。
 *
 * <p><b>短信内容 65 字上限在服务端兜</b>：原型写死了这条限制，
 * 但前端字数计数只是提示 —— 只靠前端限制，改个请求就能塞超长内容进去。
 */
@Slf4j
/**
 * 20261102-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmBlessingConfigApplicationService")
@RequiredArgsConstructor
public class BlessingConfigApplicationService {

    private final FeCrmBlessingConfigRepository configRepository;

    /** 逻辑删除标记：0 有效 */
    private static final String NOT_DELETED = "0";

    /** 原型写死的短信内容字数上限 */
    private static final int SMS_MAX_LENGTH = 65;

    /** 发送时间格式：HH:mm */
    private static final Pattern SEND_TIME_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    /** 发送时间的最早小时（原型下拉从 09:00 起） */
    private static final int SEND_TIME_BEGIN_HOUR = 9;

    /** 发送时间的最晚小时（原型下拉到 23:00 止） */
    private static final int SEND_TIME_END_HOUR = 23;

    /** 客户属性筛选条件的六个键 */
    private static final String FILTER_KEY_CUSTOMER_STATUS = "customerStatus";
    private static final String FILTER_KEY_CUSTOMER_TYPE = "customerType";
    private static final String FILTER_KEY_CUSTOMER_LEVEL = "customerLevel";
    private static final String FILTER_KEY_CUSTOMER_SOURCE = "customerSource";
    private static final String FILTER_KEY_CUSTOMER_SCALE = "customerScale";
    private static final String FILTER_KEY_CUSTOMER_FOCUS = "customerFocus";

    /**
     * 取某一档的配置。
     *
     * <p>20261102-chenweihua：还没保存过时**返回一份默认配置**而不是报错 ——
     * 页面的表单要有初值才能打开，「没保存过」是正常状态，不是异常。
     */
    public CrmBlessingConfigVO get(String configKind) {
        BlessingKindEnum kind = requireKind(configKind);
        FeCrmBlessingConfig entity = configRepository.selectByKind(kind.getCode());
        if (entity == null) {
            return defaultConfig(kind);
        }
        return toVo(entity);
    }

    /**
     * 保存某一档的配置（按档位 upsert）。
     *
     * @param cmd 表单内容
     * @return 配置 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(BlessingConfigCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("自动祝福配置不能为空");
        }
        BlessingKindEnum kind = requireKind(cmd.getConfigKind());
        validate(cmd);
        FeCrmBlessingConfig existing = configRepository.selectByKind(kind.getCode());
        FeCrmBlessingConfig entity = new FeCrmBlessingConfig();
        entity.setId(existing == null ? null : existing.getId());
        entity.setConfigKind(kind.getCode());
        entity.setScopeType(normalizeScopeType(cmd.getScopeType()));
        entity.setCustomerFilters(toFiltersJson(cmd.getCustomerFilters()));
        entity.setContactMode(normalizeContactMode(cmd.getContactMode()));
        entity.setSmsEnabled(CrmFlagSupport.toFlag(Boolean.TRUE.equals(cmd.getSmsEnabled()), CrmFlagSupport.FLAG_OFF));
        entity.setSmsContent(cmd.getSmsContent());
        entity.setEmailEnabled(CrmFlagSupport.toFlag(Boolean.TRUE.equals(cmd.getEmailEnabled()), CrmFlagSupport.FLAG_OFF));
        entity.setSenderEmail(cmd.getSenderEmail());
        entity.setEmailTitle(cmd.getEmailTitle());
        entity.setEmailContent(cmd.getEmailContent());
        entity.setSendTime(cmd.getSendTime());
        entity.setEnabled(CrmFlagSupport.toFlag(Boolean.TRUE.equals(cmd.getEnabled()), CrmFlagSupport.FLAG_OFF));
        if (existing == null) {
            entity.setCreateBy(currentUserId());
            entity.setDelFlag(NOT_DELETED);
            entity.setVersion(0);
            configRepository.insert(entity);
        } else {
            entity.setUpdateBy(currentUserId());
            configRepository.update(entity);
        }
        return entity.getId();
    }

    /** 配置类型校验：必须是生日档或节假日档 */
    private BlessingKindEnum requireKind(String configKind) {
        if (StringUtils.isBlank(configKind)) {
            throw new ServiceException("自动祝福配置类型不能为空");
        }
        BlessingKindEnum kind = BlessingKindEnum.ofCode(configKind);
        if (kind == null) {
            throw new ServiceException("自动祝福配置类型取值非法：" + configKind);
        }
        return kind;
    }

    /** 客户范围取值校验：留空取「全部客户」 */
    private String normalizeScopeType(String scopeType) {
        if (StringUtils.isBlank(scopeType)) {
            return BlessingScopeTypeEnum.ALL.getCode();
        }
        BlessingScopeTypeEnum scope = BlessingScopeTypeEnum.ofCode(scopeType);
        if (scope == null) {
            throw new ServiceException("客户范围取值非法：" + scopeType);
        }
        return scope.getCode();
    }

    /** 联系人口径取值校验：留空取「首要联系人」 */
    private String normalizeContactMode(String contactMode) {
        if (StringUtils.isBlank(contactMode)) {
            return BlessingContactModeEnum.PRIMARY.getCode();
        }
        BlessingContactModeEnum mode = BlessingContactModeEnum.ofCode(contactMode);
        if (mode == null) {
            throw new ServiceException("客户联系人口径取值非法：" + contactMode);
        }
        return mode.getCode();
    }

    /**
     * 必填与取值校验。
     *
     * <p>20261102-chenweihua：开关打开时对应的内容必须齐 ——
     * 勾了「发送邮件祝福」却没填发件人，等于开着开关发不出去。
     */
    private void validate(BlessingConfigCmd cmd) {
        if (Boolean.TRUE.equals(cmd.getSmsEnabled())) {
            if (StringUtils.isBlank(cmd.getSmsContent())) {
                throw new ServiceException("短信内容不能为空");
            }
            int length = cmd.getSmsContent().trim().length();
            if (length > SMS_MAX_LENGTH) {
                throw new ServiceException("短信内容不能多于 " + SMS_MAX_LENGTH
                        + " 个字，当前已输入 " + length + " 个字");
            }
        }
        if (Boolean.TRUE.equals(cmd.getEmailEnabled())) {
            if (StringUtils.isBlank(cmd.getSenderEmail())) {
                throw new ServiceException("发件人邮箱不能为空");
            }
            if (StringUtils.isBlank(cmd.getEmailTitle())) {
                throw new ServiceException("邮件标题不能为空");
            }
            if (StringUtils.isBlank(cmd.getEmailContent())) {
                throw new ServiceException("邮件正文不能为空");
            }
        }
        if (StringUtils.isNotBlank(cmd.getSendTime())) {
            validateSendTime(cmd.getSendTime());
        }
    }

    /** 发送时间校验：HH:mm 格式，且落在原型给的 09:00 ~ 23:00 之间 */
    private void validateSendTime(String sendTime) {
        String value = sendTime.trim();
        if (!SEND_TIME_PATTERN.matcher(value).matches()) {
            throw new ServiceException("发送时间格式不正确：" + sendTime + "（应为 HH:mm）");
        }
        int hour = Integer.parseInt(value.substring(0, 2));
        if (hour < SEND_TIME_BEGIN_HOUR || hour > SEND_TIME_END_HOUR) {
            throw new ServiceException("发送时间只能在 " + SEND_TIME_BEGIN_HOUR + ":00 ~ "
                    + SEND_TIME_END_HOUR + ":59 之间，当前为 " + value);
        }
    }

    /**
     * 客户属性筛选条件 → 库里的 JSON 文本。
     *
     * <p>20261102-chenweihua：只保留六个已知键，空值不写 ——
     * 库里存着 {@code {"customerStatus":null}} 这种，页面上读出来还得再判一次 null。
     */
    private String toFiltersJson(Object customerFilters) {
        CrmBlessingCustomerFilterVO filter = parseFilters(customerFilters);
        Map<String, String> map = new LinkedHashMap<>();
        putIfNotBlank(map, FILTER_KEY_CUSTOMER_STATUS, filter.getCustomerStatus());
        putIfNotBlank(map, FILTER_KEY_CUSTOMER_TYPE, filter.getCustomerType());
        putIfNotBlank(map, FILTER_KEY_CUSTOMER_LEVEL, filter.getCustomerLevel());
        putIfNotBlank(map, FILTER_KEY_CUSTOMER_SOURCE, filter.getCustomerSource());
        putIfNotBlank(map, FILTER_KEY_CUSTOMER_SCALE, filter.getCustomerScale());
        putIfNotBlank(map, FILTER_KEY_CUSTOMER_FOCUS, filter.getCustomerFocus());
        return JSONUtil.toJsonStr(map);
    }

    /** 值非空才写入 */
    private void putIfNotBlank(Map<String, String> map, String key, String value) {
        if (StringUtils.isNotBlank(value)) {
            map.put(key, value.trim());
        }
    }

    /**
     * 前端提交的客户属性筛选条件 → 六字段对象。
     *
     * <p>20261102-chenweihua：前端可能提交对象，也可能提交 JSON 文本，两种都接。
     * 解析失败不报错 —— 筛选条件解析不出来就当成「不限」，
     * 但要把原因记进日志，否则页面上「筛选没生效」就成了一句没头没尾的话。
     */
    private CrmBlessingCustomerFilterVO parseFilters(Object customerFilters) {
        CrmBlessingCustomerFilterVO filter = new CrmBlessingCustomerFilterVO();
        if (customerFilters == null) {
            return filter;
        }
        JSONObject json;
        if (customerFilters instanceof JSONObject source) {
            json = source;
        } else if (customerFilters instanceof Map<?, ?> map) {
            json = new JSONObject(map);
        } else if (customerFilters instanceof String text) {
            if (StringUtils.isBlank(text)) {
                return filter;
            }
            try {
                json = JSONUtil.parseObj(text);
            } catch (Exception e) {
                log.warn("自动祝福客户属性筛选条件解析失败：{}", e.getMessage());
                return filter;
            }
        } else {
            log.warn("自动祝福客户属性筛选条件形态不支持：{}", customerFilters.getClass().getName());
            return filter;
        }
        filter.setCustomerStatus(json.getStr(FILTER_KEY_CUSTOMER_STATUS));
        filter.setCustomerType(json.getStr(FILTER_KEY_CUSTOMER_TYPE));
        filter.setCustomerLevel(json.getStr(FILTER_KEY_CUSTOMER_LEVEL));
        filter.setCustomerSource(json.getStr(FILTER_KEY_CUSTOMER_SOURCE));
        filter.setCustomerScale(json.getStr(FILTER_KEY_CUSTOMER_SCALE));
        filter.setCustomerFocus(json.getStr(FILTER_KEY_CUSTOMER_FOCUS));
        return filter;
    }

    /** 库里的 JSON 文本 → 六字段对象（解析不出来就当不限） */
    private CrmBlessingCustomerFilterVO filtersFromJson(String text) {
        CrmBlessingCustomerFilterVO filter = new CrmBlessingCustomerFilterVO();
        if (StringUtils.isBlank(text)) {
            return filter;
        }
        try {
            JSONObject json = JSONUtil.parseObj(text);
            filter.setCustomerStatus(json.getStr(FILTER_KEY_CUSTOMER_STATUS));
            filter.setCustomerType(json.getStr(FILTER_KEY_CUSTOMER_TYPE));
            filter.setCustomerLevel(json.getStr(FILTER_KEY_CUSTOMER_LEVEL));
            filter.setCustomerSource(json.getStr(FILTER_KEY_CUSTOMER_SOURCE));
            filter.setCustomerScale(json.getStr(FILTER_KEY_CUSTOMER_SCALE));
            filter.setCustomerFocus(json.getStr(FILTER_KEY_CUSTOMER_FOCUS));
        } catch (Exception e) {
            log.warn("自动祝福客户属性筛选条件读取失败：{}", e.getMessage());
        }
        return filter;
    }

    /** 领域实体 → VO */
    private CrmBlessingConfigVO toVo(FeCrmBlessingConfig entity) {
        CrmBlessingConfigVO vo = new CrmBlessingConfigVO();
        vo.setId(entity.getId());
        vo.setConfigKind(entity.getConfigKind());
        vo.setScopeType(entity.getScopeType());
        vo.setCustomerFilters(filtersFromJson(entity.getCustomerFilters()));
        vo.setContactMode(entity.getContactMode());
        vo.setSmsEnabled(CrmFlagSupport.isOn(entity.getSmsEnabled()));
        vo.setSmsContent(entity.getSmsContent());
        vo.setEmailEnabled(CrmFlagSupport.isOn(entity.getEmailEnabled()));
        vo.setSenderEmail(entity.getSenderEmail());
        vo.setEmailTitle(entity.getEmailTitle());
        vo.setEmailContent(entity.getEmailContent());
        vo.setSendTime(entity.getSendTime());
        vo.setEnabled(CrmFlagSupport.isOn(entity.getEnabled()));
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    /** 还没保存过时的默认配置（页面的表单初值） */
    private CrmBlessingConfigVO defaultConfig(BlessingKindEnum kind) {
        CrmBlessingConfigVO vo = new CrmBlessingConfigVO();
        vo.setConfigKind(kind.getCode());
        vo.setScopeType(BlessingScopeTypeEnum.ALL.getCode());
        vo.setContactMode(BlessingContactModeEnum.PRIMARY.getCode());
        vo.setCustomerFilters(new CrmBlessingCustomerFilterVO());
        vo.setSmsEnabled(false);
        vo.setEmailEnabled(false);
        vo.setEnabled(false);
        return vo;
    }

    /** 当前登录人 id，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}

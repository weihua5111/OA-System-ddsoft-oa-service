package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.common.JsonbObjectTextSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 自动祝福功能设置（BP-07）。
 *
 * <p>20261102-chenweihua：生日档与节假日档共用一张表，用 {@code configKind} 区分。
 * 原型两页的表单字段几乎完全相同（差异只有邮件标题文案与变量说明里的
 * {年龄} / {节日名}），拆两张表就得分叉两套 CRUD 与两套前端页面。
 *
 * <p><b>标志位按 char(1) 存、接口层出 boolean</b>（契约「标志位 JSON 一律 boolean」）：
 * sms_enabled / email_enabled / enabled 三列都是 '0' / '1'，
 * 换算集中在应用层的 CrmFlagSupport，不在各处各写一遍。
 *
 * <p><b>customer_filters 是 jsonb 文本</b>：客户属性的六个条件是「键 → 值」，
 * 加一个条件就要加一列，jsonb 才不用改表结构。
 * 出参用 {@link JsonbObjectTextSerializer} 还原成对象，前端按契约形状直接用。
 *
 * <p>本实体是纯 JavaBean，不带任何表映射注解（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmBlessingConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 配置类型：birthday 生日 / holiday 节假日 */
    private String configKind;

    /** 客户范围：all 全部客户 / specified 指定客户 */
    private String scopeType;

    /** 客户属性筛选条件（jsonb 文本，键：客户状态 / 类型 / 星级 / 来源 / 规模 / 关注状态） */
    @JsonSerialize(using = JsonbObjectTextSerializer.class)
    private String customerFilters;

    /** 联系人口径：primary 首要联系人 / all 全部联系人 */
    private String contactMode;

    /** 是否发送手机短信祝福：'1' 开 / '0' 关 */
    private String smsEnabled;

    /** 短信内容 */
    private String smsContent;

    /** 是否发送邮件祝福：'1' 开 / '0' 关 */
    private String emailEnabled;

    /** 发件人邮箱 */
    private String senderEmail;

    /** 邮件标题 */
    private String emailTitle;

    /** 邮件正文 */
    private String emailContent;

    /** 发送时间（HH:mm） */
    private String sendTime;

    /** 自动祝福总开关：'1' 启用 / '0' 停用 */
    private String enabled;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}

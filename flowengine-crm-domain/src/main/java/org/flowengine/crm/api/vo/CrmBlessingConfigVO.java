package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自动祝福功能设置（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《生日自动祝福功能设置》《节假日自动祝福功能设置》。
 *
 * <p>标志位一律出 boolean（契约「标志位 JSON 一律 boolean」）：
 * sms_enabled / email_enabled / enabled 三列在库里是 char(1) 的 '0' / '1'。
 */
@Data
@Schema(description = "自动祝福功能设置")
public class CrmBlessingConfigVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "配置类型：birthday 生日 / holiday 节假日")
    private String configKind;

    @Schema(description = "客户范围：all 全部客户 / specified 指定客户")
    private String scopeType;

    @Schema(description = "客户属性筛选条件（全部为 null 表示不限）")
    private CrmBlessingCustomerFilterVO customerFilters;

    @Schema(description = "联系人口径：primary 首要联系人 / all 全部联系人")
    private String contactMode;

    @Schema(description = "是否发送手机短信祝福")
    private Boolean smsEnabled;

    @Schema(description = "短信内容")
    private String smsContent;

    @Schema(description = "是否发送邮件祝福")
    private Boolean emailEnabled;

    @Schema(description = "发件人邮箱")
    private String senderEmail;

    @Schema(description = "邮件标题")
    private String emailTitle;

    @Schema(description = "邮件正文")
    private String emailContent;

    @Schema(description = "发送时间（HH:mm）")
    private String sendTime;

    @Schema(description = "自动祝福总开关")
    private Boolean enabled;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}

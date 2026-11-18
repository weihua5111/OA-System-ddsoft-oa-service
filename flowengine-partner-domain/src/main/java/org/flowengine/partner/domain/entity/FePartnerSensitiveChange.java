package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 伙伴敏感字段变更申请（契约 01 卷资源 sensitiveChange，表 fe_partner_sensitive_change）。
 * 20261116-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 * 双人复核 + 冷静期 + 通知旧联系人（防 BEC 诈骗）。
 *
 * <p>纯 POJO；对外字段以附录 A 的 sensitiveChange 条目为准
 * （id/partnerId/fieldType/oldValue/newValue/reason/submitter/submitTime/status/approver/
 * approveTime/dualConfirmed/notifyOldContact/coolingHours/effectAt）。
 *
 * <p><b>日期格式（demo 逐字）</b>：submitTime / approveTime 为 yyyy-MM-dd，
 * effectAt 为 yyyy-MM-dd HH:mm；DDL 是 timestamp 列，Converter 边界宽解析。
 *
 * <p>status 以前端 SensitiveChangeStatus 五值为准：pending / approved / cooling / rejected / effective
 * （approved 为保留值，现行演示流从 pending 直达 cooling，后端不得另立同义值）。
 * 期满流转采用<b>读时惰性判定</b>：cooling 且 effectAt&lt;=now → effective + 写主档 + 流水。
 * remark 是内部留痕列（驳回原因落这里），不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerSensitiveChange implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 敏感字段类型：bank_account 银行账号 / tax_no 税号 / payee_name 收款主体 */
    private String fieldType;

    /** 变更前值 */
    private String oldValue;

    /** 变更后值 */
    private String newValue;

    /** 变更原因 */
    private String reason;

    /** 申请人姓名（审批人不得与之相同，双人复核） */
    private String submitter;

    /** 申请时间 yyyy-MM-dd */
    private String submitTime;

    /** sensitive_change_status 枚举：pending / approved / cooling / rejected / effective */
    private String status;

    /** 审批人姓名 */
    private String approver;

    /** 审批时间 yyyy-MM-dd */
    private String approveTime;

    /** 双人复核标记：提交人 ≠ 审批人 */
    private Boolean dualConfirmed;

    /** 是否已通知旧联系人（防 BEC 诈骗要点） */
    private Boolean notifyOldContact;

    /** 冷静期（小时），期满后生效 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer coolingHours;

    /** 生效时间 yyyy-MM-dd HH:mm（冷静期满） */
    private String effectAt;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    /** 驳回原因留痕（内部列，不进对外 DTO） */
    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴敏感字段变更申请入参（契约 01 卷 §1.3 POST /partner/sensitiveChange + 通用 PUT）。
 * 20261116-chenweihua：create 强制初始化 status/approver/approveTime/dualConfirmed/
 * notifyOldContact/effectAt（入参即使携带也覆盖，故本 cmd 不收这些字段）；
 * submitter 缺省当前登录昵称、submitTime 缺省当日、coolingHours 缺省 24。
 *
 * <p><b>通用 PUT 安全硬化</b>：只允许 pending 记录修改 oldValue/newValue/reason/coolingHours，
 * 其余字段（fieldType/partnerId/submitter/submitTime）PUT 时忽略；
 * 状态与审批字段永不接受客户端入参，只能由 approve/reject/期满流转写入。
 */
@Data
public class PartnerSensitiveChangeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long partnerId;

    /** 敏感字段类型：bank_account / tax_no / payee_name */
    private String fieldType;

    /** 变更前值（缺省取主档当前值） */
    private String oldValue;

    /** 变更后值 */
    private String newValue;

    /** 变更原因 */
    private String reason;

    /** 申请人姓名（create 缺省当前登录昵称；PUT 忽略） */
    private String submitter;

    /** 申请时间 yyyy-MM-dd（create 缺省当日；PUT 忽略） */
    private String submitTime;

    /** 冷静期（小时），缺省 24 */
    private Integer coolingHours;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 群发审核动作入参（契约 §4.5 POST /crm/sms-task/{id}/audit 与 /crm/email-task/{id}/audit）。
 * 20261026-chenweihua：短信与邮件共用一个命令对象 —— 两边的审核语义与字段完全一样，
 * 各写一份会出现「邮件多传一个字段」这种分叉，审核逻辑却又是同一段。
 */
@Data
public class MassSendAuditCmd {

    /** 是否通过：true 通过 / false 驳回 */
    private Boolean pass;

    /** 审核备注：驳回时必填（发起人唯一能看到的驳回原因） */
    private String remark;
}

package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 授权续期申请入参（契约 03 卷 §3.2 POST /partner/authorization/renewal）。
 * 20261116-chenweihua：oldValidTo 由服务端快照存量授权失效日；
 * applicant / appliedAt / status 服务端维护，不收客户端入参。
 */
@Data
public class PartnerAuthRenewalCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 授权 id（必带） */
    private Long authId;

    /** 续期后的失效日，yyyy-MM-dd（必须晚于 max(当前失效日, 今天)） */
    private String newValidTo;

    /** 续期原因（必填，审批依据） */
    private String reason;
}

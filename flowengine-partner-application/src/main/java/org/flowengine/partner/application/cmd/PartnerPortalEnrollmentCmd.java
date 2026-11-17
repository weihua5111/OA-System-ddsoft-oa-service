package org.flowengine.partner.application.cmd;

import lombok.Data;

/**
 * 门户课程报名入参（契约 05 卷 §5.6 POST /partner/portal/enrollment）。
 * 20261116-chenweihua：partnerId 是当前门户伙伴（身份裁剪），courseId 报名课程。
 */
@Data
public class PartnerPortalEnrollmentCmd {

    /** 伙伴主档 id（当前门户伙伴） */
    private Long partnerId;

    /** 课程目录 id */
    private Long courseId;
}

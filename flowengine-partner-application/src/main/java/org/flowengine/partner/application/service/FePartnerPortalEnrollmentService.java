package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPortalEnrollmentCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;

/**
 * 课程报名应用服务（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：报名回新 id；推进回成功文案（demo pushToast 逐字）；
 * 业务失败一律 ServiceException（HTTP 200 + code=500 + 中文 msg 原样弹用户）。
 * 门户身份裁剪：列表按 partnerId 过滤。
 */
public interface FePartnerPortalEnrollmentService {

    /** 报名分页（partnerId 非空时按门户伙伴身份裁剪） */
    PageResult<FePartnerPortalEnrollment> page(int pageNum, int pageSize, Long partnerId);

    /** 课程报名：课程存在 + 不重复报名；缺省 enrolled/progress=0/enrolledAt=今日 */
    Long enroll(PartnerPortalEnrollmentCmd cmd);

    /** 学习推进：每次 +25，满 100 自动结业颁证；过期惰性置 expired */
    String progress(Long id);
}

package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPortalQualCmd;
import org.flowengine.partner.application.cmd.PartnerPortalQualResubmitCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalQual;

/**
 * 门户资质应用服务（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：list 读面（PvPortalQuals.vue 消费）+ create 提交 + resubmit 驳回重提。
 */
public interface FePartnerPortalQualService {

    /** 分页（partnerId 非空时按门户伙伴身份裁剪） */
    PageResult<FePartnerPortalQual> page(int pageNum, int pageSize, Long partnerId);

    /** 提交资质审核，返回新 id */
    Long create(PartnerPortalQualCmd cmd);

    /** 驳回后重提（仅驳回件可重提，回审核中并清空审核意见），返回成功文案 */
    String resubmit(Long id, PartnerPortalQualResubmitCmd cmd);
}
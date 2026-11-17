package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerIdentityRegisterCmd;
import org.flowengine.partner.application.cmd.PartnerIdentityRegisterDecideCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIdentityRegister;

/**
 * 门户注册申请应用服务（契约 05 卷 §5.6 专项族 identity）。
 * 20261116-chenweihua：list 读面（registrations/index.vue + register-status.vue 消费）+ register 提交 + decide 审批。
 * register/decide 出参均为注册申请实体（契约 R&lt;RegisterRequest&gt;）。
 */
public interface FePartnerIdentityRegisterService {

    /** 分页（status 非空时按注册状态过滤） */
    PageResult<FePartnerIdentityRegister> page(int pageNum, int pageSize, String status);

    /** 提交注册申请，返回注册申请实体 */
    FePartnerIdentityRegister register(PartnerIdentityRegisterCmd cmd);

    /** 注册审批（通过/驳回），返回更新后的注册申请实体 */
    FePartnerIdentityRegister decide(Long id, PartnerIdentityRegisterDecideCmd cmd);
}
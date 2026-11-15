package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerAdmissionCmd;
import org.flowengine.partner.application.cmd.PartnerAdmissionReviewCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.domain.query.FePartnerAdmissionQuery;

import java.util.List;

/**
 * 伙伴准入申请应用服务接口（契约 00 卷命名）。
 * 20261115-chenweihua：owner 档子资源，归属借父伙伴推导；孤儿申请（partnerId 空）仅超管可操作。
 */
public interface FePartnerAdmissionService {

    /** 分页列表（按父伙伴归属收敛，pageSize 上限 500；超管 all 含孤儿申请） */
    PageResult<FePartnerAdmission> page(int pageNum, int pageSize, FePartnerAdmissionQuery query);

    /** 详情，不存在抛「准入申请不存在或已删除」，越权抛 403 */
    FePartnerAdmission detail(Long id);

    /** 新增，返回主键；admissionNo 服务端生成 */
    Long create(PartnerAdmissionCmd cmd);

    /** 修改资料（乐观锁：version 必带；partnerId / status / admissionNo 不可变更） */
    void update(PartnerAdmissionCmd cmd);

    /** 批量逻辑删除（逐条校验范围） */
    void remove(List<Long> ids);

    /**
     * 准入审核（契约 01 卷 §1.3）。
     * 通过 → 申请 approved + 主档 qualified + 对应角色 active + 写流水；
     * 驳回 → 申请 rejected + 写流水。
     */
    void review(PartnerAdmissionReviewCmd cmd);
}
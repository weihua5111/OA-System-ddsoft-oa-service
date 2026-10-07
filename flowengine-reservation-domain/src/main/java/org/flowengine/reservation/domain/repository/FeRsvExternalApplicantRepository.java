package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvExternalApplicant;

/**
 * 外部申请人仓储。
 * 20261007-chenweihua：外部人员走「手机号 + 验证码」免登，
 * 手机号就是他在这套系统里的唯一身份，所以查重与取号都必须以 mobile 为键，
 * 绝不能落到 sys_user 上——外部人员一旦进组织架构，会出现在通讯录、
 * 可被分配到内部流程，清理成本极高。
 */
public interface FeRsvExternalApplicantRepository {

    /**
     * 按手机号查外部申请人。
     *
     * @param mobile 手机号
     * @return 申请人，不存在返回 null
     */
    FeRsvExternalApplicant selectByMobile(String mobile);

    /**
     * 按主键查外部申请人。
     *
     * @param id 申请人主键
     * @return 申请人，不存在返回 null
     */
    FeRsvExternalApplicant selectById(Long id);

    /**
     * 新增外部申请人。
     *
     * @param applicant 申请人
     * @return 影响行数
     */
    int insert(FeRsvExternalApplicant applicant);

    /**
     * 更新外部申请人。
     *
     * @param applicant 申请人，必须带 id
     * @return 影响行数
     */
    int update(FeRsvExternalApplicant applicant);
}

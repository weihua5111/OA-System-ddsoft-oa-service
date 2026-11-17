package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerAuthRenewal;

import java.util.List;

/**
 * 授权续期申请仓储端口（契约 03 卷 §3.2 renewal / renewal/review / {id}/renewals）。
 * 20261116-chenweihua：续期单只经动作产生与流转，无通用 CRUD。
 */
public interface FePartnerAuthRenewalRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerAuthRenewal selectById(Long id);

    /** 查指定授权的全部续期申请（只查未删除，applied_at DESC、id DESC） */
    List<FePartnerAuthRenewal> selectByAuthId(Long authId);

    /** 指定授权的待审批续期单计数（重复申请守卫） */
    long countPendingByAuthId(Long authId);

    /** 新增，返回主键 */
    Long insert(FePartnerAuthRenewal entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerAuthRenewal entity);
}
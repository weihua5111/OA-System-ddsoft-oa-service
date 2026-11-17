package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerQuotaUsage;

import java.util.List;

/**
 * 配额占用/释放流水仓储端口（契约 04 卷专项 X2，company 档随配额）。
 * 20261116-chenweihua：只插不改；countOccupy 为占用幂等闸（quotaId+orderNo）。
 */
public interface FePartnerQuotaUsageRepository {

    /** 按配额查全部未删除流水（create_time DESC, id DESC） */
    List<FePartnerQuotaUsage> selectByQuotaId(Long quotaId);

    /** 统计同配额同单号的占用流水数（未删除，幂等闸用） */
    long countOccupy(Long quotaId, String orderNo);

    /** 新增，返回主键 */
    Long insert(FePartnerQuotaUsage entity);
}

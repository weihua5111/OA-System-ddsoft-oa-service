package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerQuotaChangeLog;

/**
 * 配额变更日志仓储端口（契约 04 卷专项 X2，company 档随配额）。
 * 20261116-chenweihua：adjust/freeze/unfreeze 留痕，只插不改。
 */
public interface FePartnerQuotaChangeLogRepository {

    /** 新增，返回主键 */
    Long insert(FePartnerQuotaChangeLog entity);
}

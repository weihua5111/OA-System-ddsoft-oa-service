package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvAccessLog;

/**
 * 门禁核验记录仓储。P5：放行与拒绝全量留痕，只插不改（审计记录不可变）。
 */
public interface FeRsvAccessLogRepository {

    /** 插入一条核验记录 */
    int insert(FeRsvAccessLog log);

    /** 统计指定时间前「已放行且未核销」记录是否存在（紧急疏散在场清单导出的数据口径） */
    long countActiveOnSite();
}

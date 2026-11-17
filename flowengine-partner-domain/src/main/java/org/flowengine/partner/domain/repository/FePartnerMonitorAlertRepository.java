package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMonitorAlert;
import org.flowengine.partner.domain.query.FePartnerMonitorAlertQuery;

import java.util.Collection;

/**
 * 持续监控告警仓储端口（契约 05 卷 §5.7 专项族 audit）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 告警系统/KYB 派生，契约无 create 端点 ⇒ 端口不含 insert。读面补充按 partnerId/status/level/source 过滤。
 */
public interface FePartnerMonitorAlertRepository {

    /** 分页（条件过滤） */
    PageResult<FePartnerMonitorAlert> selectPage(int pageNum, int pageSize, FePartnerMonitorAlertQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerMonitorAlert selectById(Long id);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerMonitorAlert entity);

    /** 逻辑删（del_flag 置 1），返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
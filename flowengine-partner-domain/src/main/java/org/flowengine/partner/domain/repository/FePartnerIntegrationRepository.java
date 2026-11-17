package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIntegration;
import org.flowengine.partner.domain.query.FePartnerIntegrationQuery;

/**
 * 外部集成仓储端口（契约 05 卷 §5.9 专项族 integration）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 仅 list+sync 端点 ⇒ 无 insert/delete；sync 累加 syncCount/lastSyncAt 经 update（无 version，不做乐观锁）。
 */
public interface FePartnerIntegrationRepository {

    /** 分页（kind/status/keyword 过滤；默认 createTime DESC → id ASC） */
    PageResult<FePartnerIntegration> selectPage(int pageNum, int pageSize, FePartnerIntegrationQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerIntegration selectById(Long id);

    /** 整行更新（updateById，无乐观锁），返回影响行数 */
    int update(FePartnerIntegration entity);
}
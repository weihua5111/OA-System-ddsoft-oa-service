package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;

import java.util.List;

/**
 * 伙伴变更流水仓储端口（契约 00 卷分层纪律）。
 * 20261115-chenweihua：<b>只写不改</b>（契约 01 卷 §1.6）——
 * 端口刻意不提供 update / delete 方法，从分层上杜绝「任何人不得 UPDATE/DELETE」被绕过。
 * 状态流转、黑名单列入/解禁、准入审核等副作用统一经 insert 留痕。
 */
public interface FePartnerChangeLogRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerChangeLog selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空
     */
    PageResult<FePartnerChangeLog> selectPage(int pageNum, int pageSize, FePartnerChangeLogQuery query,
                                              List<Long> scopePartnerIds);

    /** 新增流水，返回主键 */
    Long insert(FePartnerChangeLog entity);

    /** 查指定伙伴的全部变更流水（只查未删除，按创建时间序），供 360 聚合 */
    List<FePartnerChangeLog> selectByPartnerId(Long partnerId);
}
package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuditFinding;
import org.flowengine.partner.domain.query.FePartnerAuditFindingQuery;

import java.util.Collection;

/**
 * 审核发现项仓储端口（契约 05 卷 §5.7 专项族 audit）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 读面补充按 auditId/partnerId/status/severity 过滤。
 */
public interface FePartnerAuditFindingRepository {

    /** 分页（条件过滤） */
    PageResult<FePartnerAuditFinding> selectPage(int pageNum, int pageSize, FePartnerAuditFindingQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerAuditFinding selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerAuditFinding entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerAuditFinding entity);

    /** 逻辑删（del_flag 置 1），返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
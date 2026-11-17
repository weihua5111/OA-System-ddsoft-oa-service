package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRecoveryItem;
import org.flowengine.partner.domain.query.FePartnerRecoveryItemQuery;

import java.util.Collection;
import java.util.List;

/**
 * 资产回收项仓储端口（契约 05 卷 §5.8 专项族 exit）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 读面补充按 exitId/partnerId/status/type/keyword 过滤（exit 无 owner 列，不做三档收敛）。
 */
public interface FePartnerRecoveryItemRepository {

    /** 分页（条件过滤） */
    PageResult<FePartnerRecoveryItem> selectPage(int pageNum, int pageSize, FePartnerRecoveryItemQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerRecoveryItem selectById(Long id);

    /** 查指定案件的全部回收项（只查未删除），供完成退出回收全结清门禁 */
    List<FePartnerRecoveryItem> selectByExitId(Long exitId);

    /** 新增，返回主键 */
    Long insert(FePartnerRecoveryItem entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerRecoveryItem entity);

    /** 逻辑删（del_flag 置 1），返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
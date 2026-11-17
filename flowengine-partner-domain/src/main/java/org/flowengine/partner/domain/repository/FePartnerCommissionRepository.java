package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCommission;
import org.flowengine.partner.domain.query.FePartnerCommissionQuery;

import java.util.Collection;
import java.util.List;

/**
 * 佣金快照仓储端口（契约 05 卷 §5.1 桥接 commission / 附录 A.45，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerCommissionRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerCommission> selectPage(int pageNum, int pageSize, FePartnerCommissionQuery query);

    /** 按伙伴名称精确查全部佣金快照（只查未删除，create_time DESC、id DESC），供生态伙伴工作台名称源下推；null/空白返回空列表 */
    List<FePartnerCommission> selectByPartner(String partner);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerCommission selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerCommission entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerCommission entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
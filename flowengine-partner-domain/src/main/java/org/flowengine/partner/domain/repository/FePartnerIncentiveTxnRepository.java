package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.query.FePartnerIncentiveTxnQuery;

import java.util.Collection;
import java.util.List;

/**
 * 激励交易流水仓储端口（契约 04 卷通用资源 incentiveTxn / 附录 A.50，owner 档）。
 * 20261116-chenweihua：列表 owner 收敛；计提引擎取数 selectByPeriodAndType 为公司全量（不收敛）。
 */
public interface FePartnerIncentiveTxnRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerIncentiveTxn> selectPage(int pageNum, int pageSize, FePartnerIncentiveTxnQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerIncentiveTxn selectById(Long id);

    /** 按期间+交易类型查全部未删除流水（计提引擎取数，公司全量） */
    List<FePartnerIncentiveTxn> selectByPeriodAndType(String period, String txnType);

    /** 新增，返回主键 */
    Long insert(FePartnerIncentiveTxn entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerIncentiveTxn entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}

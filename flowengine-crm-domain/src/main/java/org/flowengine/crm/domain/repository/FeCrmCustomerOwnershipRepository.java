package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomerOwnership;
import org.flowengine.crm.domain.query.CustomerOwnershipQuery;

import java.util.List;

/**
 * 客户归属变更流水仓储端口。
 *
 * <p>20261103-chenweihua（BP-10）：领域层只认这个端口，不认持久化实现（规范 R1/R2/R4）。
 * 实现落在 infrastructure 侧，用 MyBatis-Plus 的条件构造器查询，零 XML、零裸 SQL。
 *
 * <p><b>只增不改</b>：不提供 update / delete —— 归属流水是审计材料，改了就没有审计价值。
 */
public interface FeCrmCustomerOwnershipRepository {

    /** 新增一条归属流水，返回主键 */
    Long insert(FeCrmCustomerOwnership entity);

    /** 分页查归属流水（按操作时间倒序） */
    PageResult<FeCrmCustomerOwnership> selectPage(int pageNum, int pageSize, CustomerOwnershipQuery query);

    /** 查归属流水列表（调用方必须自行限制条数上限） */
    List<FeCrmCustomerOwnership> selectList(CustomerOwnershipQuery query);
}

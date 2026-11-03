package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.query.BizChangeLogQuery;

import java.util.List;

/**
 * 业务变更流水仓储端口。
 *
 * <p>20261030-chenweihua（BP-09）：领域层只认这个端口，不认持久化实现（规范 R1/R2/R4）。
 * 实现落在 infrastructure 侧，用 MyBatis-Plus 的条件构造器查询，零 XML、零裸 SQL。
 */
public interface FeCrmBizChangeLogRepository {

    /** 新增一条流水，返回主键 */
    Long insert(FeCrmBizChangeLog entity);

    /** 分页查流水（按时间倒序） */
    PageResult<FeCrmBizChangeLog> selectPage(int pageNum, int pageSize, BizChangeLogQuery query);

    /** 查流水列表（调用方必须自行限制条数上限） */
    List<FeCrmBizChangeLog> selectList(BizChangeLogQuery query);
}

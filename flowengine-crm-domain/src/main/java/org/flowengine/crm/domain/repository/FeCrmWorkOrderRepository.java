package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmWorkOrder;
import org.flowengine.crm.domain.query.WorkOrderQuery;

import java.util.List;

/**
 * CRM 工单仓储端口。
 * 20261026-chenweihua：领域层只声明端口，不出现任何 Mapper / PO 类型，
 * 让领域模型可以在没有数据库的情况下被单测覆盖。
 */
public interface FeCrmWorkOrderRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmWorkOrder selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmWorkOrder> selectByIds(List<Long> ids);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FeCrmWorkOrder> selectPage(int pageNum, int pageSize, WorkOrderQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmWorkOrder> selectList(WorkOrderQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmWorkOrder entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmWorkOrder entity);

    /**
     * 批量更新（MyBatis-Plus updateBatchById）。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmWorkOrder> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}

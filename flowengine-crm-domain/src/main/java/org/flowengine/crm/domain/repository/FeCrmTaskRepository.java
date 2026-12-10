package org.flowengine.crm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.domain.query.TaskQuery;

import java.util.List;

/**
 * CRM 任务仓储端口。
 * 领域层只声明端口，不出现任何 Mapper / PO 类型，
 * 让领域模型可以在没有数据库的情况下被单测覆盖。
 */
public interface FeCrmTaskRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmTask selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmTask> selectByIds(List<Long> ids);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FeCrmTask> selectPage(int pageNum, int pageSize, TaskQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmTask> selectList(TaskQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmTask entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmTask entity);

    /**
     * 批量更新（MyBatis-Plus updateBatchById）。
     * 批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmTask> entities);

    /**
     * 任务中心回写专用（20261206-chenweihua）：只更新 CRM 专有列（crm_status / crm_priority /
     * crm_participants / source_status），不反投影总表 status/priority 整型，
     * 避免把任务中心刚设的细状态打回 CRM 的粗状态。
     */
    int updateCrmOnly(FeCrmTask entity);

    /** 逻辑删除（CRM 与总表两处 del_flag 同置 '1'），返回影响行数 */
    int deleteById(Long id);
}

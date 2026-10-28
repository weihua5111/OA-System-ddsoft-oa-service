package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmWorkReport;
import org.flowengine.crm.domain.query.WorkReportQuery;

import java.util.List;

/**
 * CRM 工作报告仓储端口。
 * 20261026-chenweihua：领域层只声明端口，不出现任何 Mapper / PO 类型，
 * 让领域模型可以在没有数据库的情况下被单测覆盖。
 */
public interface FeCrmWorkReportRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmWorkReport selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmWorkReport> selectByIds(List<Long> ids);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FeCrmWorkReport> selectPage(int pageNum, int pageSize, WorkReportQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmWorkReport> selectList(WorkReportQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmWorkReport entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmWorkReport entity);

    /**
     * 批量更新（MyBatis-Plus updateBatchById）。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmWorkReport> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}

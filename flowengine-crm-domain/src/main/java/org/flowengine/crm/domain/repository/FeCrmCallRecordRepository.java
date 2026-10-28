package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCallRecord;
import org.flowengine.crm.domain.query.CallRecordQuery;

import java.util.List;

/**
 * 通话记录仓储端口。
 * 20261026-chenweihua：领域层只认这个端口，不认持久化实现（规范 R1/R2/R4）。
 * 实现落在基础设施侧，用 MyBatis-Plus 的条件构造器查询，零 XML、零裸 SQL。
 */
public interface FeCrmCallRecordRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmCallRecord selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmCallRecord> selectByIds(List<Long> ids);

    /** 分页查，可按查询条件过滤（条件为 null 则不过滤） */
    PageResult<FeCrmCallRecord> selectPage(int pageNum, int pageSize, CallRecordQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmCallRecord> selectList(CallRecordQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmCallRecord entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmCallRecord entity);

    /**
     * 批量更新。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmCallRecord> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}

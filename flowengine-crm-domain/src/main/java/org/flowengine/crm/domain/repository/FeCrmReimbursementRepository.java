package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.domain.query.ReimbursementQuery;

import java.util.List;

/**
 * 报销单仓储端口。
 * 20261026-chenweihua：领域层只认这个端口，不认 Mapper（领域层红线 R1/R3）。
 */
public interface FeCrmReimbursementRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmReimbursement selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmReimbursement> selectByIds(List<Long> ids);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FeCrmReimbursement> selectPage(int pageNum, int pageSize, ReimbursementQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmReimbursement> selectList(ReimbursementQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmReimbursement entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmReimbursement entity);

    /**
     * 批量更新（MyBatis-Plus updateBatchById）。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmReimbursement> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}

package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;

import java.util.Collection;
import java.util.List;

/**
 * 关键结果 KR 仓储。
 * 20261010-chenweihua：领域层端口。
 */
public interface FeOkrKeyResultRepository {

    /** 按主键查（只查未删除） */
    FeOkrKeyResult selectById(Long id);

    /** 批量按主键查 */
    List<FeOkrKeyResult> selectByIds(Collection<Long> ids);

    /** 查某目标下全部 KR */
    List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId);

    /** 批量查多个目标下的 KR（画布/统计装配用，避免 N+1） */
    List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> objectiveIds);

    /** 查某周期下全部 KR */
    List<FeOkrKeyResult> selectByCycleId(Long cycleId);

    /** 分页查询 */
    PageResult<FeOkrKeyResult> selectPage(int pageNum, int pageSize, Long cycleId, Long objectiveId,
                                           Long ownerId, String status, String keyword);

    /** 新增，返回主键 */
    Long insert(FeOkrKeyResult keyResult);

    /** 整行更新 */
    int update(FeOkrKeyResult keyResult);

    /** 逻辑删除 */
    int deleteById(Long id);

    /** 统计某目标下 KR 数（数量建议 3-5 条） */
    long countByObjectiveId(Long objectiveId);
}

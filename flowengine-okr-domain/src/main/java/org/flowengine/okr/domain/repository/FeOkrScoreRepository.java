package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrScore;

import java.util.Collection;
import java.util.List;

/**
 * 评分仓储。
 * 20261010-chenweihua：领域层端口。
 */
public interface FeOkrScoreRepository {

    /** 按主键查 */
    FeOkrScore selectById(Long id);

    /** 查某周期全部评分 */
    List<FeOkrScore> selectByCycleId(Long cycleId);

    /** 查某 KR 的评分记录 */
    FeOkrScore selectByKeyResultId(Long keyResultId);

    /** 批量查多个 KR 的评分 */
    List<FeOkrScore> selectByKeyResultIds(Collection<Long> keyResultIds);

    /** 分页查询 */
    PageResult<FeOkrScore> selectPage(int pageNum, int pageSize, Long cycleId, String targetType, Long deptId);

    /** 新增，返回主键 */
    Long insert(FeOkrScore score);

    /** 整行更新 */
    int update(FeOkrScore score);

    /** 逻辑删除 */
    int deleteById(Long id);

    /** 按 KR 删除（重新结算时清旧分） */
    int deleteByKeyResultId(Long keyResultId);
}

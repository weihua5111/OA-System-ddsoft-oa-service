package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrReview;

import java.util.List;

/**
 * 复盘仓储。
 * 20261010-chenweihua：领域层端口。
 */
public interface FeOkrReviewRepository {

    /** 按主键查 */
    FeOkrReview selectById(Long id);

    /** 查某周期的复盘 */
    List<FeOkrReview> selectByCycleId(Long cycleId);

    /** 查学习库（is_shared='1' 且已提交），供 M9 学习沉淀 */
    List<FeOkrReview> selectShared(int limit);

    /** 分页查询 */
    PageResult<FeOkrReview> selectPage(int pageNum, int pageSize, Long cycleId, Long deptId, String status);

    /** 新增，返回主键 */
    Long insert(FeOkrReview review);

    /** 整行更新 */
    int update(FeOkrReview review);

    /** 逻辑删除 */
    int deleteById(Long id);
}

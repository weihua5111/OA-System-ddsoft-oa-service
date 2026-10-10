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

    /**
     * 查学习库全部（is_shared='1' 且已提交），供应用层做维度检索。
     *
     * <p>20261010-chenweihua：<b>为什么不在 SQL 里做 LIKE 过滤</b>——
     * 复盘的四个维度（做得好/不足/学到的/改进）都是大文本，检索要支持
     * 「在某个指定维度里找」这种复合条件。SQL 侧拼四个 OR LIKE 会让
     * SQL 片段随维度增减而改，且无法按相关度排序。
     * 学习库的数据量是「每周期每部门几份」，量级很小，
     * 取回来在内存里过滤反而更清晰也更容易测。
     *
     * <p>取回上限由调用方控制，避免未来数据量上来后把整库拉进内存。
     *
     * @param limit 条数上限
     * @return 已共享且已提交的复盘
     */
    List<FeOkrReview> selectSharedAll(int limit);

    /** 分页查询 */
    PageResult<FeOkrReview> selectPage(int pageNum, int pageSize, Long cycleId, Long deptId, String status);

    /** 新增，返回主键 */
    Long insert(FeOkrReview review);

    /** 整行更新 */
    int update(FeOkrReview review);

    /** 逻辑删除 */
    int deleteById(Long id);
}

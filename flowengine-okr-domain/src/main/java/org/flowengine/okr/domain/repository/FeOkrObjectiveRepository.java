package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;

import java.util.Collection;
import java.util.List;

/**
 * OKR 目标仓储。
 * 20261010-chenweihua：领域层端口，不泄漏 MyBatis 类型。
 */
public interface FeOkrObjectiveRepository {

    /** 按主键查（只查未删除） */
    FeOkrObjective selectById(Long id);

    /** 批量按主键查，避免 N+1 */
    List<FeOkrObjective> selectByIds(Collection<Long> ids);

    /** 查某周期下全部目标（对齐树一次性取回，按 level + sort_order 排序） */
    List<FeOkrObjective> selectByCycleId(Long cycleId);

    /** 查某周期下某负责人的目标 */
    List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId);

    /** 查某周期下某部门的全部目标（含子部门由调用方决定） */
    List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds);

    /** 查直接子目标 */
    List<FeOkrObjective> selectByParentId(Long parentId);

    /**
     * 分页查询，可按周期/负责人/状态过滤。
     *
     * <p>20261107-chenweihua 追加两个数据范围参数，用于「协作人可查看」：
     * <ul>
     *   <li>{@code scopeUserId}：非空表示 SELF 档位，按「本人负责 <b>或</b> 协作」收窄；</li>
     *   <li>{@code collaboratorObjectiveIds}：调用方预先算好的协作目标集合，仅与
     *       {@code scopeUserId} 组合成 OR；部门过滤保持纯 eq（用户显式筛部门时不应混入别的部门目标）。</li>
     * </ul>
     */
    PageResult<FeOkrObjective> selectPage(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                           Long deptId, String status, String keyword,
                                           Long scopeUserId, Collection<Long> collaboratorObjectiveIds);

    /** 新增，返回主键 */
    Long insert(FeOkrObjective objective);

    /** 整行更新 */
    int update(FeOkrObjective objective);

    /** 逻辑删除 */
    int deleteById(Long id);

    /** 统计某周期目标数（用于「数量建议」校验） */
    long countByCycleAndOwner(Long cycleId, Long ownerId);

    /**
     * DISTINCT 全部目标中出现过的部门 id（20261104-chenweihua 联调补端点）。
     * 用于团队下拉——OKR 模块不维护独立团队表，部门从目标反推。
     */
    List<Long> selectDistinctDeptIds();
}

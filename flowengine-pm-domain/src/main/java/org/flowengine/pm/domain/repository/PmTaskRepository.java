package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmTask;

import java.util.List;

/**
 * 项目任务仓储接口（20261206-chenweihua：数据已统一存 collab_task）。
 *
 * <p>实现层强制追加「source='PM' + 未删除」条件：总表里还有任务中心原生任务，
 * 它们没有 pm_ 扩展列，不能混进项目任务列表。
 */
public interface PmTaskRepository {

    PmTask selectById(Long id);

    List<PmTask> selectByIds(List<Long> ids);

    List<PmTask> selectList(LambdaQueryWrapper<PmTask> wrapper);

    IPage<PmTask> selectPage(IPage<PmTask> page, LambdaQueryWrapper<PmTask> wrapper);

    long selectCount(LambdaQueryWrapper<PmTask> wrapper);

    int insert(PmTask entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库，并同步总表投影列 */
    int updateWithVersion(PmTask patch, Integer expectedVersion);

    /**
     * 任务中心回写：只更新 PM 扩展列，不动总表投影列。
     *
     * <p>任务中心的状态是九态（含 4待提交/5待验收），映射回 PM 只有 doing 一个类别；
     * 若回写时再按类别投影回总表，会把 4/5 归一成 3，等于把任务中心刚写的状态改掉。
     */
    int updatePmOnly(PmTask patch);

    /** 显式逻辑删除（同时置总表 del_flag，任务中心不再展示） */
    int deleteByIds(List<Long> ids);

    /** 迭代关闭批量转出/回待办（iterationId 传 null 即清空）：updateWithVersion 非 null patch 写不了 NULL，故单列批量方法 */
    int reassignIteration(List<Long> taskIds, Long iterationId, String updateBy);

    List<PmTask> selectByProjectId(Long projectId);
}

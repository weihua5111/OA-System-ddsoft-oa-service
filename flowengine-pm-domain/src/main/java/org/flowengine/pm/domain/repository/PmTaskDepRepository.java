package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmTaskDep;

import java.util.List;

/** pm_task_dep 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmTaskDepRepository {

    PmTaskDep selectById(Long id);

    List<PmTaskDep> selectByIds(List<Long> ids);

    /** 查与任务相关的全部依赖（pred 或 succ 命中；OR/AND 拼装顺序与纯化前逐字一致） */
    List<PmTaskDep> selectByPredIdOrSuccId(Long taskId);

    /** 按 前置+后继 计数（依赖判重） */
    long countByPredIdAndSuccId(Long predId, Long succId);

    int insert(PmTaskDep entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmTaskDep patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmTaskDep> selectByProjectId(Long projectId);
}

package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmIteration;

import java.util.List;

/** pm_iteration 仓储端口（M4 pm P2b 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmIterationRepository {

    PmIteration selectById(Long id);

    List<PmIteration> selectByIds(List<Long> ids);

    /** 迭代列表：project_id 等值 + start_date ASC + create_time ASC */
    List<PmIteration> selectByProjectIdOrdered(Long projectId);

    /** 状态计数（启动前唯一 active 校验）：project_id + status 等值 */
    long countByProjectIdAndStatus(Long projectId, String status);

    /** 状态筛选（快照作业 active 迭代行等）：project_id + status 等值 */
    List<PmIteration> selectByProjectIdAndStatus(Long projectId, String status);

    /** 近三个已关闭迭代：status='closed' + update_time DESC LIMIT 3（速率口径） */
    List<PmIteration> selectLatestClosedTop3ByProjectId(Long projectId);

    int insert(PmIteration entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmIteration patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmIteration> selectByProjectId(Long projectId);
}

package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmActivity;

import java.util.List;

/** pm_activity 仓储端口（M4 pm P2b 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；pm_activity 无 del_flag，口径与纯化前一致）。 */
public interface PmActivityRepository {

    PmActivity selectById(Long id);

    List<PmActivity> selectByIds(List<Long> ids);

    /** 项目时间线分页：projectId 等值 + targetType/targetId 可选，create_time DESC + id DESC */
    PageResult<PmActivity> selectPageByProject(int pageNum, int pageSize, Long projectId, String targetType, Long targetId);

    /** 对象时间线分页：target_type + target_id 等值，create_time DESC */
    PageResult<PmActivity> selectPageByTarget(int pageNum, int pageSize, String targetType, Long targetId);

    /** 项目最近 10 条活动（概览时间线）：create_time DESC LIMIT 10 */
    List<PmActivity> selectLatest10ByProjectId(Long projectId);

    /** 周期时间回放：target_type='task' + action='transition'，create_time ASC */
    List<PmActivity> selectTaskTransitionsByProjectId(Long projectId);

    int insert(PmActivity entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmActivity patch);

    List<PmActivity> selectByProjectId(Long projectId);
}

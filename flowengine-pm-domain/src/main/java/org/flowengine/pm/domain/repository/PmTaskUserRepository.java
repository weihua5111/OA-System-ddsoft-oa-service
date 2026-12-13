package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmTaskUser;

import java.util.List;

/** pm_task_user 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmTaskUserRepository {

    PmTaskUser selectById(Long id);

    List<PmTaskUser> selectByIds(List<Long> ids);

    /** 按任务查参与人/关注人（del_flag 过滤由实现追加） */
    List<PmTaskUser> selectByTaskId(Long taskId);

    /** 按任务清单批量查（级联删除用；调用方保证清单非空，口径与纯化前 in 拼装一致） */
    List<PmTaskUser> selectByTaskIds(List<Long> taskIds);

    /** 按 任务+成员+身份 计数（参与人判重） */
    long countByTaskIdAndUserIdAndKind(Long taskId, Long userId, String kind);

    int insert(PmTaskUser entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmTaskUser patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}

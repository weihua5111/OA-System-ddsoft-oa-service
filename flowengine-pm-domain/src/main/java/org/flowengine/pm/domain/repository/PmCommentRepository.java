package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmComment;

import java.util.List;

/** pm_comment 仓储端口（M4 pm P2 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmCommentRepository {

    PmComment selectById(Long id);

    List<PmComment> selectByIds(List<Long> ids);

    /** 对象评论列表：target_type + target_id 等值，create_time ASC + id ASC */
    List<PmComment> selectByTarget(String targetType, Long targetId);

    /** 项目内多对象评论批量（回收站级联）：project_id + target_type 等值 + target_id IN */
    List<PmComment> selectByProjectIdAndTargetTypeAndTargetIds(Long projectId, String targetType, List<Long> targetIds);

    int insert(PmComment entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmComment patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmComment> selectByProjectId(Long projectId);
}

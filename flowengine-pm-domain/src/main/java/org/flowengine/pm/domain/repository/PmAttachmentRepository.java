package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmAttachment;

import java.util.List;

/** pm_attachment 仓储端口（M4 pm P2 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmAttachmentRepository {

    PmAttachment selectById(Long id);

    List<PmAttachment> selectByIds(List<Long> ids);

    /** 对象附件列表：target_type + target_id 等值，create_time DESC */
    List<PmAttachment> selectByTarget(String targetType, Long targetId);

    /** 项目内多对象附件批量（回收站级联）：project_id + target_type 等值 + target_id IN */
    List<PmAttachment> selectByProjectIdAndTargetTypeAndTargetIds(Long projectId, String targetType, List<Long> targetIds);

    int insert(PmAttachment entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmAttachment patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmAttachment> selectByProjectId(Long projectId);
}

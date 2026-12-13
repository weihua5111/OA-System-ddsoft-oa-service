package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmStakeholder;

import java.util.List;

/** pm_stakeholder 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmStakeholderRepository {

    PmStakeholder selectById(Long id);

    List<PmStakeholder> selectByIds(List<Long> ids);

    /** 按项目查干系人，influence DESC + interest DESC（方格列表用） */
    List<PmStakeholder> selectByProjectIdOrderByInfluenceDesc(Long projectId);

    int insert(PmStakeholder entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmStakeholder patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmStakeholder> selectByProjectId(Long projectId);
}

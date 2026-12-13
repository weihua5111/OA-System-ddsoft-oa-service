package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmViewConfig;

import java.util.List;

/** pm_view_config 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmViewConfigRepository {

    PmViewConfig selectById(Long id);

    List<PmViewConfig> selectByIds(List<Long> ids);

    int insert(PmViewConfig entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmViewConfig patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmViewConfig> selectByProjectId(Long projectId);
}

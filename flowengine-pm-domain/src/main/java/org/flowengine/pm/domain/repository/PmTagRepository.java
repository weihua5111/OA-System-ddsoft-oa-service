package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmTag;

import java.util.List;

/** pm_tag 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmTagRepository {

    PmTag selectById(Long id);

    List<PmTag> selectByIds(List<Long> ids);

    int insert(PmTag entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmTag patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmTag> selectByProjectId(Long projectId);
}

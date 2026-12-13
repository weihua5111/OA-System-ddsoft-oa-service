package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmChange;

import java.util.Collection;
import java.util.List;

/** pm_change 仓储端口（M4 pm P3 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmChangeRepository {

    PmChange selectById(Long id);

    List<PmChange> selectByIds(List<Long> ids);

    /** 项目变更分页：列表排除 description/reason 大字段（列集逐字保留），status 可选，create_time DESC */
    PageResult<PmChange> selectPageByProject(int pageNum, int pageSize, Long projectId, String status);

    /** 待决议置顶列表：status='pending' + create_time DESC + LIMIT；projectIds=null 不限范围（超管） */
    List<PmChange> selectPendingTop(int limit, Collection<Long> projectIds);

    int insert(PmChange entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmChange patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmChange> selectByProjectId(Long projectId);
}

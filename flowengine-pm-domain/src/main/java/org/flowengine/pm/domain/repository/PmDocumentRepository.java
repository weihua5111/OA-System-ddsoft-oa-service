package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmDocument;

import java.util.Collection;
import java.util.List;

/** pm_document 仓储端口（M4 pm P2b 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmDocumentRepository {

    PmDocument selectById(Long id);

    List<PmDocument> selectByIds(List<Long> ids);

    /** 目录下文档计数（删除前置校验）：dir_id IN */
    long countByDirIds(Collection<Long> dirIds);

    /** 文档分页：project_id 等值 + dirId 可选，create_time DESC */
    PageResult<PmDocument> selectPageByProject(int pageNum, int pageSize, Long projectId, Long dirId);

    /** 全文检索命中页（只取摘要列）：project_id IN + name LIKE，update_time DESC，limit 条且不查 count */
    List<PmDocument> searchTopByNameLike(Collection<Long> projectIds, String keyword, int limit);

    /** facet 计数：project_id IN + name LIKE */
    long countByProjectIdsAndNameLike(Collection<Long> projectIds, String keyword);

    int insert(PmDocument entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmDocument patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmDocument> selectByProjectId(Long projectId);
}

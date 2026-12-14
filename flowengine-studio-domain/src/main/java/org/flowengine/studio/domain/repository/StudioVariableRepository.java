package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioVariable;

import java.util.List;

/**
 * Studio 变量仓储（文档 34 §11.4）
 *
 *
 */
public interface StudioVariableRepository {

    /** 项目全局变量 */
    List<StudioVariable> selectGlobalByProject(Long projectId);

    /** 某页页面变量 */
    List<StudioVariable> selectByPageId(Long pageId);

    /**
     * 项目下全部「页面级」变量（不含 global），按 page_id / sort_no 升序。
     * <p>
     * 供「项目级批量读」用：编辑器打开项目时一次带回全部页面变量，
     * 取代前端逐页 GET /studio/variable/page/{pageId}。调用方按 pageId 分组即可。
     */
    List<StudioVariable> selectPageScopedByProject(Long projectId);

    StudioVariable selectById(Long id);

    /** 按 id 批量查（未删）。 */
    List<StudioVariable> selectByIds(List<Long> ids);

    int insert(StudioVariable entity);

    /** 批量插入并回写雪花主键（语义与 StudioEventRepository#insertBatch 一致）。 */
    int insertBatch(List<StudioVariable> entities);

    /**
     * 乐观锁更新。
     *
     * @return 影响行数；0 = 冲突或不存在
     */
    int updateWithRevision(StudioVariable entity);

    /**
     * 批量乐观锁更新（一次 JDBC 批处理），逐行语义同 {@link #updateWithRevision}。
     *
     * @return 实际推进了 revision 的行数；小于入参条数即存在冲突
     */
    int updateBatchWithRevision(List<StudioVariable> entities);

    int deleteByIds(List<Long> ids);

    /** 按页软删页面变量（不含 global）。 */
    int deleteByPageIds(List<Long> pageIds);

    /** 页恢复时恢复页面变量。 */
    int restoreByPageIds(List<Long> pageIds);

    /** 项目删除时级联（含 global）。 */
    int deleteByProjectId(Long projectId);
}

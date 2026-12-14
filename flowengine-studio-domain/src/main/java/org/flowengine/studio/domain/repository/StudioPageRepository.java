package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioPage;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Studio 页面仓储接口（DDD Domain 层）
 *
 */
public interface StudioPageRepository {

    /**
     * 查询某项目的页面列表（不含回收站、不含 content）。
     * 刻意不返回 content 字段 —— 列表接口只需页码/名称/尺寸，
     * 而 content 单页可达数 MB，全量返回会让列表接口变成慢接口。
     */
    List<StudioPage> selectListByProject(Long projectId);

    /**
     * 预览包专用：活跃页含 content，按 sortOrder。
     * 仅供 preview-bundle，禁止挂到编辑器列表。
     */
    List<StudioPage> selectListWithContentByProject(Long projectId);

    /** 项目下回收站页面（deleted_at 非空），按删除时间倒序。 */
    List<StudioPage> selectTrashByProject(Long projectId);

    /** 某画布下未进回收站的页面数（删页保底用）。 */
    int countActiveByCanvas(Long canvasId);

    /** 查询页面详情（含 content；含回收站内未彻底删除的） */
    StudioPage selectById(Long id);

    /** 新增页面 */
    int insert(StudioPage entity);

    /** 更新页面（含 content，不校验版本号） */
    int updateById(StudioPage entity);

    /**
     * 带版本号的乐观锁更新，编辑器保存内容走这条路径。
     * 编辑器是长会话场景，两个标签页同时编辑同一页面时，静默覆盖会直接丢数据。
     */
    int updateWithRevision(StudioPage entity);

    /** 仅更新排序序号 */
    int updateSortOrder(Long id, Integer sortOrder);

    /** 查询项目下最大的排序序号（新建页面时用于自增；仅活跃页） */
    Integer selectMaxSortOrder(Long projectId);

    /** 查询项目下页面的最大修订号（preview-bundle ETag 用；仅活跃页） */
    Integer selectMaxRevisionByProject(Long projectId);

    /** 软进回收站：写 deleted_at。 */
    int softDeleteByIds(List<Long> ids);

    /** 从回收站恢复。 */
    int restoreByIds(List<Long> ids);

    /** 回收站彻底删除：del_flag=1。 */
    int purgeByIds(List<Long> ids);

    /** 批量逻辑删除（级联/兼容旧调用 → 与 softDelete 区分，直接 del_flag） */
    int deleteByIds(List<Long> ids);

    /** 逻辑删除某项目下的全部页面（删项目时级联） */
    int deleteByProjectId(Long projectId);

    /** 徽章数据集 badge_pages：项目下未删除页面数 */
    long countByProject(Long projectId);

    /** 批量按主键读页（协作压实写回前查存在性用）。 */
    List<StudioPage> selectBatchByIds(Collection<Long> ids);

    /**
     * 只读某一页的 content 列（列裁剪），供列表接口按需带回首页内容。
     *
     * @return content；页不存在或为空返回 null
     */
    String selectContentById(Long id);

    /**
     * 批量读页的「轻量列」（id / project_id / canvas_id / deleted_at / del_flag），不含 content。
     * <p>
     * 批量删除前的校验只需要归属、画布、回收站状态，不需要整页内容；
     * 用它在一次查询里换掉「逐条 selectById（含 content）」。
     */
    List<StudioPage> selectLiteByIds(Collection<Long> ids);

    /**
     * 批量读页 → 所属项目 ID 的映射，只查 {@code id / project_id} 两列。
     * <p>
     * 批量归属校验用：先一次性取回 id→projectId，再对去重后的项目集合校验一次，
     * 避免「每页一次 selectById（含 content）」的整行读。缺失的 id 不出现在结果里。
     */
    Map<Long, Long> selectProjectIdsByIds(Collection<Long> ids);

    /**
     * 批量判存在，只查 {@code id} 一列。
     * <p>
     * 协作压实写回前只需知道「这页还在不在」，不需要把整份 content 读回来再丢掉。
     */
    Set<Long> selectExistingIds(Collection<Long> ids);

    /** 批量更新排序序号（一次 JDBC 批处理，替代逐条 update）。 */
    int updateSortOrders(Map<Long, Integer> sortOrders);

    /** 批量更新（含 content），协作压实写脏页用；返回请求的行数。 */
    int updateBatchById(Collection<StudioPage> entities);
}

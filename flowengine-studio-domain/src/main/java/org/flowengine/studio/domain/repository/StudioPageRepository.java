package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioPage;

import java.util.List;

/**
 * Studio 页面仓储接口（DDD Domain 层）
 *
 * @author chenweihua
 */
public interface StudioPageRepository {

    /**
     * 查询某项目的页面列表。
     * 20260916-chenweihua: 刻意不返回 content 字段 —— 列表接口只需页码/名称/尺寸，
     * 而 content 单页可达数 MB，全量返回会让列表接口变成慢接口。
     */
    List<StudioPage> selectListByProject(Long projectId);

    /** 查询页面详情（含 content） */
    StudioPage selectById(Long id);

    /** 新增页面 */
    int insert(StudioPage entity);

    /** 更新页面（含 content，不校验版本号） */
    int updateById(StudioPage entity);

    /**
     * 20260916-chenweihua: 带版本号的乐观锁更新，编辑器保存内容走这条路径。
     * 编辑器是长会话场景，两个标签页同时编辑同一页面时，静默覆盖会直接丢数据。
     */
    int updateWithRevision(StudioPage entity);

    /** 仅更新排序序号 */
    int updateSortOrder(Long id, Integer sortOrder);

    /** 查询项目下最大的排序序号（新建页面时用于自增） */
    Integer selectMaxSortOrder(Long projectId);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 逻辑删除某项目下的全部页面（删项目时级联） */
    int deleteByProjectId(Long projectId);
}

package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioEvent;

import java.util.List;

/**
 * Studio 事件仓储（文档 34 §11.4）
 *
 *
 */
public interface StudioEventRepository {

    /** 按页拿全（含组件事件），按 sort_no 升序 */
    List<StudioEvent> selectByPageId(Long pageId);

    /**
     * 按项目拿全（含所有页与组件事件），按 page_id / sort_no 升序。
     * <p>
     * 供「项目级批量读」用：编辑器打开项目时一次带回全部事件，
     * 取代前端逐页 25 次 GET /studio/event/{pageId}。调用方按 pageId 分组即可。
     */
    List<StudioEvent> selectByProjectId(Long projectId);

    /** 按页 + 节点拿全（页面事件传 nodeId=""） */
    List<StudioEvent> selectByPageAndNode(Long pageId, String nodeId);

    StudioEvent selectById(Long id);

    /** 按 id 批量查（未删），供 batch 归属校验一次拉齐。 */
    List<StudioEvent> selectByIds(List<Long> ids);

    int insert(StudioEvent entity);

    /**
     * 批量插入，并回写各自生成的雪花主键。
     * <p>
     * 逐条 insert 是「一批事件 = N 次数据库往返」，保存一次动作链多的页面会明显变慢，
     * 故提供批处理入口；入参顺序与 entity 的 id 回写一一对应。
     *
     * @return 请求插入的行数
     */
    int insertBatch(List<StudioEvent> entities);

    /**
     * 乐观锁更新：WHERE id=? AND revision=?，成功则 revision+1。
     *
     * @return 影响行数；0 表示版本冲突或不存在
     */
    int updateWithRevision(StudioEvent entity);

    /**
     * 批量乐观锁更新（一次 JDBC 批处理），语义与 {@link #updateWithRevision} 逐行一致。
     * <p>
     * <b>返回值是「真正推进了 revision 的行数」</b>——批处理拿不到逐语句影响行数，
     * 这里在同一事务内回读 revision 判定。调用方比对返回值与入参条数即可发现冲突，
     * 冲突判定口径与逐条 update 的 rows==0 完全等价。
     *
     * @return 实际更新成功的行数
     */
    int updateBatchWithRevision(List<StudioEvent> entities);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 按页批量逻辑删除（页进回收站 / purge / 硬删时级联）。 */
    int deleteByPageIds(List<Long> pageIds);

    /** 页从回收站恢复时，把同页事件一并恢复。 */
    int restoreByPageIds(List<Long> pageIds);

    /** 项目删除时级联。 */
    int deleteByProjectId(Long projectId);
}

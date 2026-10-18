package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.NoteShare;

import java.util.List;
import java.util.Optional;

/**
 * 笔记分享仓储接口（DDD 端口）
 * <p>
 * 封装 fe_note_share 表的读写操作，应用层通过此接口访问分享数据，不直接依赖 Mapper/PO。
 * <p>
 * 启用过滤（{@code enabled = 1}）与排序（{@code ORDER BY create_time DESC}）
 * 完全由 infrastructure 侧的 Mapper 决定。
 * <p>
 * 20261013-A0-2 lane A：方法按 NoteApplicationService 的实际用法逐个长出，不增不减。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface NoteShareRepository {

    /**
     * 新增一条分享记录
     * <p>
     * id 由 MP ASSIGN_ID 生成并回填，故返回保存后的领域模型（含 id）。
     *
     * @param share 待新增的分享记录（id 应为 null）
     * @return 保存后的分享记录（含回填的主键 id）
     */
    NoteShare insert(NoteShare share);

    /**
     * 禁用分享（enabled 置 0，记录物理存在）
     *
     * @param id 分享主键
     * @return 影响行数
     */
    int disable(Long id);

    /**
     * 访问次数自增 1（必须是数据库侧自增，避免"先查再+1再写"的并发丢更新）
     *
     * @param id 分享主键
     * @return 影响行数
     */
    int incrementAccessTimes(Long id);

    /**
     * 查询笔记的所有分享记录（排序由 Mapper 决定）
     *
     * @param noteId 笔记ID
     * @return 分享记录列表
     */
    List<NoteShare> findByNoteId(Long noteId);

    /**
     * 根据分享码查询启用中的分享记录
     *
     * @param shareCode 分享码
     * @return 分享记录，不存在时返回空
     */
    Optional<NoteShare> findByShareCode(String shareCode);

    /**
     * 根据主键查询分享记录（用于禁用前的归属校验，不过滤 enabled）
     *
     * @param id 分享主键
     * @return 分享记录，不存在时返回空
     */
    Optional<NoteShare> findById(Long id);
}

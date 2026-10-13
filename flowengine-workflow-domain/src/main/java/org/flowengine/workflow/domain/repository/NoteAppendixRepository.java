package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.NoteAppendix;

import java.util.List;
import java.util.Optional;

/**
 * 笔记附件仓储接口（DDD 端口）
 * <p>
 * 封装 fe_note_appendix 表的读写操作，应用层通过此接口访问附件数据，不直接依赖 Mapper/PO。
 * <p>
 * 排序口径（{@code ORDER BY sort_order ASC, id ASC}）完全由 infrastructure 侧的 Mapper 决定。
 * <p>
 * 20261013-A0-2 lane A：方法按 NoteApplicationService 的实际用法逐个长出，不增不减。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface NoteAppendixRepository {

    /**
     * 新增一条附件
     * <p>
     * id 由 MP ASSIGN_ID 生成并回填，故返回保存后的领域模型（含 id）。
     *
     * @param appendix 待新增的附件（id 应为 null）
     * @return 保存后的附件（含回填的主键 id）
     */
    NoteAppendix insert(NoteAppendix appendix);

    /**
     * 更新附件排序号
     *
     * @param id        附件主键
     * @param sortOrder 排序号
     * @param operator  操作人
     * @return 影响行数
     */
    int updateSortOrder(Long id, Integer sortOrder, String operator);

    /**
     * 根据附件ID和笔记ID查询单条
     *
     * @param id     附件主键
     * @param noteId 笔记ID
     * @return 附件，不存在时返回空
     */
    Optional<NoteAppendix> findByIdAndNoteId(Long id, Long noteId);

    /**
     * 查询笔记的所有附件（排序由 Mapper 决定）
     *
     * @param noteId 笔记ID
     * @return 附件列表
     */
    List<NoteAppendix> findByNoteId(Long noteId);

    /**
     * 删除指定附件（物理删除）
     *
     * @param id     附件主键
     * @param noteId 笔记ID
     * @return 影响行数
     */
    int deleteByIdAndNoteId(Long id, Long noteId);

    /**
     * 判断该笔记下是否已关联指定文件
     *
     * @param noteId 笔记ID
     * @param fileId 文件ID
     * @return 已关联返回 true
     */
    boolean existsByNoteIdAndFileId(Long noteId, Long fileId);
}

package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.NoteRecord;

import java.util.List;

/**
 * 笔记操作记录仓储接口（DDD 端口）
 * <p>
 * 封装 fe_note_record 表的读写操作，应用层通过此接口访问操作记录，不直接依赖 Mapper/PO。
 * <p>
 * 排序与条数上限（{@code ORDER BY create_time DESC LIMIT n}）完全由 infrastructure 侧的 Mapper 决定。
 * <p>
 * 20261013-A0-2 lane A：方法按 NoteApplicationService 的实际用法逐个长出，不增不减。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface NoteRecordRepository {

    /**
     * 新增一条操作记录
     * <p>
     * id 由 MP ASSIGN_ID 生成并回填，故返回保存后的领域模型（含 id）。
     *
     * @param record 待新增的操作记录（id 应为 null）
     * @return 保存后的操作记录（含回填的主键 id）
     */
    NoteRecord insert(NoteRecord record);

    /**
     * 查询笔记的操作记录
     * <p>
     * {@code limit} 原样下传给 Mapper，条数上限口径不在本层拼装。
     *
     * @param noteId 笔记ID
     * @param limit  条数上限
     * @return 操作记录列表
     */
    List<NoteRecord> findByNoteId(Long noteId, int limit);
}

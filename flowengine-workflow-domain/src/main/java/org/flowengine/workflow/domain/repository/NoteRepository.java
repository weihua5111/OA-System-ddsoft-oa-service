package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.Note;

import java.util.List;
import java.util.Optional;

/**
 * 笔记仓储接口（DDD 端口）
 * <p>
 * 封装 fe_note 表的读写操作，应用层通过此接口访问笔记数据，不直接依赖 Mapper/PO。
 * <p>
 * 删除可见性（{@code del_flag = 0}）、分页（{@code LIMIT/OFFSET}）、排序（{@code ORDER BY is_top DESC, update_time DESC}）
 * 全部由 infrastructure 侧的 Mapper 决定，端口不再重复表达。
 * <p>
 * 20261013-A0-2 lane A：方法按 NoteApplicationService 的实际用法逐个长出，不增不减。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface NoteRepository {

    /**
     * 新增一条笔记
     * <p>
     * id 由 MP ASSIGN_ID 生成并回填，故返回保存后的领域模型（含 id）。
     *
     * @param note 待新增的笔记（id 应为 null）
     * @return 保存后的笔记（含回填的主键 id）
     */
    Note insert(Note note);

    /**
     * 按主键整条更新（MP 语义：仅更新非 null 字段）
     *
     * @param note 待更新的笔记
     * @return 影响行数
     */
    int updateById(Note note);

    /**
     * 按主键查询单条
     *
     * @param id 主键
     * @return 笔记，不存在时返回空
     */
    Optional<Note> findById(Long id);

    /**
     * 根据ID和用户ID查询单条（未删除）
     *
     * @param id     主键
     * @param userId 用户ID
     * @return 笔记，不存在时返回空
     */
    Optional<Note> findByIdAndUserId(Long id, String userId);

    /**
     * 查询用户笔记（分页）
     * <p>
     * {@code limit}/{@code offset} 原样下传给 Mapper，分页口径不在本层拼装。
     *
     * @param userId 用户ID
     * @param limit  每页条数
     * @param offset 偏移量
     * @return 笔记列表
     */
    List<Note> findByUserIdPaginated(String userId, int limit, int offset);

    /**
     * 查询用户置顶笔记（排序与条数上限由 Mapper 决定）
     *
     * @param userId 用户ID
     * @return 置顶笔记列表
     */
    List<Note> findTopNotesByUserId(String userId);

    /**
     * 查询用户星标笔记（排序与条数上限由 Mapper 决定）
     *
     * @param userId 用户ID
     * @return 星标笔记列表
     */
    List<Note> findStarNotesByUserId(String userId);

    /**
     * 按标题/内容模糊搜索笔记
     * <p>
     * {@code keyword} 为调用方拼好的模糊匹配串，{@code limit} 为条数上限，均原样下传。
     *
     * @param userId  用户ID
     * @param keyword 模糊匹配串
     * @param limit   条数上限
     * @return 命中的笔记列表
     */
    List<Note> searchByKeyword(String userId, String keyword, int limit);

    /**
     * 逻辑删除笔记（del_flag 置 1，记录物理存在）
     *
     * @param id       主键
     * @param userId   用户ID
     * @param operator 操作人
     * @return 影响行数
     */
    int softDelete(Long id, String userId, String operator);

    /**
     * 恢复已逻辑删除的笔记（del_flag 置 0）
     *
     * @param id       主键
     * @param userId   用户ID
     * @param operator 操作人
     * @return 影响行数
     */
    int restore(Long id, String userId, String operator);

    /**
     * 永久删除笔记（物理 DELETE，不可恢复）
     *
     * @param id     主键
     * @param userId 用户ID
     * @return 影响行数
     */
    int permanentDelete(Long id, String userId);

    /**
     * 阅读数自增 1（必须是数据库侧自增，避免"先查再+1再写"的并发丢更新）
     *
     * @param id 主键
     * @return 影响行数
     */
    int incrementViewCount(Long id);
}

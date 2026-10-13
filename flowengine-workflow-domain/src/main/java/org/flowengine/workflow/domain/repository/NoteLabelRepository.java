package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.NoteLabel;

import java.util.List;

/**
 * 笔记标签仓储接口（DDD 端口）
 * <p>
 * 封装 fe_note_label 表的读写操作，应用层通过此接口访问标签数据，不直接依赖 Mapper/PO。
 * <p>
 * 可见性口径（含系统标签 {@code user_id IS NULL}）与排序（{@code ORDER BY sort_order ASC}）
 * 完全由 infrastructure 侧的 Mapper 决定。
 * <p>
 * 20261013-A0-2 lane A：方法按 NoteApplicationService 的实际用法逐个长出，不增不减。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface NoteLabelRepository {

    /**
     * 新增一条标签
     * <p>
     * id 由 MP ASSIGN_ID 生成并回填，故返回保存后的领域模型（含 id）。
     *
     * @param label 待新增的标签（id 应为 null）
     * @return 保存后的标签（含回填的主键 id）
     */
    NoteLabel insert(NoteLabel label);

    /**
     * 查询用户可用标签（含系统标签）
     *
     * @param userId 用户ID
     * @return 标签列表
     */
    List<NoteLabel> findByUserId(String userId);

    /**
     * 统计用户下同名标签数量（用于重名校验）
     *
     * @param userId 用户ID
     * @param name   标签名称
     * @return 同名数量
     */
    int countByUserIdAndName(String userId, String name);

    /**
     * 删除标签（物理删除）
     *
     * @param id     标签主键
     * @param userId 用户ID
     * @return 影响行数
     */
    int deleteByIdAndUserId(Long id, String userId);
}

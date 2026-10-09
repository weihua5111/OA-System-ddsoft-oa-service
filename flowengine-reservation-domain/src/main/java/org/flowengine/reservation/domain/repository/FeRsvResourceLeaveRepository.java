package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvResourceLeave;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 资源请假仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvResourceLeaveRepository {

    /**
     * 查某资源在给定时间窗内已通过的请假。
     * 时段生成用它扣减可用档位——只取 approved：
     * 待审批的请假尚未生效就扣名额会让资源凭空少一段时间，
     * 驳回后又无法恢复，而驳回是常见结果。
     *
     * @param resourceId 资源主键
     * @param from       窗口开始（含）
     * @param to         窗口结束（不含）
     * @return 请假列表，无则返回空列表
     */
    List<FeRsvResourceLeave> listApprovedOverlapping(Long resourceId, LocalDateTime from, LocalDateTime to);

    /**
     * 查某资源的全部请假记录，供后台管理页展示。
     *
     * @param resourceId 资源主键
     * @param status     审批状态，为空则不限
     * @return 请假列表，按开始时间倒序
     */
    List<FeRsvResourceLeave> listByResourceId(Long resourceId, String status);

    /**
     * 分页查请假记录，供管理端列表页使用。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param resourceId 资源主键，为空则不限
     * @param status     审批状态，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvResourceLeave> selectPage(int pageNum, int pageSize, Long resourceId, String status);

    /**
     * 按主键查请假（只查未删除）。
     *
     * @param id 请假主键
     * @return 请假实体，不存在返回 null
     */
    FeRsvResourceLeave selectById(Long id);

    /**
     * 新增请假申请。
     *
     * @param leave 请假实体
     * @return 影响行数
     */
    int insert(FeRsvResourceLeave leave);

    /**
     * 更新请假（含审批：状态、审批人、审批时间）。
     *
     * @param leave 请假实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvResourceLeave leave);

    /**
     * 逻辑删除请假，带 del_flag='0' 谓词。
     *
     * @param id 请假主键
     * @return 影响行数
     */
    int deleteById(Long id);
}

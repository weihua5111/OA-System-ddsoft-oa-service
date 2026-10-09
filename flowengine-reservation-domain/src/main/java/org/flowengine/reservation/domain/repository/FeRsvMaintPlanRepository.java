package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvMaintPlan;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 巡检/ 预防性维护计划仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvMaintPlanRepository {

    /**
     * 按主键查计划（只查未删除）。
     *
     * @param id 计划主键
     * @return 计划实体，不存在返回 null
     */
    FeRsvMaintPlan selectById(Long id);

    /**
     * 列出本轮待生成工单的计划（已启用，且下次生成时间已到）。
     * 定时任务每轮只调这一个方法。
     *
     * @param dueBefore 生成截止时间
     * @param limit     最多返回条数
     * @return 计划列表
     */
    List<FeRsvMaintPlan> listDuePlans(LocalDateTime dueBefore, int limit);

    /**
     * 查某服务的全部计划（含停用），供后台管理页展示。
     *
     * @param serviceId 服务 ID，为空则查全部
     * @return 计划列表
     */
    List<FeRsvMaintPlan> listByServiceId(Long serviceId);

    /**
     * 新增计划。
     *
     * @param plan 计划实体
     * @return 计划主键
     */
    Long insert(FeRsvMaintPlan plan);

    /**
     * 整行更新计划。
     *
     * @param plan 计划实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvMaintPlan plan);

    /**
     * 条件推进下次生成时间。
     *
     * <p>必须走条件更新而非「先查后写」：多实例部署时两个定时任务会同时查到同一条计划，
     * 都认为该生成本轮工单，各生成一批，同台设备出现重复工单。
     * 条件更新让其中一个实例的影响行数为 0，从而放弃生成。
     *
     * @param id      计划主键
     * @param expect  期望的当前下次生成时间
     * @param next    新的下次生成时间
     * @return 影响行数；0 表示已被他人推进，本次应放弃生成
     */
    int advanceNextGenerateTime(Long id, LocalDateTime expect, LocalDateTime next);

    /**
     * 逻辑删除计划，带 del_flag='0' 谓词。
     *
     * @param id 计划主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分页查计划（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param status   状态，为空则不限
     * @param keyword  名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvMaintPlan> selectPage(int pageNum, int pageSize, String status, String keyword);
}
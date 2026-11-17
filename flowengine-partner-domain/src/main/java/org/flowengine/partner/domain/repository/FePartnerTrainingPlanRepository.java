package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.domain.query.FePartnerTrainingPlanQuery;

import java.util.Collection;
import java.util.List;

/**
 * 培训计划仓储端口（契约 05 卷 §5.5 专项族 training / 附录 A.100.12）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 治理视图跨伙伴（无归属列）；selectByPartnerAndCourse 供活跃计划重复校验；selectAlive 供指标统计。
 */
public interface FePartnerTrainingPlanRepository {

    /** 分页（Query 非空字段裁剪；overdue=true 收敛逾期计划） */
    PageResult<FePartnerTrainingPlan> selectPage(int pageNum, int pageSize, FePartnerTrainingPlanQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerTrainingPlan selectById(Long id);

    /** 某伙伴某课程的全部计划（活跃计划重复校验：planned/in_progress） */
    List<FePartnerTrainingPlan> selectByPartnerAndCourse(Long partnerId, Long courseId);

    /** 全部未删除计划（不分页，供培训指标统计） */
    List<FePartnerTrainingPlan> selectAlive();

    /** 新增，返回主键 */
    Long insert(FePartnerTrainingPlan entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerTrainingPlan entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
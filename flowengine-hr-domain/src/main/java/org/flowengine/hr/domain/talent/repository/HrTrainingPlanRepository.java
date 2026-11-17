package org.flowengine.hr.domain.talent.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;

import java.util.List;

/**
 * 培训计划仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）——状态机推进并发安全靠它兜底；
 * active 才可报名、报名课程须在 course_ids 清单内由应用层保证；
 * courseIds/scopeDeptIds 为 JSON 整块 text，整块读写不作查询过滤。
 */
public interface HrTrainingPlanRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrTrainingPlan selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件：year 非 null 精确匹配，
     * name/status/processInstanceId 字符串 isNotBlank 精确匹配；JSON 整块列与预算列不作过滤），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrTrainingPlan> selectPage(int pageNum, int pageSize, HrTrainingPlan condition);

    /** 新增，返回主键 */
    Long insert(HrTrainingPlan entity);

    /**
     * 整行更新（显式 revision 乐观锁，业务列全量 SET，null 覆盖），返回影响行数：0 表示版本冲突或已删除。
     * <b>调用方必须先读后改</b>：先 selectById 取当前行与 revision，改目标字段后回写，否则未赋值列会被置空。
     */
    int updateById(HrTrainingPlan entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；照 B0-T7 口径），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);
}

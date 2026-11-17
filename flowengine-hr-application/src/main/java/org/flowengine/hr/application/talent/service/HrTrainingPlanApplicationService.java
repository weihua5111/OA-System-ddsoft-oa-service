package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrTrainingPlanCmd;
import org.flowengine.hr.application.talent.query.HrTrainingPlanQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;

import java.util.List;

/**
 * 培训计划应用服务接口（资源 trainingPlan）。
 * 20261117-chenweihua：create 置 draft；年度四位整数、课程必选且存在、预算非负、适用部门必选
 * （training/plan.vue planFieldsError 口径，保存与启用共用）；通用 update/remove 仅 draft 可改/可删，
 * remove 另被报名引用禁删；启用/关闭动作归 T5（启用前复核数据门）；
 * 通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 */
public interface HrTrainingPlanApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrTrainingPlan> page(int pageNum, int pageSize, HrTrainingPlanQuery query);

    /** 详情，不存在抛「培训计划不存在或已删除」 */
    HrTrainingPlan detail(Long id);

    /** 新增（年度/课程组合/预算/部门范围门，状态 draft），返回主键 */
    Long create(HrTrainingPlanCmd cmd);

    /** 修改（乐观锁：revision 必带；仅草稿可编辑，全量重校数据门） */
    void update(HrTrainingPlanCmd cmd);

    /** 批量逻辑删除（仅草稿可删；被报名引用禁删） */
    void remove(List<Long> ids);
}

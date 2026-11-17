package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrPerfPlanCmd;
import org.flowengine.hr.application.talent.query.HrPerfPlanQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;

import java.util.List;

/**
 * 绩效方案应用服务接口（资源 perfPlan）。
 * 20261117-chenweihua：create 置 draft；items 行项目指标存在不重复、权重&gt;0 落指标区间、
 * 合计 100（TalentRules.validateWeights raw 判定）；gradeRatios 等级名必填不重复、比例 0~100、
 * 合计 100（同经 validateWeights）——plan.vue resolvePlan 逐门口径；
 * 通用 update 仅 draft 可编辑（启用前复核归 T5 启用动作）；remove 仅 draft 可删且被考核任务引用禁删；
 * 通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 */
public interface HrPerfPlanApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrPerfPlan> page(int pageNum, int pageSize, HrPerfPlanQuery query);

    /** 详情，不存在抛「绩效方案不存在或已删除」 */
    HrPerfPlan detail(Long id);

    /** 新增（周期/部门/行项目/权重合计/分布逐门校验，状态 draft），返回主键 */
    Long create(HrPerfPlanCmd cmd);

    /** 修改（乐观锁：revision 必带；仅草稿可编辑，全量重校数据门） */
    void update(HrPerfPlanCmd cmd);

    /** 批量逻辑删除（仅草稿可删；被考核任务引用禁删） */
    void remove(List<Long> ids);
}

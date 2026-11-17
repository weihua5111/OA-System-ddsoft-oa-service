package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrPerfTaskCmd;
import org.flowengine.hr.application.talent.query.HrPerfTaskQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;

import java.util.List;

/**
 * 绩效任务应用服务接口（资源 perfTask）。
 * 20261117-chenweihua：create=单人生成（仅启用中方案+权重合计合格+周期格式随 cycle+同方案同期间同人去重，
 * items 取方案权重快照 target=100/actual=0/score=0，状态 pending）；update 承载评分门状态机：
 * pending→selfDone 自评（selfScore 0~100）/ selfDone→managerDone 上级评（managerScore 0~100，
 * grade 由 TalentRules.gradeOf 派生）/ managerDone→calibrated 校准定级（等级限方案等级集）；
 * calibrated→confirmed 结果确认联动归 T5 confirmPerf 专用端点，通用 update 拒绝；
 * planId/userId/period 不可迁移；通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 */
public interface HrPerfTaskApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrPerfTask> page(int pageNum, int pageSize, HrPerfTaskQuery query);

    /** 详情，不存在抛「考核任务不存在或已删除」 */
    HrPerfTask detail(Long id);

    /** 新增（单人生成：方案/周期/去重门，items 方案快照，状态 pending），返回主键 */
    Long create(HrPerfTaskCmd cmd);

    /** 修改（乐观锁：revision 必带；自评/上级评/校准按状态门分支，confirmed 归 T5） */
    void update(HrPerfTaskCmd cmd);

    /** 批量逻辑删除（已校准/已确认任务禁删——档案与调薪建议依据） */
    void remove(List<Long> ids);
}

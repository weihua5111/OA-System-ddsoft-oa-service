package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrRecruitDemandCmd;
import org.flowengine.hr.application.talent.query.HrRecruitDemandQuery;
import org.flowengine.hr.application.talent.vo.HrRecruitDemandVo;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 招聘需求应用服务接口（资源 recruitDemand）。
 * 20261117-chenweihua：create 置 draft（审批预留 processInstanceId 恒空直到对接 Flowable）；
 * 通用 update/remove 仅 draft 可改/可删（demand.vue 口径），remove 另受职位引用禁删守卫；
 * 超编判定（hr_headcount 编制比对）与送审/审批流转归 T5；通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 * B3-T4 Minor-4 承接：page/detail 出参经 HrRecruitDemandVo 显式回填 createBy/createTime
 * （实体公共列 @JsonIgnore 透传丢字段，照 B2 HrPayrollRunVo 先例）。
 */
public interface HrRecruitDemandApplicationService {

    /** 分页列表（pageSize 上限 500；VO 出参回填 createBy/createTime） */
    PageResult<HrRecruitDemandVo> page(int pageNum, int pageSize, HrRecruitDemandQuery query);

    /** 详情，不存在抛「招聘需求不存在或已删除」（VO 出参回填 createBy/createTime） */
    HrRecruitDemandVo detail(Long id);

    /** 新增（字段门校验，状态 draft），返回主键 */
    Long create(HrRecruitDemandCmd cmd);

    /** 修改（乐观锁：revision 必带；仅草稿可编辑，重校字段门） */
    void update(HrRecruitDemandCmd cmd);

    /** 批量逻辑删除（仅草稿可删；被职位引用禁删） */
    void remove(List<Long> ids);
}

package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrCandidateCmd;
import org.flowengine.hr.application.talent.query.HrCandidateQuery;
import org.flowengine.hr.application.talent.vo.HrCandidateVo;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 候选人应用服务接口（资源 candidate）。
 * 20261117-chenweihua：blacklistHit 服务端按当前 P0 hr_blacklist 手机精确比对即时计算
 * （logic.ts blacklistHit 口径，命中不拦截保存——种子 CA1 即存量命中档案，命中提示由前端承担）；
 * 手机/邮箱全库唯一去重（排除自身）；talentId 沉淀人才库归 T5 专用端点，通用 CRUD 不写；
 * remove 被面试或 Offer 引用禁删；通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 * B3-T4 Minor-4 承接：page/detail 出参经 HrCandidateVo 显式回填 createTime（契约无 createBy 不扩字段），
 * talentId 未沉淀 null → 空串（实体公共列 @JsonIgnore 透传丢字段，照 B2 HrPayrollRunVo 先例）。
 */
public interface HrCandidateApplicationService {

    /** 分页列表（pageSize 上限 500；VO 出参回填 createTime） */
    PageResult<HrCandidateVo> page(int pageNum, int pageSize, HrCandidateQuery query);

    /** 详情，不存在抛「候选人不存在或已删除」（VO 出参回填 createTime） */
    HrCandidateVo detail(Long id);

    /** 新增（字段门+去重门+黑名单标记计算），返回主键 */
    Long create(HrCandidateCmd cmd);

    /** 修改（乐观锁：revision 必带；重校字段门/去重门，黑名单标记按当前名单重算） */
    void update(HrCandidateCmd cmd);

    /** 批量逻辑删除（被面试或 Offer 引用禁删） */
    void remove(List<Long> ids);
}

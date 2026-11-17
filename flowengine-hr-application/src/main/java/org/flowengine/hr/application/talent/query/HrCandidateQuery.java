package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 候选人列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：tags JSON 整块列与 resumeUrl 不作过滤；涉隐私仅 REC 码可见由 T4 接口层控制。
 */
@Data
@Accessors(chain = true)
public class HrCandidateQuery {

    /** 候选人姓名（精确） */
    private String name;

    /** 手机号（精确） */
    private String phone;

    /** 来源渠道（精确） */
    private String channel;

    /** 沉淀人才库 hr_talent.id（精确；未沉淀 null 不作过滤） */
    private Long talentId;

    /** 黑名单命中标记（精确；null 不作过滤） */
    private Boolean blacklistHit;
}

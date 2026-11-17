package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 录用 Offer 列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：薪资与日期列不作过滤；薪资展示门控归 T4。
 */
@Data
@Accessors(chain = true)
public class HrOfferQuery {

    /** 候选人 id（精确） */
    private Long candidateId;

    /** 应聘职位 id（精确） */
    private Long postingId;

    /** 拟录岗位 sys_post.post_id（精确） */
    private Long postId;

    /** 拟定职级 hr_job_level.id（精确） */
    private Long levelId;

    /** 状态：draft / pending / sent / accepted / rejected / expired（精确） */
    private String status;
}

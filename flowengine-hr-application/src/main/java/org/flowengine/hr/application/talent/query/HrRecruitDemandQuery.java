package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 招聘需求列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：长文本/人数/日期列不作过滤（T2 接口 javadoc 口径）。
 */
@Data
@Accessors(chain = true)
public class HrRecruitDemandQuery {

    /** 用人部门 id（精确） */
    private Long deptId;

    /** 招聘岗位 id（精确） */
    private Long postId;

    /** 状态：draft / pending / recruiting / closed（精确） */
    private String status;
}

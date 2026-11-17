package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 职位发布列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：jd/requirements 长文本与薪资列不作过滤（T2 接口 javadoc 口径）。
 */
@Data
@Accessors(chain = true)
public class HrJobPostingQuery {

    /** 来源招聘需求 id（精确） */
    private Long demandId;

    /** 职位名称（精确） */
    private String title;

    /** 工作地（精确） */
    private String location;

    /** 招聘渠道（精确） */
    private String channel;

    /** 状态：open / paused / closed（精确） */
    private String status;
}

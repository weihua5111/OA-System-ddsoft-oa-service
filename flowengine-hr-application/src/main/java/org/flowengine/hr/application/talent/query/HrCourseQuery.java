package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 培训课程列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：description 长文本、课时/学分列与 attachments JSON 整块列不作过滤。
 */
@Data
@Accessors(chain = true)
public class HrCourseQuery {

    /** 课程名称（精确） */
    private String name;

    /** 课程类别：通用 / 专业 / 管理（精确） */
    private String category;

    /** 讲师（精确） */
    private String lecturer;
}

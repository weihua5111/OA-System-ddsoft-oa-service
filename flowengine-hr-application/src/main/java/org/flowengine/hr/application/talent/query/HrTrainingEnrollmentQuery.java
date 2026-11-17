package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 培训报名列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：certificate JSON 整块列与成绩/学分列不作过滤；
 * 本人自助查看强制本人由 T4 接口层裁决。
 */
@Data
@Accessors(chain = true)
public class HrTrainingEnrollmentQuery {

    /** 所属培训计划 id（精确） */
    private Long planId;

    /** 报名课程 id（精确） */
    private Long courseId;

    /** 报名员工 sys_user.user_id（精确） */
    private Long userId;

    /** 状态：enrolled / attended / completed / cancelled（精确） */
    private String status;
}

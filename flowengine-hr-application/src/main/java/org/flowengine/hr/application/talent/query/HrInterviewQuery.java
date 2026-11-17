package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 面试记录列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：scores JSON 整块列与 comment/location/时刻列不作过滤。
 */
@Data
@Accessors(chain = true)
public class HrInterviewQuery {

    /** 候选人 id（精确） */
    private Long candidateId;

    /** 应聘职位 id（精确） */
    private Long postingId;

    /** 面试官 sys_user.user_id（精确） */
    private Long interviewerId;

    /** 面试轮次 1~3（精确） */
    private Integer round;

    /** 状态：scheduled / done / passed / failed（精确） */
    private String status;
}

package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 考试记录列表查询条件（契约 05 卷 §5.5 专项族 training）。
 * 20261116-chenweihua：治理视图跨伙伴（考试表无归属列，不做 scope 收敛）。
 */
@Data
@Accessors(chain = true)
public class FePartnerExamRecordQuery {

    /** 伙伴主档过滤 */
    private Long partnerId;

    /** 课程目录过滤 */
    private Long courseId;
}
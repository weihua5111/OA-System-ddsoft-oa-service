package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 绩效任务列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：items JSON 整块列与得分/okrRef 列不作过滤；grade 空串=未评不作过滤；
 * 本人自助查看强制本人由 T4 接口层裁决。
 */
@Data
@Accessors(chain = true)
public class HrPerfTaskQuery {

    /** 所属绩效方案 id（精确） */
    private Long planId;

    /** 被考核员工 sys_user.user_id（精确） */
    private Long userId;

    /** 考核期间（精确，如 2026-Q4 / 2026-11） */
    private String period;

    /** 绩效等级 S/A/B/C/D（精确；空串不作过滤） */
    private String grade;

    /** 状态：pending / selfDone / managerDone / calibrated / confirmed（精确） */
    private String status;
}

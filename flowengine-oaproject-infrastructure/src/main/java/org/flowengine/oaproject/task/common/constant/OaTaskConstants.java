package org.flowengine.oaproject.task.common.constant;

/**
 * OA任务模块常量
 */
public final class OaTaskConstants {

    public static final String RATE_LIMIT_TASK = "oa_task";
    public static final String RATE_LIMIT_COMMENT = "oa_task_comment";
    public static final String RATE_LIMIT_ATTACHMENT = "oa_task_attachment";
    public static final String RATE_LIMIT_CHECK_ITEM = "oa_task_check_item";
    public static final String RATE_LIMIT_REPORT = "oa_task_report";
    public static final String RATE_LIMIT_ACCEPTANCE = "oa_task_acceptance";
    public static final String RATE_LIMIT_AUDIT = "oa_task_audit";
    public static final String RATE_LIMIT_WORKLOG = "oa_task_worklog";
    public static final String RATE_LIMIT_RECYCLE = "oa_task_recycle";
    public static final String RATE_LIMIT_RISK = "oa_task_risk";
    public static final String RATE_LIMIT_LOG = "oa_task_log";
    public static final String RATE_LIMIT_BASELINE = "oa_task_baseline";
    public static final String RATE_LIMIT_SEGMENT = "oa_task_segment";
    public static final String RATE_LIMIT_MONITOR = "oa_task_monitor";
    public static final String RATE_LIMIT_SHARE = "oa_task_share";
    public static final String RATE_LIMIT_NOTIFY = "oa_task_notify";
    public static final String RATE_LIMIT_CLAIM = "oa_task_claim";
    public static final String RATE_LIMIT_FILE_VERSION = "oa_task_file_version";
    public static final String RATE_LIMIT_REPORT_DEF = "oa_task_report_def";
    public static final String RATE_LIMIT_COST = "oa_task_cost";
    public static final String RATE_LIMIT_RELATION = "oa_task_relation";

    /** 工时单日标准上限（小时），超过即标记异常预警（B-P1-04） */
    public static final int DAILY_WORKHOUR_LIMIT = 12;

    /** 风险等级常量（B-P2-01） */
    public static final int RISK_LEVEL_LOW = 1;
    public static final int RISK_LEVEL_MEDIUM = 2;
    public static final int RISK_LEVEL_HIGH = 3;

    /** 风险状态常量（B-P2-01）：0待处理/1已督办/2已解决 */
    public static final int RISK_STATUS_PENDING = 0;
    public static final int RISK_STATUS_URGED = 1;
    public static final int RISK_STATUS_SOLVED = 2;

    /** 风险类型常量（B-P2-01） */
    public static final String RISK_TYPE_OVERDUE = "overdue";
    public static final String RISK_TYPE_LAGGING = "lagging";
    public static final String RISK_TYPE_STALE = "stale";
    public static final String RISK_TYPE_BLOCKING = "blocking";

    /** 风险扫描：久未更新判定阈值（天），超过视为 stale 风险 */
    public static final int STALE_DAYS_THRESHOLD = 7;

    /** 周期任务频率（B-P2-06） */
    public static final String RECUR_DAILY = "daily";
    public static final String RECUR_WEEKLY = "weekly";
    public static final String RECUR_MONTHLY = "monthly";

    private OaTaskConstants() {
    }
}

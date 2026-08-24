package org.flowengine.oaproject.task.common.constant;

/**
 * OA任务模块常量 - 领域层别名
 * 
 * @author 陈伟华
 * @since JDK 25
 */
public final class OaTaskConstants {

    private OaTaskConstants() {}

    public static final String CACHE_TASK_LIST = "oa:task:list:";
    public static final String CACHE_TASK_DETAIL = "oa:task:detail:";
    public static final String CACHE_TASK_STAT = "oa:task:stat:";
    public static final String LOCK_TASK_CREATE = "lock:oa:task:create:";
    public static final String LOCK_TASK_UPDATE = "lock:oa:task:update:";
    public static final String LOCK_TASK_DELETE = "lock:oa:task:delete:";
    public static final String RATE_LIMIT_TASK = "rate:oa:task";

    public static final int TASK_STATUS_ALL = 0;
    public static final int TASK_STATUS_UNASSIGN = 1;
    public static final int TASK_STATUS_UNSTARTED = 2;
    public static final int TASK_STATUS_ONGOING = 3;
    public static final int TASK_STATUS_TIMEOUT = 4;
    public static final int TASK_STATUS_FINISHED = 5;
    public static final int TASK_STATUS_PAUSE = 9;

    public static final String EMERGENCY_NORMAL = "normal";
    public static final String EMERGENCY_URGENT = "urgent";
    public static final String EMERGENCY_CRITICAL = "critical";

    public static final String TASK_TYPE_NORMAL = "normal";
    public static final String TASK_TYPE_URGENT = "urgent";
    public static final String TASK_TYPE_PROJECT = "project";

    public static final String COMMENT_TYPE_NORMAL = "1";
    public static final String COMMENT_TYPE_SUMMARY = "2";
    public static final String COMMENT_TYPE_FINISH = "3";
}

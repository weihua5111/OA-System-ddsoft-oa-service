package org.flowengine.community.common.oa;

/**
 * OA模块常量
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class OaConstants {

    private OaConstants() {}

    // ========== 缓存相关 ==========
    /** 任务列表缓存前缀 */
    public static final String CACHE_TASK_LIST = "oa:task:list:";
    /** 任务详情缓存前缀 */
    public static final String CACHE_TASK_DETAIL = "oa:task:detail:";
    /** 任务统计缓存前缀 */
    public static final String CACHE_TASK_STAT = "oa:task:stat:";
    /** 项目列表缓存前缀 */
    public static final String CACHE_PROJECT_LIST = "oa:project:list:";
    /** 项目详情缓存前缀 */
    public static final String CACHE_PROJECT_DETAIL = "oa:project:detail:";
    /** 会议列表缓存前缀 */
    public static final String CACHE_MEETING_LIST = "oa:meeting:list:";
    /** 会议详情缓存前缀 */
    public static final String CACHE_MEETING_DETAIL = "oa:meeting:detail:";
    /** 会议室缓存前缀 */
    public static final String CACHE_MEETING_ROOM = "oa:meeting:room:";
    /** 工作清单缓存前缀 */
    public static final String CACHE_WORKLIST = "oa:worklist:";
    /** 工单列表缓存前缀 */
    public static final String CACHE_WORKORDER_LIST = "oa:workorder:list:";
    /** 工单详情缓存前缀 */
    public static final String CACHE_WORKORDER_DETAIL = "oa:workorder:detail:";
    /** 合同列表缓存前缀 */
    public static final String CACHE_CONTRACT_LIST = "oa:contract:list:";
    /** 合同详情缓存前缀 */
    public static final String CACHE_CONTRACT_DETAIL = "oa:contract:detail:";
    /** 专题列表缓存前缀 */
    public static final String CACHE_TOPIC_LIST = "oa:topic:list:";
    /** 专题详情缓存前缀 */
    public static final String CACHE_TOPIC_DETAIL = "oa:topic:detail:";
    /** 字典缓存前缀 */
    public static final String CACHE_DICT = "oa:dict:";
    /** 服务列表缓存前缀 */
    public static final String CACHE_SERVICE_LIST = "oa:service:list:";
    /** 服务详情缓存前缀 */
    public static final String CACHE_SERVICE_DETAIL = "oa:service:detail:";
    /** 服务分类缓存前缀 */
    public static final String CACHE_SERVICE_CATEGORY = "oa:service:category:";
    /** 平台列表缓存前缀 */
    public static final String CACHE_PLATFORM_LIST = "oa:platform:list:";
    /** 平台详情缓存前缀 */
    public static final String CACHE_PLATFORM_DETAIL = "oa:platform:detail:";

    // ========== 分布式锁 ==========
    /** 任务创建锁前缀 */
    public static final String LOCK_TASK_CREATE = "lock:oa:task:create:";
    /** 任务更新锁前缀 */
    public static final String LOCK_TASK_UPDATE = "lock:oa:task:update:";
    /** 任务删除锁前缀 */
    public static final String LOCK_TASK_DELETE = "lock:oa:task:delete:";
    /** 项目创建锁前缀 */
    public static final String LOCK_PROJECT_CREATE = "lock:oa:project:create:";
    /** 会议创建锁前缀 */
    public static final String LOCK_MEETING_CREATE = "lock:oa:meeting:create:";
    /** 工单处理锁前缀 */
    public static final String LOCK_WORKORDER_HANDLE = "lock:oa:workorder:handle:";
    /** 服务创建锁前缀 */
    public static final String LOCK_SERVICE_CREATE = "lock:oa:service:create:";
    /** 服务更新锁前缀 */
    public static final String LOCK_SERVICE_UPDATE = "lock:oa:service:update:";
    /** 服务删除锁前缀 */
    public static final String LOCK_SERVICE_DELETE = "lock:oa:service:delete:";
    /** 服务分类创建锁前缀 */
    public static final String LOCK_SERVICE_CATEGORY_CREATE = "lock:oa:service:category:create:";
    /** 服务分类更新锁前缀 */
    public static final String LOCK_SERVICE_CATEGORY_UPDATE = "lock:oa:service:category:update:";
    /** 服务分类删除锁前缀 */
    public static final String LOCK_SERVICE_CATEGORY_DELETE = "lock:oa:service:category:delete:";
    /** 平台创建锁前缀 */
    public static final String LOCK_PLATFORM_CREATE = "lock:oa:platform:create:";
    /** 平台更新锁前缀 */
    public static final String LOCK_PLATFORM_UPDATE = "lock:oa:platform:update:";
    /** 平台删除锁前缀 */
    public static final String LOCK_PLATFORM_DELETE = "lock:oa:platform:delete:";
    /** 服务专题创建锁前缀 */
    public static final String LOCK_SERVICE_SPECIAL_CREATE = "lock:oa:special:service:create:";
    /** 服务专题更新锁前缀 */
    public static final String LOCK_SERVICE_SPECIAL_UPDATE = "lock:oa:special:service:update:";
    /** 服务专题删除锁前缀 */
    public static final String LOCK_SERVICE_SPECIAL_DELETE = "lock:oa:special:service:delete:";
    /** 办事专题创建锁前缀 */
    public static final String LOCK_WORK_SPECIAL_CREATE = "lock:oa:special:work:create:";
    /** 办事专题更新锁前缀 */
    public static final String LOCK_WORK_SPECIAL_UPDATE = "lock:oa:special:work:update:";
    /** 办事专题删除锁前缀 */
    public static final String LOCK_WORK_SPECIAL_DELETE = "lock:oa:special:work:delete:";

    // ========== 限流 ==========
    /** 任务接口限流key */
    public static final String RATE_LIMIT_TASK = "rate:oa:task";
    /** 项目接口限流key */
    public static final String RATE_LIMIT_PROJECT = "rate:oa:project";
    /** 会议接口限流key */
    public static final String RATE_LIMIT_MEETING = "rate:oa:meeting";
    /** 工单接口限流key */
    public static final String RATE_LIMIT_WORKORDER = "rate:oa:workorder";
    /** 服务/平台接口限流key */
    public static final String RATE_LIMIT_SERVICE = "rate:oa:service";
    /** 默认接口限流key(商品/表单模板等) */
    public static final String RATE_LIMIT_DEFAULT = "rate:oa:default";

    // ========== 任务状态 ==========
    public static final int TASK_STATUS_ALL = 0;
    public static final int TASK_STATUS_UNASSIGN = 1;
    public static final int TASK_STATUS_UNSTARTED = 2;
    public static final int TASK_STATUS_ONGOING = 3;
    public static final int TASK_STATUS_TIMEOUT = 4;
    public static final int TASK_STATUS_FINISHED = 5;
    public static final int TASK_STATUS_PAUSE = 9;

    // ========== 项目状态 ==========
    public static final String PROJECT_STATUS_PLANNING = "planning";
    public static final String PROJECT_STATUS_IN_PROGRESS = "inProgress";
    public static final String PROJECT_STATUS_COMPLETED = "completed";
    public static final String PROJECT_STATUS_SUSPENDED = "suspended";

    // ========== 会议状态 ==========
    public static final String MEETING_STATUS_SCHEDULED = "scheduled";
    public static final String MEETING_STATUS_IN_PROGRESS = "inProgress";
    public static final String MEETING_STATUS_COMPLETED = "completed";
    public static final String MEETING_STATUS_CANCELLED = "cancelled";

    // ========== 工单状态 ==========
    public static final String WORKORDER_STATUS_PENDING = "pending";
    public static final String WORKORDER_STATUS_PROCESSING = "processing";
    public static final String WORKORDER_STATUS_COMPLETED = "completed";
    public static final String WORKORDER_STATUS_CLOSED = "closed";

    // ========== 合同状态 ==========
    public static final String CONTRACT_STATUS_DRAFT = "draft";
    public static final String CONTRACT_STATUS_PENDING = "pending";
    public static final String CONTRACT_STATUS_APPROVED = "approved";
    public static final String CONTRACT_STATUS_SIGNED = "signed";
    public static final String CONTRACT_STATUS_EXPIRED = "expired";
    public static final String CONTRACT_STATUS_TERMINATED = "terminated";

    // ========== 专题类型 ==========
    public static final String TOPIC_TYPE_APPLICATION = "application";
    public static final String TOPIC_TYPE_WORK = "work";
    public static final String TOPIC_TYPE_SERVICE = "service";

    // ========== 专题状态 ==========
    public static final String TOPIC_STATUS_DRAFT = "draft";
    public static final String TOPIC_STATUS_PUBLISHED = "published";
    public static final String TOPIC_STATUS_ARCHIVED = "archived";

    // ========== 字典类型 ==========
    public static final String DICT_TYPE_TASK_STATUS = "oa_task_status";
    public static final String DICT_TYPE_TASK_TYPE = "oa_task_type";
    public static final String DICT_TYPE_TASK_EMERGENCY = "oa_task_emergency";
    public static final String DICT_TYPE_TASK_JOINTYPE = "oa_task_jointype";

    // ========== 印章业务类型 ==========
    public static final String STAMP_BUSINESS_CONTRACT = "contract";
    public static final String STAMP_BUSINESS_FLOW_INSTANCE = "flow_instance";
    public static final String STAMP_BUSINESS_ATTACHMENT = "attachment";

    // ========== 服务状态 ==========
    public static final int SERVICE_STATUS_DISABLED = 0;
    public static final int SERVICE_STATUS_ENABLED = 1;
    public static final int SERVICE_STATUS_PENDING = 2;

    // ========== 服务类型 ==========
    public static final String SERVICE_TYPE_SELF_BUILD = "self_build";
    public static final String SERVICE_TYPE_THIRD_PARTY = "third_party";
    public static final String SERVICE_TYPE_TEMPLATE = "template";

    // ========== 服务等级 ==========
    public static final String SERVICE_LEVEL_NORMAL = "normal";
    public static final String SERVICE_LEVEL_VIP = "vip";
    public static final String SERVICE_LEVEL_CORE = "core";

    // ========== 平台类型 ==========
    public static final String PLATFORM_TYPE_INTERNAL = "internal";
    public static final String PLATFORM_TYPE_EXTERNAL = "external";
    public static final String PLATFORM_TYPE_MIXED = "mixed";

    // ========== 平台等级 ==========
    public static final String PLATFORM_LEVEL_NORMAL = "normal";
    public static final String PLATFORM_LEVEL_IMPORTANT = "important";
    public static final String PLATFORM_LEVEL_CRITICAL = "critical";

    // ========== 部署方式 ==========
    public static final String DEPLOY_MODE_CLOUD = "cloud";
    public static final String DEPLOY_MODE_ON_PREMISE = "on-premise";
    public static final String DEPLOY_MODE_HYBRID = "hybrid";

    // ========== 环境类型 ==========
    public static final String ENV_TYPE_PRODUCTION = "production";
    public static final String ENV_TYPE_STAGING = "staging";
    public static final String ENV_TYPE_TEST = "test";
    public static final String ENV_TYPE_DEV = "dev";
}

package org.flowengine.dataquery.domain.constant;

/**
 * 数据查询系统的业务码与常量。
 *
 * <p>20261116-chenweihua：公开端不用 HTTP 401/403 表达业务状态 —— 公开页是免登录页面，
 * 401 会被前端请求层当成「令牌失效」直接清登录态并跳登录页，用户看到的是登录页而不是
 * 「查询次数已用完」。因此统一走 HTTP 200 + R.fail(code, msg)，前端按 code 决定提示与停留。
 *
 * <p>code 段位说明：本模块取 1001~1006，与系统级错误码（401/403/500）隔离。
 */
public final class DataQueryCodes {

    private DataQueryCodes() {
    }

    /** 查询次数已用完 */
    public static final int LIMIT_EXCEEDED = 1001;

    /** 已过查询截止时间 */
    public static final int EXPIRED = 1002;

    /** 该系统已停用 */
    public static final int DISABLED = 1003;

    /** 查询条件未填全 / 参数不合法 */
    public static final int BAD_REQUEST = 1004;

    /** 操作过于频繁 */
    public static final int TOO_FREQUENT = 1005;

    /** 该系统不允许匿名访问，需要登录 */
    public static final int LOGIN_REQUIRED = 1006;

    /** 已启用 */
    public static final String STATUS_ENABLED = "1";

    /** 已停用 */
    public static final String STATUS_DISABLED = "0";

    /** 匿名可查 */
    public static final String ANONYMOUS_ON = "1";

    /** 需登录 */
    public static final String ANONYMOUS_OFF = "0";

    /** match_key 拼接分隔符：不可见字符，避免与用户内容里的英文逗号等冲突 */
    public static final String MATCH_KEY_SEPARATOR = "\u0001";

    /** match_key 最大长度（与列 varchar(600) / btree 索引条目上限对齐） */
    public static final int MATCH_KEY_MAX_LENGTH = 600;

    /** 数据行上限（用户确认：超过 1 万行不允许上传） */
    public static final int MAX_DATA_ROWS = 10000;

    /**
     * 解析阶段允许读入的原始行数上限（数据行上限 + 表头/空行/尾部余量）。
     *
     * <p>20261116-chenweihua：上传的是任意表格，若不在解析阶段设上限，一个 500MB 的
     * xlsx 会先被整个读进内存再判断「超过 1 万行」—— 业务上要拒绝，进程先被撑爆。
     * 这里超过上限即停止保留行并明确报错，内存占用与行数上限挂钩。
     */
    public static final int MAX_SCAN_ROWS = MAX_DATA_ROWS + 5000;

    /** 上传文件体积上限（20MB）：10 万行以内的表格远小于此，超出基本是误传或畸形文件 */
    public static final long MAX_UPLOAD_BYTES = 20L * 1024 * 1024;

    /** 单个查询条件值的字符上限：超过则不可能是表格单元格的正常值，也避免日志被超长文本灌满 */
    public static final int MAX_CONDITION_VALUE_LENGTH = 500;

    /** 分页大小上限：列表/日志一次最多取 100 条，防止 pageSize 传 100000 把库拖垮 */
    public static final int MAX_PAGE_SIZE = 100;

    /** 单次查询返回行上限 */
    public static final int MAX_RESULT_ROWS = 500;

    /** 公开端同一 IP 每分钟查询次数上限 */
    public static final int RATE_LIMIT_PER_MINUTE = 10;

    // ---- 日志 outcome ----
    public static final String OUTCOME_SUCCESS = "success";
    public static final String OUTCOME_NO_MATCH = "no_match";
    public static final String OUTCOME_LIMIT_EXCEEDED = "limit_exceeded";
    public static final String OUTCOME_EXPIRED = "expired";
    public static final String OUTCOME_DISABLED = "disabled";
    public static final String OUTCOME_BAD_REQUEST = "bad_request";
    public static final String OUTCOME_TOO_FREQUENT = "too_frequent";
    public static final String OUTCOME_LOGIN_REQUIRED = "login_required";

    /** 次数主体：登录用户 */
    public static final String SUBJECT_USER = "user";

    /** 次数主体：匿名 IP */
    public static final String SUBJECT_IP = "ip";
}

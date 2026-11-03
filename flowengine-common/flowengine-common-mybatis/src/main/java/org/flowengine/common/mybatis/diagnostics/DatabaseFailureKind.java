package org.flowengine.common.mybatis.diagnostics;

/**
 * 数据库启动失败的分类。
 * <p>
 * 分这么细是因为修复动作完全不同：端口不通要「去启动数据库」，
 * 密码错要「改配置」，库不存在要「建库」，三类问题混成一句
 * "Failed to obtain JDBC Connection" 时，排查成本极高。
 */
public enum DatabaseFailureKind {

    /** TCP 连接被拒绝：数据库没启动，或端口/地址写错 */
    PORT_UNREACHABLE,

    /** 主机名解析不了 */
    HOST_UNKNOWN,

    /** 连接超时：网络不通、防火墙拦截，或数据库卡死 */
    TIMEOUT,

    /** 用户名/密码不对 */
    AUTH_FAILED,

    /** 连上了，但目标库不存在 */
    DATABASE_NOT_FOUND,

    /** TLS 协商失败（sslmode 与实际服务端不匹配） */
    SSL_MISMATCH,

    /** 连接都没拿到就超时了（连接池等不到可用连接） */
    POOL_TIMEOUT,

    /** JDBC 驱动不在 classpath 上 */
    DRIVER_MISSING,

    /** 已排除以上常见原因，请看原始堆栈 */
    UNKNOWN
}

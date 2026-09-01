package org.flowengine.common.redis.diagnostics;

/**
 * Redis 连接失败原因分类
 * <p>
 * 用于把 Redisson / Lettuce 抛出的晦涩异常翻译成人能看懂的原因。
 *
 * @author 陈伟华
 */
public enum RedisFailureKind {

    /** 目标地址的端口连不上：Redis 没启动、IP/端口写错、被防火墙拦了 */
    PORT_UNREACHABLE,

    /** 主机名解析不了：spring.data.redis.host 配错了 */
    HOST_UNKNOWN,

    /** 连上了但迟迟没响应：Redis 负载高、网络丢包、超时时间配太短 */
    TIMEOUT,

    /** Redis 服务端设了密码，但项目配置里没填密码 */
    AUTH_REQUIRED_NOT_PROVIDED,

    /** 项目填了密码，但和 Redis 服务端的 requirepass 不一致 */
    PASSWORD_WRONG,

    /** 项目填了密码，但 Redis 服务端根本没设密码 */
    PASSWORD_UNNECESSARY,

    /** Redis 处于保护模式，拒绝了外部连接 */
    PROTECTED_MODE,

    /** database 编号超出 Redis 实例允许的范围 */
    DB_OUT_OF_RANGE,

    /** Redis 连接数打满，本项目挤不进去 */
    MAX_CLIENTS,

    /** 连通性和密码都正常，失败原因需要看原始异常 */
    UNKNOWN
}

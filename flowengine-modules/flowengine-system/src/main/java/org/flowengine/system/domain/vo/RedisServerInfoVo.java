package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Redis 服务器信息 VO
 *
 * @author 陈伟华
 */
@Data
public class RedisServerInfoVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Redis 版本 */
    private String redisVersion;

    /** 运行模式（standalone/sentinel/cluster） */
    private String redisMode;

    /** TCP 端口 */
    private Long tcpPort;

    /** 客户端连接数 */
    private Long connectedClients;

    /** 运行时间（秒） */
    private Long uptimeInSeconds;

    /** 运行时间（天时分秒） */
    private String uptimeInDays;

    /** 内存使用量 */
    private String usedMemory;

    /** 内存使用峰值 */
    private String usedMemoryPeak;

    /** 内存使用率 */
    private String memUsage;

    /** CPU 使用率 */
    private String cpuUsage;

    /** 键数量 */
    private Long keyCount;

    /** 已使用内存峰值（人类可读） */
    private String usedMemoryPeakHuman;

    /** 已使用内存（人类可读） */
    private String usedMemoryHuman;

    /** 总内存（人类可读） */
    private String totalMemoryHuman;

    /** 内存碎片率 */
    private String memFragmentationRatio;

    /** 峰值连接数 */
    private Long maxclients;

    /** 最后同步时间 */
    private Long lastSyncTime;
}

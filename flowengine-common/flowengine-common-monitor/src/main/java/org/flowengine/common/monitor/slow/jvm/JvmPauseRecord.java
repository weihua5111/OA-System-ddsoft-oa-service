package org.flowengine.common.monitor.slow.jvm;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 单次 JVM GC 停顿记录（落库 + 查询共用）。
 *
 * <p>20261219-chenweihua：一次超阈值 GC 停顿对应一行，
 * 用于事后查证「零 SQL 也慢」的主机级 STW 停顿。
 */
@Data
@Accessors(chain = true)
public class JvmPauseRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** GC 名称（GarbageCollectorMXBean 名称） */
    private String gcName;

    /** GC 触发原因（GarbageCollectionNotificationInfo#getGcCause） */
    private String gcCause;

    /** 单次停顿耗时（ms，GcInfo#getDuration） */
    private long pauseMs;

    /** GC 前堆内存已用（MB） */
    private long heapBeforeMb;

    /** GC 后堆内存已用（MB） */
    private long heapAfterMb;

    /** GC 发生时刻 */
    private LocalDateTime createTime;
}

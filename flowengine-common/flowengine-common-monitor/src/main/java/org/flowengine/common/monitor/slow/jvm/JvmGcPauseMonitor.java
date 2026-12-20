package org.flowengine.common.monitor.slow.jvm;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GcInfo;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;

import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * JVM GC 停顿监听器。
 *
 * <p>20261219-chenweihua：通过 {@link NotificationEmitter#addNotificationListener}
 * 监听所有 {@link GarbageCollectorMXBean} 的 {@code jmx.memory.GC.*} 通知，
 * 从 {@link GarbageCollectionNotificationInfo} 取出单次停顿的
 * {@link GcInfo#getDuration()}、GC 名称、触发原因与时刻；只有停顿 ≥ 阈值才交给
 * {@link JvmPauseWriter} 异步入队。
 *
 * <p>监听器回调只做轻量解析与异步入队，任何异常都在内部吞掉，绝不影响 GC 通知分发线程。
 */
@Slf4j
public class JvmGcPauseMonitor {

    private final JvmPauseWriter writer;
    private final JvmPauseProperties properties;
    private final Set<String> heapPoolNames;
    private final List<Registration> registrations = new CopyOnWriteArrayList<>();

    public JvmGcPauseMonitor(JvmPauseWriter writer, JvmPauseProperties properties) {
        this(writer, properties, true);
    }

    /** autoRegister=false 供单测直接验证阈值/入队逻辑，不向真实 JVM 挂监听 */
    JvmGcPauseMonitor(JvmPauseWriter writer, JvmPauseProperties properties, boolean autoRegister) {
        this.writer = writer;
        this.properties = properties;
        this.heapPoolNames = resolveHeapPoolNames();
        if (autoRegister) {
            register();
        }
    }

    private void register() {
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (!(bean instanceof NotificationEmitter emitter)) {
                continue;
            }
            NotificationListener listener = this::onNotification;
            try {
                emitter.addNotificationListener(listener, null, null);
                registrations.add(new Registration(emitter, listener));
                log.info("[JVM停顿] 已挂载 GC 通知监听: {}", bean.getName());
            } catch (Exception e) {
                log.warn("[JVM停顿] 挂载 GC 通知监听失败 {}: {}", bean.getName(), e.getMessage());
            }
        }
    }

    private void onNotification(Notification notification, Object handback) {
        try {
            if (notification == null
                    || !GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType())) {
                return;
            }
            if (!(notification.getUserData() instanceof CompositeData compositeData)) {
                return;
            }
            GarbageCollectionNotificationInfo info = GarbageCollectionNotificationInfo.from(compositeData);
            GcInfo gcInfo = info.getGcInfo();
            if (gcInfo == null) {
                return;
            }
            long durationMs = Math.max(0L, gcInfo.getDuration());
            long heapBeforeMb = heapUsedMb(gcInfo.getMemoryUsageBeforeGc());
            long heapAfterMb = heapUsedMb(gcInfo.getMemoryUsageAfterGc());
            long timestamp = notification.getTimeStamp();
            LocalDateTime createTime = timestamp > 0
                    ? LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
                    : LocalDateTime.now();
            handleGc(info.getGcName(), info.getGcCause(), durationMs, heapBeforeMb, heapAfterMb, createTime);
        } catch (Exception e) {
            log.debug("[JVM停顿] 处理 GC 通知失败: {}", e.toString());
        }
    }

    /** 阈值判定并入队；低于阈值直接忽略 */
    void handleGc(String gcName, String gcCause, long durationMs,
                  long heapBeforeMb, long heapAfterMb, LocalDateTime createTime) {
        if (!properties.isEnabled() || durationMs < properties.getPauseThresholdMs()) {
            return;
        }
        try {
            JvmPauseRecord record = new JvmPauseRecord()
                    .setGcName(gcName)
                    .setGcCause(gcCause)
                    .setPauseMs(durationMs)
                    .setHeapBeforeMb(heapBeforeMb)
                    .setHeapAfterMb(heapAfterMb)
                    .setCreateTime(createTime == null ? LocalDateTime.now() : createTime);
            writer.enqueue(record);
            log.warn("[JVM停顿] 记录一次 GC 停顿 {}ms：gc={} cause={} heap={}MB→{}MB",
                    durationMs, gcName, gcCause, heapBeforeMb, heapAfterMb);
        } catch (Exception e) {
            log.warn("[JVM停顿] 记录失败（不影响业务）: {}", e.getMessage());
        }
    }

    /** 只统计堆内存池，避免把非堆池算进堆占用 */
    private long heapUsedMb(Map<String, MemoryUsage> usageMap) {
        if (usageMap == null || usageMap.isEmpty()) {
            return 0L;
        }
        long usedBytes = 0L;
        for (Map.Entry<String, MemoryUsage> entry : usageMap.entrySet()) {
            if (!heapPoolNames.isEmpty() && !heapPoolNames.contains(entry.getKey())) {
                continue;
            }
            if (entry.getValue() != null) {
                usedBytes += Math.max(entry.getValue().getUsed(), 0L);
            }
        }
        return usedBytes / 1024 / 1024;
    }

    private static Set<String> resolveHeapPoolNames() {
        Set<String> names = new HashSet<>();
        try {
            for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
                if (pool.getType() == MemoryType.HEAP) {
                    names.add(pool.getName());
                }
            }
        } catch (Exception e) {
            log.debug("[JVM停顿] 解析堆内存池名称失败: {}", e.toString());
        }
        return names;
    }

    @PreDestroy
    public void unregister() {
        for (Registration registration : registrations) {
            try {
                registration.emitter().removeNotificationListener(registration.listener());
            } catch (Exception e) {
                log.debug("[JVM停顿] 摘除 GC 通知监听失败: {}", e.toString());
            }
        }
        registrations.clear();
    }

    private record Registration(NotificationEmitter emitter, NotificationListener listener) {
    }
}

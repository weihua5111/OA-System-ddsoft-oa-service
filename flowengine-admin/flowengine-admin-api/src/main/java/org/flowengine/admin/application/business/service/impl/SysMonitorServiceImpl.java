package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.SysMonitorService;
import org.flowengine.admin.domain.model.business.entity.SysMonitorAlert;
import org.flowengine.admin.domain.model.business.entity.SysMonitorCleanupHistory;
import org.flowengine.admin.domain.model.business.entity.SysMonitorConfig;
import org.flowengine.admin.infrastructure.business.mapper.SysMonitorMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysMonitorServiceImpl implements SysMonitorService {

    private final SysMonitorMapper monitorMapper;

    @Override
    public SysMonitorConfig getConfig() {
        return monitorMapper.selectConfig();
    }

    @Override
    @Transactional
    public boolean saveConfig(SysMonitorConfig config) {
        return monitorMapper.saveConfig(config);
    }

    @Override
    public Map<String, Object> getSystemInfo() {
        Runtime runtime = Runtime.getRuntime();
        Map<String, Object> info = new HashMap<>();
        info.put("javaVersion", System.getProperty("java.version"));
        info.put("osName", System.getProperty("os.name"));
        info.put("osArch", System.getProperty("os.arch"));
        info.put("availableProcessors", runtime.availableProcessors());
        info.put("freeMemory", runtime.freeMemory() / 1024 / 1024);
        info.put("totalMemory", runtime.totalMemory() / 1024 / 1024);
        info.put("maxMemory", runtime.maxMemory() / 1024 / 1024);
        info.put("threadCount", Thread.activeCount());
        return info;
    }

    @Override
    public Map<String, Object> getResourceStats() {
        Runtime runtime = Runtime.getRuntime();
        long totalMem = runtime.totalMemory();
        long freeMem = runtime.freeMemory();
        long usedMem = totalMem - freeMem;
        long maxMem = runtime.maxMemory();
        Map<String, Object> stats = new HashMap<>();
        stats.put("threadCount", Thread.activeCount());
        stats.put("cpuCount", runtime.availableProcessors());
        stats.put("memoryUsed", usedMem / 1024 / 1024);
        stats.put("memoryMax", maxMem / 1024 / 1024);
        stats.put("memoryUsagePercent", String.format("%.1f", (double) usedMem / maxMem * 100));
        return stats;
    }

    @Override
    public List<SysMonitorCleanupHistory> getCleanupHistory() {
        return monitorMapper.selectCleanupHistory();
    }

    @Override
    public List<SysMonitorAlert> getAlerts() {
        return monitorMapper.selectAlerts();
    }

    @Override
    public List<SysMonitorAlert> getUnresolvedAlerts() {
        return monitorMapper.selectUnresolvedAlerts();
    }

    @Override
    @Transactional
    public boolean resolveAlert(Long id) {
        return monitorMapper.resolveAlert(id, "admin");
    }

    @Override
    @Transactional
    public boolean clearAllAlerts() {
        monitorMapper.clearAllAlerts();
        return true;
    }

    @Override
    // 20261129 P1 治理：原实现在事务内 System.gc() + sleep(2000)，长时间占用数据库连接。
    // 监控采样本身不需要事务，真正写历史的 recordCleanup 自带 @Transactional。
    public boolean triggerCleanup() {
        Runtime runtime = Runtime.getRuntime();
        int beforeThreads = Thread.activeCount();
        long beforeMem = runtime.totalMemory() - runtime.freeMemory();
        int afterThreads = Thread.activeCount();
        long afterMem = runtime.totalMemory() - runtime.freeMemory();
        return recordCleanup("MANUAL", beforeThreads, afterThreads, beforeMem, afterMem);
    }

    @Override
    @Transactional
    public boolean recordCleanup(String cleanupType, int beforeThreads, int afterThreads, long beforeMem, long afterMem) {
        SysMonitorCleanupHistory record = new SysMonitorCleanupHistory();
        record.setCleanupType(cleanupType);
        record.setBeforeThreadCount(beforeThreads);
        record.setAfterThreadCount(afterThreads);
        record.setCleanedCount(beforeThreads - afterThreads);
        record.setBeforeMemory(beforeMem);
        record.setAfterMemory(afterMem);
        record.setCleanedMemory(beforeMem - afterMem);
        record.setTriggerMethod("API");
        record.setStatus("0");
        return monitorMapper.saveCleanupHistory(record);
    }
}

package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua：P2-12 管理控制台 + P2-10 异常行为告警。
 * 总览/容量排行为只读聚合；异常告警基于 fe_file_record 检测短时批量删除/下载。
 */
@Slf4j
@Service
public class FileAdminService {

    /** 异常判定阈值：单用户近 1 小时删除/下载超过该数量即告警（推导：正常人工操作远低于此） */
    private static final int ANOMALY_THRESHOLD = 50;

    private final FileManagerRepository fileManagerRepository;
    private final FileRecordRepository fileRecordRepository;

    public FileAdminService(FileManagerRepository fileManagerRepository, FileRecordRepository fileRecordRepository) {
        this.fileManagerRepository = fileManagerRepository;
        this.fileRecordRepository = fileRecordRepository;
    }

    public Map<String, Object> overview() {
        Map<String, Object> result = new HashMap<>();
        result.put("storage", fileManagerRepository.selectStorageOverview());
        result.put("capacityTop", fileManagerRepository.selectCapacityByUser(20));
        return result;
    }

    public List<Map<String, Object>> capacityTop(int limit) {
        return fileManagerRepository.selectCapacityByUser(Math.min(Math.max(limit, 1), 100));
    }

    /**
     * P2-10 异常行为告警：近 1 小时内删除/下载次数超阈值的用户。
     * 返回 [{userId, delCount, downCount}]，供控制台告警面板展示。
     */
    public List<Map<String, Object>> anomalyAlerts() {
        return fileRecordRepository.selectBulkOperationAlerts(ANOMALY_THRESHOLD);
    }
}
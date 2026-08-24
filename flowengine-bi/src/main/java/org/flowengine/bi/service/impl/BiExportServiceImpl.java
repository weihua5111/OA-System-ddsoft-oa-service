package org.flowengine.bi.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.entity.BiExportTask;
import org.flowengine.bi.domain.vo.BiExportTaskVo;
import org.flowengine.bi.infrastructure.mapper.BiExportTaskMapper;
import org.flowengine.bi.service.BiExportService;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * BI导出服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BiExportServiceImpl implements BiExportService {

    private final BiExportTaskMapper exportTaskMapper;

    @Override
    public Map<String, Object> exportExcel(Map<String, Object> params) {
        Map<String, Object> result = new HashMap<>();
        result.put("fileName", "report_" + System.currentTimeMillis() + ".xlsx");
        result.put("rows", 100);
        result.put("createTime", new Date());
        return result;
    }

    @Override
    public Map<String, Object> exportPdf(Map<String, Object> params) {
        Map<String, Object> result = new HashMap<>();
        result.put("fileName", "report_" + System.currentTimeMillis() + ".pdf");
        result.put("pages", 10);
        result.put("createTime", new Date());
        return result;
    }

    @Override
    public Long exportAsync(Map<String, Object> params, Long userId, String userName) {
        BiExportTask task = new BiExportTask();
        task.setTaskName("导出任务_" + System.currentTimeMillis());
        task.setUserId(userId);
        task.setUserName(userName);
        task.setStatus(1);
        task.setExportType((String) params.getOrDefault("exportType", "EXCEL"));
        exportTaskMapper.insert(task);
        return task.getId();
    }

    @Override
    public BiExportTaskVo getTaskStatus(Long taskId) {
        BiExportTask task = exportTaskMapper.selectById(taskId);
        return convertToVo(task);
    }

    @Override
    public String downloadFile(Long taskId, Long userId) {
        BiExportTask task = exportTaskMapper.selectById(taskId);
        if (task == null) {
            return null;
        }
        if (task.getStatus() != 2) {
            return null;
        }
        if (!task.getUserId().equals(userId)) {
            return null;
        }
        return task.getFileName();
    }

    @Override
    public List<BiExportTaskVo> getExportHistory(Long userId, Integer pageNo, Integer pageSize) {
        List<BiExportTask> tasks = exportTaskMapper.selectByUserId(userId, pageNo, pageSize);
        return tasks.stream().map(this::convertToVo).collect(Collectors.toList());
    }

    @Override
    public void deleteTask(Long taskId, Long userId) {
        BiExportTask task = exportTaskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        if (!task.getUserId().equals(userId)) {
            return;
        }
        exportTaskMapper.deleteById(taskId);
    }

    @Override
    public void processAsyncExport(Long taskId) {
        log.info("Processing async export task: {}", taskId);
    }

    /**
     * 将实体转换为VO
     */
    private BiExportTaskVo convertToVo(BiExportTask task) {
        if (task == null) {
            return null;
        }
        BiExportTaskVo vo = new BiExportTaskVo();
        vo.setId(task.getId());
        vo.setTaskName(task.getTaskName());
        vo.setReportId(task.getReportId());
        vo.setExportType(task.getExportType());
        vo.setStatus(task.getStatus());
        vo.setFileName(task.getFileName());
        vo.setFileSize(task.getFileSize());
        vo.setUserId(task.getUserId());
        vo.setUserName(task.getUserName());
        if (task.getCreateTime() != null) {
            vo.setCreateTime(task.getCreateTime().toString());
        }
        if (task.getExpireTime() != null) {
            vo.setExpireTime(task.getExpireTime().toString());
        }
        vo.setErrorMsg(task.getErrorMsg());
        // 格式化状态文本
        if (task.getStatus() != null) {
            vo.setStatusText(switch (task.getStatus()) {
                case 1 -> "生成中";
                case 2 -> "成功";
                case 3 -> "失败";
                default -> "未知";
            });
        }
        // 格式化文件大小
        if (task.getFileSize() != null) {
            vo.setFileSizeText(formatFileSize(task.getFileSize()));
        }
        return vo;
    }

    /**
     * 格式化文件大小
     */
    private String formatFileSize(Long bytes) {
        if (bytes == null) {
            return "0 B";
        }
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.2f KB", bytes / 1024.0);
        } else if (bytes < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", bytes / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
        }
    }
}
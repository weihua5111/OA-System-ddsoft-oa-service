package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.AsyncTask;
import org.flowengine.filemanager.domain.model.filemanager.repository.AsyncTaskRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 高性能拆分：按业务域拆分Service，单类≤300行，单方法≤30行
 *
 * 2026-12-03：Mapper/PO 依赖改为 domain 端口，public 方法契约与 JSON 形状不变。
 */
@Slf4j
@Service
public class FeFileAsyncTaskService {

    private final AsyncTaskRepository asyncTaskRepository;

    public FeFileAsyncTaskService(AsyncTaskRepository asyncTaskRepository) {
        this.asyncTaskRepository = asyncTaskRepository;
    }

    /**
     */
    public String createAsyncTask(String taskType, String taskName, String params, String userId) {
        String taskId = IdUtil.fastSimpleUUID();
        Map<String, Object> task = new HashMap<>();
        task.put("taskId", taskId);
        task.put("taskType", taskType);
        task.put("taskName", taskName);
        task.put("status", "running");
        task.put("totalCount", 0);
        task.put("processedCount", 0);
        task.put("failedCount", 0);
        task.put("params", params);
        task.put("createBy", userId);
        task.put("createTime", LocalDateTime.now());
        task.put("startTime", LocalDateTime.now());
        asyncTaskRepository.insert(task);
        return taskId;
    }

    /**
     */
    public void updateTaskProgress(String taskId, int processed, int failed) {
        asyncTaskRepository.updateProgress(taskId, processed, failed);
    }

    /**
     */
    public void completeTask(String taskId, String result, String errorMsg) {
        String status = errorMsg != null ? "failed" : "success";
        asyncTaskRepository.updateStatus(taskId, status);
        asyncTaskRepository.updateProgress(taskId, 0, 0);
        if (errorMsg != null) {
            asyncTaskRepository.updateErrorMsg(taskId, errorMsg);
        }
    }

    /**
     */
    public AsyncTask findTask(String taskId) {
        return asyncTaskRepository.findTask(taskId);
    }
}

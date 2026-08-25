package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeAsyncTaskMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeAsyncTaskPO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 20260401-文件异步任务服务
 * 高性能拆分：按业务域拆分Service，单类≤300行，单方法≤30行
 */
@Slf4j
@Service
public class FeFileAsyncTaskService {

    private final FeAsyncTaskMapper asyncTaskMapper;

    public FeFileAsyncTaskService(FeAsyncTaskMapper asyncTaskMapper) {
        this.asyncTaskMapper = asyncTaskMapper;
    }

    /**
     * 20260401-创建异步任务
     */
    public String createAsyncTask(String taskType, String taskName, String params, String userId) {
        String taskId = IdUtil.fastSimpleUUID();
        FeAsyncTaskPO po = new FeAsyncTaskPO();
        po.setTaskId(taskId);
        po.setTaskType(taskType);
        po.setTaskName(taskName);
        po.setStatus("running");
        po.setTotalCount(0);
        po.setProcessedCount(0);
        po.setFailedCount(0);
        po.setParams(params);
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setStartTime(LocalDateTime.now());
        asyncTaskMapper.insert(po);
        return taskId;
    }

    /**
     * 20260401-更新任务进度
     */
    public void updateTaskProgress(String taskId, int processed, int failed) {
        asyncTaskMapper.updateProgress(taskId, processed, failed);
    }

    /**
     * 20260401-完成异步任务
     */
    public void completeTask(String taskId, String result, String errorMsg) {
        String status = errorMsg != null ? "failed" : "success";
        asyncTaskMapper.updateStatus(taskId, status);
        asyncTaskMapper.updateProgress(taskId, 0, 0);
        if (errorMsg != null) {
            asyncTaskMapper.updateErrorMsg(taskId, errorMsg);
        }
    }

    /**
     * 20260401-查询任务状态
     */
    public FeAsyncTaskPO findTask(String taskId) {
        return asyncTaskMapper.selectByTaskId(taskId);
    }
}
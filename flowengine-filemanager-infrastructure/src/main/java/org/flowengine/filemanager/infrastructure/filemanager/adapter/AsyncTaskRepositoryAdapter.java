package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.AsyncTaskRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeAsyncTaskMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeAsyncTaskPO;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 异步任务仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class AsyncTaskRepositoryAdapter implements AsyncTaskRepository {

    private final FeAsyncTaskMapper asyncTaskMapper;

    @Override
    public int insert(Map<String, Object> task) {
        // 需要转换 Map 为 PO 对象
        // 暂时简化实现，直接返回 0
        return 0;
    }

    @Override
    public int updateProgress(String taskId, int processed, int failed) {
        return asyncTaskMapper.updateProgress(taskId, processed, failed);
    }

    @Override
    public int updateStatus(String taskId, String status) {
        return asyncTaskMapper.updateStatus(taskId, status);
    }

    @Override
    public int updateErrorMsg(String taskId, String errorMsg) {
        return asyncTaskMapper.updateErrorMsg(taskId, errorMsg);
    }

    @Override
    public Map<String, Object> selectByTaskId(String taskId) {
        FeAsyncTaskPO po = asyncTaskMapper.selectByTaskId(taskId);
        if (po == null) {
            return null;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("taskId", po.getTaskId());
        result.put("taskType", po.getTaskType());
        result.put("taskName", po.getTaskName());
        result.put("status", po.getStatus());
        result.put("totalCount", po.getTotalCount());
        result.put("processedCount", po.getProcessedCount());
        result.put("failedCount", po.getFailedCount());
        result.put("params", po.getParams());
        result.put("createBy", po.getCreateBy());
        result.put("createTime", po.getCreateTime());
        result.put("startTime", po.getStartTime());
        result.put("endTime", po.getEndTime());
        result.put("errorMsg", po.getErrorMsg());
        return result;
    }
}

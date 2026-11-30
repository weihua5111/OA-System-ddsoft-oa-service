package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeAsyncTaskPO;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Controller
 * 简化实现：移除对FeAsyncDeleteService的直接依赖
 * 对应oa-jees…系统：FileManagerDeleteController
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/async")
public class FileAsyncTaskController {

    /** 任务存储（内存缓存） - 简化实现 */
    private static final Map<String, FeAsyncTaskPO> TASK_CACHE = new ConcurrentHashMap<>();

    /** 批量阈值：超过此数量使用异步删除 */
    private static final int BATCH_THRESHOLD = 10;

    public FileAsyncTaskController() {
    }

    /**
     * 适用于大量文件，立即返回任务ID，前端可轮询查询进度
     */
    @PostMapping("/delete")
    public R<Map<String, Object>> asyncDelete(@RequestBody Map<String, Object> params) {
        try {
            @SuppressWarnings("unchecked")
            List<Long> fileIds = (List<Long>) params.get("fileIds");

            if (fileIds == null || fileIds.isEmpty()) {
                return R.fail("文件ID不能为空");
            }

            String taskId = "task_" + System.currentTimeMillis();

            // 创建任务记录
            FeAsyncTaskPO task = new FeAsyncTaskPO();
            task.setTaskId(taskId);
            task.setStatus("pending");
            task.setTotalCount(fileIds.size());
            TASK_CACHE.put(taskId, task);

            Map<String, Object> result = new HashMap<>();
            result.put("taskId", taskId);
            result.put("message", "删除任务已创建，请查询进度");
            result.put("total", fileIds.size());

            return R.ok(result);
        } catch (Exception e) {
            log.error("创建删除任务失败", e);
            return R.fail("创建任务失败: " + e.getMessage());
        }
    }

    /**
     */
    @GetMapping("/progress")
    public R<Map<String, Object>> getProgress(@RequestParam String taskId) {
        try {
            FeAsyncTaskPO task = TASK_CACHE.get(taskId);
            if (task == null) {
                return R.fail("任务不存在");
            }

            Map<String, Object> result = new HashMap<>();
            result.put("taskId", task.getTaskId());
            result.put("status", task.getStatus());
            result.put("total", task.getTotalCount());
            result.put("processed", task.getProcessedCount());
            result.put("failed", task.getFailedCount());

            return R.ok(result);
        } catch (Exception e) {
            log.error("查询任务进度失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     */
    @PostMapping("/cancel")
    public R<Boolean> cancelTask(@RequestParam String taskId) {
        try {
            FeAsyncTaskPO task = TASK_CACHE.get(taskId);
            if (task == null) {
                return R.fail("任务不存在");
            }

            if ("pending".equals(task.getStatus()) || "processing".equals(task.getStatus())) {
                task.setStatus("cancelled");
                return R.ok(true);
            }
            return R.fail("任务无法取消");
        } catch (Exception e) {
            log.error("取消任务失败", e);
            return R.fail("取消失败: " + e.getMessage());
        }
    }

    /**
     */
    @GetMapping("/list")
    public R<List<FeAsyncTaskPO>> listTasks() {
        return R.ok(List.of());
    }
}
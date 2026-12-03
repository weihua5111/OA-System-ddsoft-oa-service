package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.application.filemanager.service.FeFileAsyncTaskService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.AsyncTask;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 高性能拆分：异步任务相关接口
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/task")
@SaCheckLogin
public class FileTaskController {

    private final FeFileAsyncTaskService asyncTaskService;

    public FileTaskController(FeFileAsyncTaskService asyncTaskService) {
        this.asyncTaskService = asyncTaskService;
    }

    @GetMapping("/status")
    public R<?> getTaskStatus(@RequestParam String taskId) {
        try {
            AsyncTask task = asyncTaskService.findTask(taskId);
            return R.ok(task);
        } catch (Exception e) {
            log.error("查询任务状态失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }
}

package org.flowengine.oaproject.controller.task;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskLogVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 任务操作日志Controller（B-P2-03）
 *
 * <p>审计级只读：仅列表/diff/导出，不提供删除接口。
 *
 */
@RestController
@RequestMapping("/oa/task/log")
@Validated
@SaCheckLogin
public class OaTaskLogController {

    private final OaTaskLogService logService;

    public OaTaskLogController(OaTaskLogService logService) {
        this.logService = logService;
    }

    /**
     * 分页查询操作日志。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_LOG)
    public R<?> list(@RequestParam(required = false) Long taskId,
                     @RequestParam(required = false) Long operatorId,
                     @RequestParam(required = false) String actionType,
                     @RequestParam(defaultValue = "1") long pageNo,
                     @RequestParam(defaultValue = "20") long pageSize) {
        IPage<OaTaskLogVO> page = logService.pageLog(taskId, operatorId, actionType, pageNo, pageSize);
        return R.ok(page);
    }

    /**
     * 查询某任务全部日志（按时间正序，可组装前后对比）。
     */
    @GetMapping("/task/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_LOG)
    public R<?> byTask(@PathVariable Long taskId) {
        List<OaTaskLogVO> list = logService.listByTask(taskId);
        return R.ok(list);
    }

    /**
     * 导出操作日志 CSV（含前后值 diff）。
     */
    @GetMapping("/export")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_LOG)
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Long taskId,
                                        @RequestParam(required = false) Long operatorId,
                                        @RequestParam(required = false) String actionType) {
        String csv = logService.exportCsv(taskId, operatorId, actionType);
        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=task_log.csv")
                .body(bytes);
    }
}
package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskAuditCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskAuditVO;
import org.flowengine.oaproject.task.application.service.OaTaskAuditService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA任务提交审计Controller（B-P1-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/audit")
@Validated
public class OaTaskAuditController extends OaTaskBaseController {

    private static final Logger log = LoggerFactory.getLogger(OaTaskAuditController.class);

    private final OaTaskAuditService auditService;

    public OaTaskAuditController(OaTaskAuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * 查询任务提交审计记录
     */
    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_AUDIT)
    public R<?> listByTask(@PathVariable Long taskId) {
        List<OaTaskAuditVO> list = auditService.listByTask(taskId);
        return R.ok(list);
    }

    /**
     * 查询审计详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_AUDIT)
    public R<?> detail(@PathVariable Long id) {
        return R.ok(auditService.detail(id));
    }

    /**
     * 提交审计（自动校验交付物 + 快照 + 轨迹留痕）
     */
    @PostMapping("/submit")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_AUDIT)
    @SaCheckPermission("task:audit:add")
    public R<?> submit(@RequestBody @Valid OaTaskAuditCreateDTO dto) {
        Long id = auditService.submit(dto, getCurrentUserId(), getCurrentUserUserName());
        return R.ok(id);
    }
}
package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskRelationCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRelationVO;
import org.flowengine.oaproject.task.application.service.OaTaskRelationService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 任务关联单据Controller（B-P4-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/relation")
@Validated
public class OaTaskRelationController extends OaTaskBaseController {

    private final OaTaskRelationService relationService;

    public OaTaskRelationController(OaTaskRelationService relationService) {
        this.relationService = relationService;
    }

    /**
     * 新增关联（任务/外部单据）。
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RELATION)
    @SaCheckPermission("task:relation:add")
    public R<Long> create(@RequestBody @Valid OaTaskRelationCreateDTO dto) {
        return R.ok(relationService.add(dto, getCurrentUserId()));
    }

    /**
     * 关联列表（含外部单据聚合）。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RELATION)
    public R<List<OaTaskRelationVO>> list(@RequestParam Long taskId) {
        return R.ok(relationService.list(taskId));
    }

    /**
     * 删除关联。
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RELATION)
    @SaCheckPermission("task:relation:remove")
    public R<Void> delete(@PathVariable Long id) {
        relationService.delete(id);
        return R.ok();
    }

    }
package org.flowengine.oaproject.controller.task;

import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.TaskPermScopeVO;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 任务权限Controller（B-P4-04：字段/评论可见范围、数据范围）
 *
 */
@RestController
@RequestMapping("/oa/task/perm")
@Validated
@SaCheckLogin
public class OaTaskPermController extends OaTaskBaseController {

    private final OaTaskPermService permService;

    public OaTaskPermController(OaTaskPermService permService) {
        this.permService = permService;
    }

    /**
     * 当前用户权限作用域（角色/数据范围/可见字段/评论范围）。
     */
    @GetMapping("/scope")
    public R<TaskPermScopeVO> scope() {
        return R.ok(permService.scopeOf(getCurrentUserId()));
    }

    /**
     * 判断某敏感字段对当前用户是否可见。
     */
    @GetMapping("/field/{field}")
    public R<Boolean> canViewField(@PathVariable String field) {
        return R.ok(permService.canViewField(getCurrentUserId(), field));
    }

    }
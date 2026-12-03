package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.application.info.service.InfoColumnService;
import org.flowengine.community.domain.model.info.aggregate.InfoClass;
import org.flowengine.community.domain.model.info.aggregate.InfoColumn;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 信息栏目/分类接口（栏目树查询 + 栏目分类维护）
 * <p>
 * 栏目查询为门户公开数据；维护操作（新增/编辑/删除）为管理端能力，
 * 鉴权由统一 Sa-Token 拦截/权限注解在网关或上游控制。
 *
 */
@RestController
@RequestMapping("/fe/info-c/column")
@SaCheckLogin
public class InfoColumnController {

    private final InfoColumnService columnService;

    public InfoColumnController(InfoColumnService columnService) {
        this.columnService = columnService;
    }

    /**
     * R2-C 审计 C-19：栏目/分类新增、编辑、删除为管理操作。
     * 模块内无已注册的 info:column:* 权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 栏目树（栏目 + 分类，门户左侧导航用）
     */
    @GetMapping("/tree")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> tree() {
        return R.ok(columnService.listColumns());
    }

    /**
     * 分类下拉选项（发布文章选分类用）
     */
    @GetMapping("/class-options")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> classOptions() {
        return R.ok(columnService.listClassOptions());
    }

    /**
     * 保存栏目（无ID新增，有ID编辑）
     */
    @PostMapping("/save")
    public R<Long> saveColumn(@RequestBody InfoColumn po) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护栏目");
        }
        return R.ok(columnService.saveColumn(po));
    }

    /**
     * 删除栏目
     */
    @PostMapping("/delete/{id}")
    public R<Void> deleteColumn(@PathVariable Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除栏目");
        }
        columnService.deleteColumn(id);
        return R.ok();
    }

    /**
     * 保存分类（无ID新增，有ID编辑）
     */
    @PostMapping("/class/save")
    public R<Long> saveClass(@RequestBody InfoClass po) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护分类");
        }
        return R.ok(columnService.saveClass(po));
    }

    /**
     * 删除分类
     */
    @PostMapping("/class/delete/{id}")
    public R<Void> deleteClass(@PathVariable Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除分类");
        }
        columnService.deleteClass(id);
        return R.ok();
    }
}
package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.vo.NewtabMyAppVo;
import org.flowengine.app.web.service.INewtabMyAppService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 我的应用Controller
 * 20260515-陈伟华-我的应用管理接口
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Tag(name = "我的应用管理", description = "我的应用：查询、收藏、取消收藏、置顶")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/my-app")
public class NewtabMyAppController {

    private final INewtabMyAppService myAppService;

    /**
     * 查询我的应用列表
     * 20260515-陈伟华-返回当前用户收藏的应用
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "查询我的应用", description = "返回当前用户收藏的应用")
    public R<List<NewtabMyAppVo>> list() {
        List<NewtabMyAppVo> list = myAppService.listMyApps();
        return R.ok(list);
    }

    /**
     * 收藏应用
     * 20260515-陈伟华-添加到我的应用
     */
    @SaCheckLogin
    @PostMapping("/collect")
    @Operation(summary = "收藏应用", description = "添加到我的应用")
    public R<Void> collect(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        boolean result = myAppService.collect(appId);
        return result ? R.ok() : R.fail("收藏失败");
    }

    /**
     * 取消收藏
     * 20260515-陈伟华-从我的应用移除
     */
    @SaCheckLogin
    @DeleteMapping("/uncollect")
    @Operation(summary = "取消收藏", description = "从我的应用移除")
    public R<Void> uncollect(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        boolean result = myAppService.uncollect(appId);
        return result ? R.ok() : R.fail("取消收藏失败");
    }

    /**
     * 检查是否已收藏
     * 20260515-陈伟华-判断应用是否在我的应用中
     */
    @SaCheckLogin
    @GetMapping("/is-collected")
    @Operation(summary = "检查是否已收藏", description = "判断应用是否在我的应用中")
    public R<Boolean> isCollected(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        boolean result = myAppService.isCollected(appId);
        return R.ok(result);
    }

    /**
     * 置顶应用
     * 20260515-陈伟华-将应用置顶显示
     */
    @SaCheckLogin
    @PutMapping("/set-top")
    @Operation(summary = "置顶应用", description = "将应用置顶显示")
    public R<Void> setTop(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        boolean result = myAppService.setTop(appId);
        return result ? R.ok() : R.fail("置顶失败");
    }

    /**
     * 取消置顶
     * 20260515-陈伟华-取消应用置顶
     */
    @SaCheckLogin
    @PutMapping("/cancel-top")
    @Operation(summary = "取消置顶", description = "取消应用置顶")
    public R<Void> cancelTop(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        boolean result = myAppService.cancelTop(appId);
        return result ? R.ok() : R.fail("取消置顶失败");
    }
}

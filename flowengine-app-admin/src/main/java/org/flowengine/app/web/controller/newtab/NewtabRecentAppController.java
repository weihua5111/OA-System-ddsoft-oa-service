package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.vo.NewtabRecentAppVo;
import org.flowengine.app.web.service.INewtabRecentAppService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 最近使用应用Controller
 * 20260515-陈伟华-最近使用应用管理接口
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Tag(name = "最近使用应用管理", description = "最近使用应用：查询、记录、清空")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/recent-app")
public class NewtabRecentAppController {

    private final INewtabRecentAppService recentAppService;

    /**
     * 查询最近使用应用列表
     * 20260515-陈伟华-按最后使用时间倒序返回
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "查询最近使用应用", description = "按最后使用时间倒序返回")
    public R<List<NewtabRecentAppVo>> list(
            @Parameter(description = "来源:pc/mobile") @RequestParam(required = false, defaultValue = "pc") String source,
            @Parameter(description = "返回数量限制") @RequestParam(required = false, defaultValue = "20") Integer limit) {
        List<NewtabRecentAppVo> list = recentAppService.listRecent(source, limit);
        return R.ok(list);
    }

    /**
     * 记录应用使用
     * 20260515-陈伟华-每次打开应用时调用
     */
    @SaCheckLogin
    @PostMapping("/record")
    @Operation(summary = "记录应用使用", description = "更新使用时间和次数")
    public R<Void> record(
            @Parameter(description = "应用ID") @RequestParam Long appId,
            @Parameter(description = "来源:pc/mobile") @RequestParam(required = false, defaultValue = "pc") String source) {
        boolean result = recentAppService.recordUse(appId, source);
        return result ? R.ok() : R.fail("记录失败");
    }

    /**
     * 清空最近使用
     * 20260515-陈伟华-清空当前用户的最近使用记录
     */
    @SaCheckLogin
    @DeleteMapping("/clear")
    @Operation(summary = "清空最近使用", description = "清空当前用户的最近使用记录")
    public R<Void> clear(
            @Parameter(description = "来源:pc/mobile") @RequestParam(required = false, defaultValue = "pc") String source) {
        boolean result = recentAppService.clear(source);
        return result ? R.ok() : R.fail("清空失败");
    }
}

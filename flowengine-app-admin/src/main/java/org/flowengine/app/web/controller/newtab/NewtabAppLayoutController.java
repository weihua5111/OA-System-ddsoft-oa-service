package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabAppLayoutBo;
import org.flowengine.app.web.domain.vo.NewtabAppLayoutAllVo;
import org.flowengine.app.web.domain.vo.NewtabAppLayoutVo;
import org.flowengine.app.web.service.INewtabAppLayoutService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 新标签页应用布局管理
 *
 */
@Slf4j
@Tag(name = "新标签页应用布局管理", description = "应用布局管理：获取、更新、清空布局")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/app-layout")
public class NewtabAppLayoutController {

    private final INewtabAppLayoutService layoutService;

    /**
     * 获取用户所有区域的布局
     */
    @SaCheckLogin
    @GetMapping("/get-all")
    @Operation(summary = "获取所有布局", description = "获取当前用户所有区域的布局数据")
    public R<NewtabAppLayoutAllVo> getAllLayout() {
        Long userId = getCurrentUserId();
        NewtabAppLayoutAllVo result = layoutService.getAllLayout(userId);
        return R.ok(result);
    }

    /**
     * 获取指定区域布局
     */
    @SaCheckLogin
    @GetMapping("/get-zone")
    @Operation(summary = "获取指定区域布局", description = "获取指定区域的布局数据")
    public R<NewtabAppLayoutVo> getZoneLayout(
            @Parameter(description = "区域标识") @RequestParam String zone) {
        Long userId = getCurrentUserId();
        NewtabAppLayoutVo result = layoutService.getZoneLayout(userId, zone);
        return R.ok(result);
    }

    /**
     * 更新指定区域布局
     */
    @SaCheckLogin
    @PutMapping("/update-zone")
    @Operation(summary = "更新指定区域布局", description = "更新指定区域的布局数据")
    public R<Void> updateZoneLayout(
            @Parameter(description = "区域标识") @RequestParam String zone,
            @Parameter(description = "布局数据") @RequestBody List<Map<String, Object>> layoutData) {
        Long userId = getCurrentUserId();
        boolean result = layoutService.updateZoneLayout(userId, zone, layoutData);
        return result ? R.ok("success") : R.fail("更新失败");
    }

    /**
     * 批量更新所有区域布局
     */
    @SaCheckLogin
    @PutMapping("/update-all")
    @Operation(summary = "批量更新所有布局", description = "批量更新用户所有区域的布局数据")
    public R<Void> updateAllLayout(@RequestBody NewtabAppLayoutBo bo) {
        Long userId = getCurrentUserId();
        boolean result = layoutService.updateAllLayout(userId, bo.getAllZones());
        return result ? R.ok("success") : R.fail("更新失败");
    }

    /**
     * 清空指定区域布局
     */
    @SaCheckLogin
    @DeleteMapping("/clear-zone")
    @Operation(summary = "清空指定区域布局", description = "清空指定区域的布局数据")
    public R<Void> clearZoneLayout(
            @Parameter(description = "区域标识") @RequestParam String zone) {
        Long userId = getCurrentUserId();
        boolean result = layoutService.clearZoneLayout(userId, zone);
        return result ? R.ok("success") : R.fail("清空失败");
    }

    /**
     * 清空用户所有布局
     */
    @SaCheckLogin
    @DeleteMapping("/clear-all")
    @Operation(summary = "清空所有布局", description = "清空用户所有区域的布局数据")
    public R<Void> clearAllLayout() {
        Long userId = getCurrentUserId();
        boolean result = layoutService.clearAllLayout(userId);
        return result ? R.ok("success") : R.fail("清空失败");
    }

    /**
     * 获取当前登录用户ID
     *
     * 不再静默降级为 0L。
     *
     * 原实现在异常分支返回 0L，于是「令牌失效 / 租户上下文异常」这类故障会
     * 变成一次成功的查询——读出 user_id=0 那行的布局，也就是别人机器上的布局
     * 被当成自己的返回给前端。故障被伪装成了正常结果，比直接报错更难排查。
     *
     * 本接口带 @SaCheckLogin，正常路径下 LoginHelper.getUserId() 必然可用；
     * 万一真取不到，宁可让请求失败，也不要返回一份来路不明的布局。
     */
    private Long getCurrentUserId() {
        Long userId = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("未获取到当前登录用户，无法读取应用布局");
        }
        return userId;
    }
}

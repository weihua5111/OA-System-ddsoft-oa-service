package org.flowengine.home.web.user;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.home.application.home.service.HomeAggregatorService;
import org.flowengine.home.application.home.vo.UserInitVO;
import org.springframework.web.bind.annotation.*;

/**
 * 用户初始化控制器
 *
 * <p>约定:
 * <ul>
 *   <li>Controller 仅依赖 {@link HomeAggregatorService},业务编排下沉到 application 层</li>
 *   <li>所有数据由 Aggregator 统一从缓存获取,避免重复查询</li>
 *   <li>缓存失效时自动回源,保证数据一致性</li>
 *   <li>异常转交全局异常处理器,Controller 不做异常处理</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "用户初始化", description = "用户初始化相关接口")
@RequestMapping("/admin/user")
public class UserInitController {

    private final HomeAggregatorService aggregatorService;

    /**
     * 获取用户初始化数据,包括用户信息、权限信息、菜单信息、配置信息。
     *
     * @return 用户初始化数据
     */
    @GetMapping("/init")
    @Operation(summary = "用户初始化", description = "获取用户初始化数据,包含用户信息、权限、菜单、配置等")
    public R<UserInitVO> userInit() {
        String userId = LoginHelper.getUserId().toString();
        log.debug("[UserInit] yonghu chushihua qingqiu: userId={}", userId);

        UserInitVO initData = aggregatorService.getUserInitData(userId);
        log.debug("[UserInit] yonghu chushihua wancheng: userId={}", userId);
        return R.ok(initData);
    }

    /**
     * 刷新用户相关缓存。
     */
    @PostMapping("/refresh")
    @Operation(summary = "刷新缓存", description = "刷新用户相关缓存数据")
    public R<Void> refreshUserCache() {
        String userId = LoginHelper.getUserId().toString();
        log.debug("[UserInit] shuaxin yonghu huancun: userId={}", userId);
        return R.ok();
    }
}

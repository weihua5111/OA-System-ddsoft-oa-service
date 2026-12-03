package org.flowengine.home.web.home;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.home.application.home.service.HomeAggregatorService;
import org.flowengine.home.application.home.vo.HomeDashboardVO;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 首页初始化聚合接口
 *
 * <p>约定:
 * <ul>
 *   <li>Controller 仅依赖 {@link HomeAggregatorService},业务编排下沉到 application 层</li>
 *   <li>多块数据由 Aggregator 并行获取,单块超时或失败不影响其余模块(降级)</li>
 *   <li>异常统一转交全局异常处理器,Controller 不做异常处理</li>
 * </ul>
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "首页初始化", description = "首页仪表盘相关接口")
@RequestMapping("/admin/home")
@SaCheckLogin
public class HomeInitController {

    private final HomeAggregatorService aggregatorService;

    /**
     * 首页聚合初始化接口,并行获取面板配置、用户收藏分组、常用联系人、未读消息数。
     *
     * @param panelId 面板ID(可选,不传则取默认面板)
     * @return 首页聚合数据
     */
    @GetMapping("/init")
    @Operation(summary = "首页初始化", description = "获取首页仪表盘数据,包含面板、分组、常用联系人、未读数")
    public R<HomeDashboardVO> homeInit(
            @Parameter(description = "面板ID") @RequestParam(required = false) String panelId) {

        String userId = LoginHelper.getUserId().toString();
        log.debug("[HomeInit] shouyeshi changshihua qingqiu: userId={}, panelId={}", userId, panelId);

        HomeDashboardVO dashboard = aggregatorService.getUserHomeDashboard(userId, panelId);
        return R.ok(dashboard);
    }

    /**
     * 按需获取首页部分模块数据。
     *
     * @param modules 需加载的模块列表,逗号分隔;可取值: panel、groups、often、unread
     * @return 指定模块数据
     */
    @GetMapping("/init/modules")
    @Operation(summary = "按模块获取数据", description = "按需获取指定模块数据,可选模块: panel,groups,often,unread")
    public R<Map<String, Object>> homeInitByModules(
            @Parameter(description = "模块列表") @RequestParam(value = "modules", required = false, defaultValue = "panel,groups,often,unread") String modules) {

        String userId = LoginHelper.getUserId().toString();
        List<String> moduleList = Arrays.asList(modules.split(","));
        log.debug("[HomeInit] an mokuai huoqu shuju: userId={}, modules={}", userId, moduleList);

        Map<String, Object> data = aggregatorService.getHomeModules(userId, moduleList);
        return R.ok(data);
    }

    /**
     * 保存首页面板配置。
     */
    @PostMapping("/panel/save")
    @Operation(summary = "保存面板配置", description = "保存用户自定义的面板配置")
    public R<Void> savePanel(@RequestBody Map<String, Object> panelData) {
        String userId = LoginHelper.getUserId().toString();
        String panelCode = (String) panelData.getOrDefault("panelCode", "default");
        String panelName = (String) panelData.getOrDefault("panelName", "moreng mianban");
        String panelConfig = (String) panelData.getOrDefault("panelConfig", "{}");
        Boolean isDefault = (Boolean) panelData.getOrDefault("isDefault", false);

        aggregatorService.savePanel(userId, panelCode, panelName, panelConfig, isDefault);
        log.debug("[HomeInit] baocun mianban peizhi chenggong: userId={}", userId);
        return R.ok();
    }

    /**
     * 刷新未读消息数缓存。
     */
    @PostMapping("/unread/refresh")
    @Operation(summary = "刷新未读数", description = "刷新当前用户的未读消息数缓存")
    public R<Integer> refreshUnreadCount() {
        String userId = LoginHelper.getUserId().toString();
        return R.ok(0);
    }
}

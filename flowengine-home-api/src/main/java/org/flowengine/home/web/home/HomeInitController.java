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

/**
 * 20260328-chenweihua-shouyeshi changzhilianghe kongzhiqi
 *
 * chonggou shuoming:
 * Controller bu zai zhijie chiyu duo ge ye wu Service, zhi zhuru HomeAggregatorService.
 * suo you ye wu bianpai xia chen dao Application ceng, baochi Controller jianjie.
 *
 * gaoxingneng sheji:
 * 1. bingxing chaxun zai HomeAggregatorServiceImpl zhong wancheng
 * 2. 10 miao chaoshi baohu, fangzhi dan ge man chaxun zusu
 * 3. dan ge mokuai shibai bu yingxiang qita mokuai (jiangji)
 * 4. huancun weidu xiaoxi shuliang
 *
 * yichang sheji:
 * - yichang junci chu li dou jiaofu dao HomeGlobalExceptionHandler
 * - Kongzhiqi bu zuoyong yichang chuli, baochi jianjie
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "shouyeshi chang", description = "shouyeshi changshihua zuhe kongzhiqi")
@RequestMapping("/admin/home")
public class HomeInitController {

    private final HomeAggregatorService aggregatorService;

    /**
     * 20260328-chenweihua-shouyeshi changshihua zuhe jiekou
     * bingxing huoqu:
     * 1. shouye mianban peizhi
     * 2. yonghu shoucang fenzu
     * 3. yonghu changyong lianxiren
     * 4. weidu xiaoxi shuliang
     *
     * @param panelId mianbanID (kexuan, zhiding shi huoqu teding mianban)
     * @return zuhe shuju
     */
    @GetMapping("/init")
    @Operation(summary = "shouyeshi changshihua", description = "huoqu shouye yibiao pan shuju, baohan mianban, fenzu, changyong lianxiren, weidu shu")
    public R<HomeDashboardVO> homeInit(
            @Parameter(description = "mianbanID") @RequestParam(required = false) String panelId) {

        String userId = LoginHelper.getUserId().toString();
        log.debug("[HomeInit] shouyeshi changshihua qingqiu: userId={}, panelId={}", userId, panelId);

        HomeDashboardVO dashboard = aggregatorService.getUserHomeDashboard(userId, panelId);
        return R.ok(dashboard);
    }

    /**
     * 20260328-chenweihua-anxu huoqu bufen mokuai shuju
     *
     * @param modules xuyao huoqu de mokuai, douhao fenge, kexuan zhi: panel,groups,often,unread
     * @return zhiding mokuai shuju
     */
    @GetMapping("/init/modules")
    @Operation(summary = "an mokuai huoqu shuju", description = "anxu huoqu zhiding mokuai shuju, kexuan: panel,groups,often,unread")
    public R<Map<String, Object>> homeInitByModules(
            @Parameter(description = "mokuai liebiao") @RequestParam(value = "modules", required = false, defaultValue = "panel,groups,often,unread") String modules) {

        String userId = LoginHelper.getUserId().toString();
        List<String> moduleList = Arrays.asList(modules.split(","));
        log.debug("[HomeInit] an mokuai huoqu shuju: userId={}, modules={}", userId, moduleList);

        Map<String, Object> data = aggregatorService.getHomeModules(userId, moduleList);
        return R.ok(data);
    }

    /**
     * 20260328-chenweihua-baocun shouye mianban peizhi
     */
    @PostMapping("/panel/save")
    @Operation(summary = "baocun mianban peizhi", description = "baocun yonghu zidingyi de mianban peizhi")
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
     * 20260328-chenweihua-shuaxin weidu xiaoxi shu huancun
     */
    @PostMapping("/unread/refresh")
    @Operation(summary = "shuaxin weidu shu", description = "shuaxin dangqian yonghu de weidu xiaoxi shu huancun")
    public R<Integer> refreshUnreadCount() {
        String userId = LoginHelper.getUserId().toString();
        return R.ok(0);
    }
}

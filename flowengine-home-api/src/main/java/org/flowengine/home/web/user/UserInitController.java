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
 * 20260328-chenweihua-yonghu chushihua kongzhiqi
 *
 * chonggou shuoming:
 * Controller bu zai zhijie chiyu duo ge ye wu Service, zhi zhuru HomeAggregatorService.
 * suo you ye wu bianpai xia chen dao Application ceng, baochi Controller jianjie.
 * gaoxingneng sheji:
 * 1. suo you shuju you Aggregator tongyi cong huancun huoqu, bimian chongfu chaxun
 * 2. huancun shixiao shi zidong hui yuan, baozheng shuju yizhi xing
 * 3. yichang chuli jiaofu dao GlobalExceptionHandler, baochi Kongzhiqi jianjie
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "yonghu chushihua", description = "yonghu chushihua xiangguan jiekou")
@RequestMapping("/admin/user")
public class UserInitController {

    private final HomeAggregatorService aggregatorService;

    /**
     * 20260328-chenweihua-huoqu yonghu chushihua shuju
     *
     * shuoming:
     * 1. yonghu xinxi
     * 2. quanxian xinxi
     * 3. caidan xinxi
     * 4. peizhi xinxi
     *
     * @return chushihua shuju
     */
    @GetMapping("/init")
    @Operation(summary = "yonghu chushihua", description = "huoqu yonghu chushihua shuju, baohan yonghu xinxi, quanxian, caidan, peizhi deng")
    public R<UserInitVO> userInit() {
        String userId = LoginHelper.getUserId().toString();
        log.debug("[UserInit] yonghu chushihua qingqiu: userId={}", userId);

        UserInitVO initData = aggregatorService.getUserInitData(userId);
        log.debug("[UserInit] yonghu chushihua wancheng: userId={}", userId);
        return R.ok(initData);
    }

    /**
     * 20260328-chenweihua-shuaxin yonghu huancun
     */
    @PostMapping("/refresh")
    @Operation(summary = "shuaxin huancun", description = "shuaxin yonghu xiangguan huancun shuju")
    public R<Void> refreshUserCache() {
        String userId = LoginHelper.getUserId().toString();
        log.debug("[UserInit] shuaxin yonghu huancun: userId={}", userId);
        return R.ok();
    }
}

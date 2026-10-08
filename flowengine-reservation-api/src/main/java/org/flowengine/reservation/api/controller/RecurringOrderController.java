package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.application.cmd.RecurringSubmitCmd;
import org.flowengine.reservation.application.service.OrderApplicationService;
import org.flowengine.reservation.api.vo.RecurringSubmitResultVO;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


/**
 * 周期预约接口。
 * 20261007-chenweihua：手册 §1.4 冻结 {@code POST /reservation/recurring/submit}，返回子单 id 列表。
 *
 * <p>单开一个控制器而不是塞进 OrderController，是因为它的前缀不同（{@code /reservation/recurring}）。
 * 用类级 {@code @RequestMapping("/reservation")} 加方法级长路径也能实现，
 * 但那样会让「这个类到底管哪几个前缀」需要逐方法去看，接口多了之后没人能一眼说清。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/recurring")
@RequiredArgsConstructor
public class RecurringOrderController {

    private final OrderApplicationService orderService;

    /**
     * 提交周期预约。
     *
     * @param cmd 周期预约入参
     * @return 成功子单列表 + 被跳过期次及原因
     */
    @SaCheckPermission("reservation:order:add")
    @PostMapping("/submit")
    public R<RecurringSubmitResultVO> submit(@RequestBody RecurringSubmitCmd cmd) {
        return R.ok(orderService.submitRecurring(cmd));
    }
}

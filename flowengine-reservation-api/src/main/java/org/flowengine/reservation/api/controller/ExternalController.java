package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.ExternalOrderVO;
import org.flowengine.reservation.application.cmd.ExternalApplyCmd;
import org.flowengine.reservation.application.service.ExternalApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 外部人员接口（免登）。
 * 20261007-chenweihua：手册 §1.4 冻结 {@code /reservation/external/**}，权限「匿名」。
 *
 * <p><b>{@code @SaIgnore} 是硬性要求</b>：外部人员（访客、应聘者、活动参加人）
 * 没有系统账号，要求登录等于这条业务线不存在。身份由「手机号 + 短信验证码」在
 * 接口内部自行确认，因此本类的三个入口都不依赖登录态。
 *
 * <p>免登接口的越权风险靠三点兜住：一是<b>查询必须携带登录令牌</b>（20261007-chenweihua 由可选收紧为必填，
 * 否则输入任意手机号即可拉到他人全部预约——手机号可枚举，属于越权遍历）；
 * 二是只返回该手机号名下的单；三是出参结构本身不含任何内部信息（部门、派单人、内部备注）。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/external")
@RequiredArgsConstructor
public class ExternalController {

    private final ExternalApplicationService externalService;

    /**
     * 发送验证码。
     *
     * @param mobile 手机号
     */
    @SaIgnore
    @PostMapping("/send-code")
    public R<Void> sendCode(@RequestParam String mobile) {
        externalService.sendCode(mobile);
        return R.ok("验证码已发送，请查看短信", null);
    }

    /**
     * 验证码登录。
     *
     * @param mobile 手机号
     * @param code   验证码
     * @return 免登令牌
     */
    @SaIgnore
    @PostMapping("/login")
    public R<String> login(@RequestParam String mobile, @RequestParam String code) {
        return R.ok("登录成功", externalService.login(mobile, code));
    }

    /**
     * 查我的预约。
     *
     * @param mobile 手机号
     * @param token  登录令牌，必填（20261007-chenweihua：由可选改必填，堵住手机号枚举越权）
     * @return 订单列表
     */
    @SaIgnore
    @GetMapping("/orders")
    public R<List<ExternalOrderVO>> orders(@RequestParam String mobile,
                                           @RequestParam String token) {
        return R.ok(externalService.orders(mobile, token));
    }

    /**
     * 外部人员提交预约。
     *
     * @param cmd 外部预约入参
     * @return 订单主键
     */
    @SaIgnore
    @PostMapping("/apply")
    public R<String> apply(@RequestBody ExternalApplyCmd cmd) {
        return R.ok("预约提交成功", externalService.apply(cmd));
    }
}

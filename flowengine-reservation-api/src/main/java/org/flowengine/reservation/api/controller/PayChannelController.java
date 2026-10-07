package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.api.vo.PayChannelVO;
import org.flowengine.reservation.application.service.PayChannelApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvPayChannel;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 支付渠道配置接口。
 * 20261007-chenweihua：P2-26。
 *
 * <p><b>所有出参一律是 {@link PayChannelVO}，不返回 {@link FeRsvPayChannel}</b>：
 * 实体带明文敏感字段（TypeHandler 已解密），直接返回等于把商户号与证书路径
 * 送到浏览器。VO 里连字段都不存在，脱敏不依赖「记得调用方自觉」。
 *
 * <p>入参用 {@link FeRsvPayChannel} 承接：它就是带 TypeHandler 注解的实体，
 * 另建一个入参 DTO 只是把同样的字段抄第二遍，且新增字段时必然漏抄。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/pay-channel")
@RequiredArgsConstructor
public class PayChannelController {

    private final PayChannelApplicationService payChannelService;

    /**
     * 分页查渠道。
     *
     * <p>权限是 list 而不是 query：这条接口虽然已脱敏，
     * 但仍会暴露「本机构配了哪些支付渠道、各自优先级多少」，
     * 属于内部经营信息，不该对普通查询权限开放。
     */
    @SaCheckPermission("reservation:config:payChannel:list")
    @GetMapping("/page")
    public R<PageResultVO<PayChannelVO>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                              @RequestParam(defaultValue = "20") Integer pageSize,
                                              @RequestParam(required = false) String channel,
                                              @RequestParam(required = false) String enabled,
                                              @RequestParam(required = false) String keyword) {
        return R.ok(payChannelService.page(pageNum, pageSize, channel, enabled, keyword));
    }

    /**
     * 查单个渠道。
     *
     * <p>不存在时返回 fail 而不是 {@code R.ok(null)}：编辑页拿到 null 时无法区分
     * 「渠道不存在」与「存在但某字段为空」，会渲染成一片空白而不是明确报错。
     * 与 {@code RecurringTemplateController} 的守卫口径保持一致。
     */
    @SaCheckPermission("reservation:config:payChannel:query")
    @GetMapping("/{id}")
    public R<PayChannelVO> get(@PathVariable Long id) {
        PayChannelVO vo = payChannelService.get(id);
        if (vo == null) {
            return R.fail("支付渠道不存在或已删除");
        }
        return R.ok(vo);
    }

    /** 启用渠道列表，供下单页挑选渠道 */
    @SaCheckPermission("reservation:config:payChannel:query")
    @GetMapping("/enabled")
    public R<List<PayChannelVO>> listEnabled(@RequestParam(required = false) String channel) {
        return R.ok(channel == null || channel.isBlank()
                ? payChannelService.listEnabled()
                : payChannelService.listEnabledByChannel(channel));
    }

    @SaCheckPermission("reservation:config:payChannel:add")
    @PostMapping
    public R<Long> create(@RequestBody FeRsvPayChannel channel) {
        return R.ok(payChannelService.create(channel));
    }

    /**
     * 编辑渠道。
     *
     * <p>入参里敏感字段留空表示「不改」，由应用服务沿用库中原值——
     * 编辑页拿到的是掩码而不是明文，前端无从判断「没传」与「清空」的区别，
     * 所以清空要走显式动作而不是靠字段缺席。
     */
    @SaCheckPermission("reservation:config:payChannel:edit")
    @PutMapping
    public R<Integer> update(@RequestBody FeRsvPayChannel channel) {
        return R.ok(payChannelService.update(channel));
    }

    /**
     * 逻辑删除渠道。
     *
     * <p>影响行数为 0 时明确报错而不是把 0 当成功返回：删一条不存在的记录返回
     * 「删除成功」，用户会以为渠道已下线而重新配一遍，实际库里那条还在、
     * 还参与支付渠道挑选。
     */
    @SaCheckPermission("reservation:config:payChannel:remove")
    @DeleteMapping("/{id}")
    public R<Integer> delete(@PathVariable Long id) {
        int affected = payChannelService.delete(id);
        if (affected == 0) {
            return R.fail("支付渠道不存在或已删除");
        }
        return R.ok(affected);
    }
}

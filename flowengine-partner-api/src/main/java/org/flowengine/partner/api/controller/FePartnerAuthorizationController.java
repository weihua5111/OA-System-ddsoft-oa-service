package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerAuthReasonCmd;
import org.flowengine.partner.application.cmd.PartnerAuthRenewalCmd;
import org.flowengine.partner.application.cmd.PartnerAuthRenewalReviewCmd;
import org.flowengine.partner.application.cmd.PartnerAuthorizationCmd;
import org.flowengine.partner.application.cmd.PartnerChannelOrderCmd;
import org.flowengine.partner.application.cmd.PartnerChannelOrderSettleCmd;
import org.flowengine.partner.application.dto.PartnerAuthHealthDTO;
import org.flowengine.partner.application.service.FePartnerAuthorizationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerAuthRenewal;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.query.FePartnerAuthorizationQuery;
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
 * 经销授权专项族接口（契约 03 卷 §3.2，路径前缀 /partner/authorization）。
 * 20261116-chenweihua：00 卷 §12.3 同名消解——本专项族承接全部 /partner/authorization/* 路径
 * （含通用 CRUD），A.32 桥接投影不单独建控制器。list 直接返回 TableDataInfo（顶层 rows）；
 * id 路径按 String 接收经 PartnerIds 转 Long。动作类端点返回 R.ok(成功文案)（msg 字段）。
 * 权限复用迁移 29 五点：renewal/order→add，renewal/review、状态动作、order/settle→edit，
 * health→list，{id}/renewals→query。
 */
@Slf4j
@RestController("partnerAuthorizationController")
@RequestMapping("/partner/authorization")
@RequiredArgsConstructor
public class FePartnerAuthorizationController {

    private final FePartnerAuthorizationService authorizationService;

    @SaCheckPermission("partner:authorization:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerAuthorization> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerAuthorizationQuery query) {
        PageResult<FePartnerAuthorization> result = authorizationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:authorization:query")
    @GetMapping("/{id}")
    public R<FePartnerAuthorization> detail(@PathVariable String id) {
        return R.ok(authorizationService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:authorization:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerAuthorizationCmd cmd) {
        return R.ok("操作成功", String.valueOf(authorizationService.create(cmd)));
    }

    @SaCheckPermission("partner:authorization:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerAuthorizationCmd cmd) {
        authorizationService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:authorization:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        authorizationService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 指定授权的续期申请列表（applied_at DESC） */
    @SaCheckPermission("partner:authorization:query")
    @GetMapping("/{id}/renewals")
    public R<List<FePartnerAuthRenewal>> renewals(@PathVariable String id) {
        return R.ok(authorizationService.renewals(PartnerIds.parse(id)));
    }

    /** 续期申请：{ authId, newValidTo, reason } */
    @SaCheckPermission("partner:authorization:add")
    @PostMapping("/renewal")
    public R<Void> applyRenewal(@RequestBody PartnerAuthRenewalCmd cmd) {
        return R.ok(authorizationService.applyRenewal(cmd));
    }

    /** 续期审核：{ renewalId, approved, reviewer, opinion }，复核人≠申请人 */
    @SaCheckPermission("partner:authorization:edit")
    @PostMapping("/renewal/review")
    public R<Void> reviewRenewal(@RequestBody PartnerAuthRenewalReviewCmd cmd) {
        return R.ok(authorizationService.reviewRenewal(cmd));
    }

    /** 暂停授权：{ id, reason } */
    @SaCheckPermission("partner:authorization:edit")
    @PostMapping("/suspend")
    public R<Void> suspend(@RequestBody PartnerAuthReasonCmd cmd) {
        return R.ok(authorizationService.suspend(cmd));
    }

    /** 解除暂停：{ id }，已过期则置 expired 并提示走续期 */
    @SaCheckPermission("partner:authorization:edit")
    @PostMapping("/resume")
    public R<Void> resume(@RequestBody PartnerAuthReasonCmd cmd) {
        return R.ok(authorizationService.resume(cmd));
    }

    /** 终止授权：{ id, reason } */
    @SaCheckPermission("partner:authorization:edit")
    @PostMapping("/terminate")
    public R<Void> terminate(@RequestBody PartnerAuthReasonCmd cmd) {
        return R.ok(authorizationService.terminate(cmd));
    }

    /** 渠道下单：{ partnerId, region, line, amount }，checkOrder 全套校验 + 额度占用 */
    @SaCheckPermission("partner:authorization:add")
    @PostMapping("/order")
    public R<Void> placeOrder(@RequestBody PartnerChannelOrderCmd cmd) {
        return R.ok(authorizationService.placeOrder(cmd));
    }

    /** 渠道订单结清：{ id }，释放额度 */
    @SaCheckPermission("partner:authorization:edit")
    @PostMapping("/order/settle")
    public R<Void> settleOrder(@RequestBody PartnerChannelOrderSettleCmd cmd) {
        return R.ok(authorizationService.settleOrder(cmd));
    }

    /** 授权健康结论（后端算，只输出有异常的授权，5 判定） */
    @SaCheckPermission("partner:authorization:list")
    @GetMapping("/health")
    public R<List<PartnerAuthHealthDTO>> health(@RequestParam(required = false) String scope) {
        return R.ok(authorizationService.health(scope));
    }
}
package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrOfferCmd;
import org.flowengine.hr.application.talent.query.HrOfferQuery;
import org.flowengine.hr.application.talent.service.HrOfferApplicationService;
import org.flowengine.hr.application.talent.service.OfferEffectService;
import org.flowengine.hr.application.talent.vo.HrOfferVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 录用 Offer 接口（B3 招聘绩效培训域资源 offer）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:rec:* 3 码，T1 登记 menu_id 12440-12442）：
 * 读 hr:rec:view / 写 hr:rec:edit（offer.vue 页面级 REC_VIEW 守卫+写入口 REC_EDIT）。
 * B3-T5 补动作端点：accept/deposit（hr:rec:approve，联动归 OfferEffectService）+
 * action（submit 复核 hr:rec:edit，approve/back 复核 hr:rec:approve——R1 裁决对齐
 * offer.vue actionDenied needApprove=approve||back，照 B0 单据 action 先例）。
 * 薪资字段级掩码（R49）归服务层 HrOfferVo（PermissionService 判定 SALARY_VIEW），本层透传 VO。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrOfferController")
@RequestMapping("/hr/offer")
@RequiredArgsConstructor
public class HrOfferController {

    private final HrOfferApplicationService offerService;
    private final OfferEffectService offerEffectService;

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/list")
    public TableDataInfo<HrOfferVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                         @RequestParam(defaultValue = "10") int pageSize,
                                         HrOfferQuery query) {
        PageResult<HrOfferVo> result = offerService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/{id}")
    public R<HrOfferVo> detail(@PathVariable String id) {
        return R.ok(offerService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PostMapping
    public R<String> create(@RequestBody HrOfferCmd cmd) {
        return R.ok("操作成功", String.valueOf(offerService.create(cmd)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrOfferCmd cmd) {
        offerService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:rec:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        offerService.remove(HrIds.parseList(ids));
        return R.ok();
    }

    /** 接受 Offer（sent→accepted + 入职投影；过期自动转 expired + 人才沉淀；accepted 幂等），hr:rec:approve */
    @SaCheckPermission("hr:rec:approve")
    @PostMapping("/{id}/accept")
    public R<OfferEffectService.AcceptResult> accept(@PathVariable String id) {
        return R.ok(offerEffectService.accept(HrIds.parse(id)));
    }

    /** 拒绝/过期沉淀人才库（reason=rejected/expired），hr:rec:approve */
    @SaCheckPermission("hr:rec:approve")
    @PostMapping("/{id}/deposit")
    public R<Void> deposit(@PathVariable String id, @RequestParam String reason) {
        offerEffectService.deposit(HrIds.parse(id), reason);
        return R.ok();
    }

    /**
     * 状态标记（submit/approve/back，offer.vue OFFER_TRANSITIONS 非联动段）。
     * R31：写入口顶部独立复核权限——approve/back 用 hr:rec:approve（offer.vue actionDenied
     * needApprove=approve||back，R1 裁决对齐），submit 用 hr:rec:edit；
     * accept/reject/expire 带联动走专用端点，本端点拒绝。
     */
    @PostMapping("/{id}/action")
    public R<Void> action(@PathVariable String id, @RequestParam String action) {
        if ("approve".equals(action) || "back".equals(action)) {
            StpUtil.checkPermission("hr:rec:approve");
        } else {
            StpUtil.checkPermission("hr:rec:edit");
        }
        offerEffectService.mark(HrIds.parse(id), action);
        return R.ok();
    }
}

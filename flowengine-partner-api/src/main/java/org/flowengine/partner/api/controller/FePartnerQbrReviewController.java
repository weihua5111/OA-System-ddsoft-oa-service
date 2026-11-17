package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerQbrItemCmd;
import org.flowengine.partner.application.cmd.PartnerQbrPublishCmd;
import org.flowengine.partner.application.cmd.PartnerQbrReviewCmd;
import org.flowengine.partner.application.service.FePartnerQbrReviewService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerQbrReview;
import org.flowengine.partner.domain.query.FePartnerQbrReviewQuery;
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
 * 伙伴 QBR 季度业务评审接口（契约 01 卷资源 qbrReview，owner 档子资源）。
 * 20261116-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 *
 * <p>路径用契约通用桥接名 /partner/qbrReview；权限点 partner:qbr-review:* 见迁移 27
 * （menu 12086~12092），改进项/发布分别用专用 partner:qbr-review:item / :publish。
 * create 强制 draft/items=[]；PUT 接受 items（demo 现行经 PUT 桥接，§1.8 注 6 接线阶段改前端）。
 */
@Slf4j
@RestController("partnerQbrReviewController")
@RequestMapping("/partner/qbrReview")
@RequiredArgsConstructor
public class FePartnerQbrReviewController {

    private final FePartnerQbrReviewService qbrReviewService;

    @SaCheckPermission("partner:qbr-review:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerQbrReview> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerQbrReviewQuery query) {
        PageResult<FePartnerQbrReview> result = qbrReviewService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:qbr-review:query")
    @GetMapping("/{id}")
    public R<FePartnerQbrReview> detail(@PathVariable String id) {
        return R.ok(qbrReviewService.detail(PartnerIds.parse(id)));
    }

    /** 创建 QBR 评审：成功文案契约固定「QBR 评审已创建」，data 仍回 id 供前端回填 */
    @SaCheckPermission("partner:qbr-review:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerQbrReviewCmd cmd) {
        return R.ok("QBR 评审已创建", String.valueOf(qbrReviewService.create(cmd)));
    }

    @SaCheckPermission("partner:qbr-review:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerQbrReviewCmd cmd) {
        qbrReviewService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:qbr-review:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        qbrReviewService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 保存改进项（契约 01 卷 §1.3）：{ qbrId, item }，按 item.id upsert */
    @SaCheckPermission("partner:qbr-review:item")
    @PostMapping("/item")
    public R<Void> saveItem(@RequestBody PartnerQbrItemCmd cmd) {
        qbrReviewService.saveItem(cmd);
        return R.okMsg("改进项已保存");
    }

    /** 发布 QBR（契约 01 卷 §1.3）：{ id }，置 published 无状态守卫 */
    @SaCheckPermission("partner:qbr-review:publish")
    @PostMapping("/publish")
    public R<Void> publish(@RequestBody PartnerQbrPublishCmd cmd) {
        qbrReviewService.publish(cmd);
        return R.okMsg("QBR 已发布并同步伙伴门户");
    }
}
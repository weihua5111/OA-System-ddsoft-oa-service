package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerFollowCmd;
import org.flowengine.partner.application.service.FePartnerFollowService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerFollow;
import org.flowengine.partner.domain.query.FePartnerFollowQuery;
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
 * 伙伴跟进记录接口（契约 01 卷资源 follow，owner 档子资源）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 * POST 附加校验（跟进方式枚举 / 内容必填）在服务层，契约 01 卷 §1.3。
 */
@Slf4j
@RestController("partnerFollowController")
@RequestMapping("/partner/follow")
@RequiredArgsConstructor
public class FePartnerFollowController {

    private final FePartnerFollowService followService;

    @SaCheckPermission("partner:follow:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerFollow> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               FePartnerFollowQuery query) {
        PageResult<FePartnerFollow> result = followService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:follow:query")
    @GetMapping("/{id}")
    public R<FePartnerFollow> detail(@PathVariable String id) {
        return R.ok(followService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:follow:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerFollowCmd cmd) {
        return R.ok("操作成功", String.valueOf(followService.create(cmd)));
    }

    @SaCheckPermission("partner:follow:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerFollowCmd cmd) {
        followService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:follow:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        followService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
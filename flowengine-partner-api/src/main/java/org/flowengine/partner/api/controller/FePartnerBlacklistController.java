package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerBlacklistCmd;
import org.flowengine.partner.application.cmd.PartnerBlacklistReleaseCmd;
import org.flowengine.partner.application.service.FePartnerBlacklistService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerBlacklist;
import org.flowengine.partner.domain.query.FePartnerBlacklistQuery;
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
 * 伙伴黑名单/灰名单接口（契约 01 卷资源 blacklist，owner 档子资源）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 * POST 即「列入」动作（主档 blacklisted + 流水）；解禁动作 POST /release 用专用权限
 * partner:blacklist:release（迁移 11 menu 12029）。
 */
@Slf4j
@RestController("partnerBlacklistController")
@RequestMapping("/partner/blacklist")
@RequiredArgsConstructor
public class FePartnerBlacklistController {

    private final FePartnerBlacklistService blacklistService;

    @SaCheckPermission("partner:blacklist:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerBlacklist> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerBlacklistQuery query) {
        PageResult<FePartnerBlacklist> result = blacklistService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:blacklist:query")
    @GetMapping("/{id}")
    public R<FePartnerBlacklist> detail(@PathVariable String id) {
        return R.ok(blacklistService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:blacklist:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerBlacklistCmd cmd) {
        return R.ok("操作成功", String.valueOf(blacklistService.create(cmd)));
    }

    @SaCheckPermission("partner:blacklist:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerBlacklistCmd cmd) {
        blacklistService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:blacklist:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        blacklistService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 黑名单解禁（契约 01 卷 §1.3）：{ id, reason }；主档 blacklisted→frozen */
    @SaCheckPermission("partner:blacklist:release")
    @PostMapping("/release")
    public R<Void> release(@RequestBody PartnerBlacklistReleaseCmd cmd) {
        blacklistService.release(cmd);
        return R.ok();
    }
}
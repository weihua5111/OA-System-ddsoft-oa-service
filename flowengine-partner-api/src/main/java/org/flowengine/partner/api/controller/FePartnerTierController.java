package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerTierCmd;
import org.flowengine.partner.application.cmd.PartnerTierUpdateCmd;
import org.flowengine.partner.application.service.FePartnerTierService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.query.FePartnerTierQuery;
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
 * 伙伴 Kraljic 分层接口（契约 01 卷资源 partnerTier，owner 档子资源）。
 * 20261116-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 *
 * <p>路径用契约通用桥接名 /partner/partnerTier；权限点沿用迁移 11 的 kebab-case
 * 资源段 partner:tier:*（menu 12062~12067），调整动作用专用 partner:tier:adjust。
 */
@Slf4j
@RestController("partnerTierController")
@RequestMapping("/partner/partnerTier")
@RequiredArgsConstructor
public class FePartnerTierController {

    private final FePartnerTierService tierService;

    @SaCheckPermission("partner:tier:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerTier> list(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             FePartnerTierQuery query) {
        PageResult<FePartnerTier> result = tierService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:tier:query")
    @GetMapping("/{id}")
    public R<FePartnerTier> detail(@PathVariable String id) {
        return R.ok(tierService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:tier:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerTierCmd cmd) {
        return R.ok("操作成功", String.valueOf(tierService.create(cmd)));
    }

    @SaCheckPermission("partner:tier:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerTierCmd cmd) {
        tierService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:tier:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        tierService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 分层调整（契约 01 卷 §1.3）：{ id, patch, reason }，成功文案「{tierName}」分层已更新由服务返回 */
    @SaCheckPermission("partner:tier:adjust")
    @PostMapping("/update")
    public R<Void> adjust(@RequestBody PartnerTierUpdateCmd cmd) {
        return R.okMsg(tierService.adjust(cmd));
    }
}
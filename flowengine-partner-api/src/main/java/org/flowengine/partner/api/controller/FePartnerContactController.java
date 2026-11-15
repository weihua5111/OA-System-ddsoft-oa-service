package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerContactCmd;
import org.flowengine.partner.application.service.FePartnerContactService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerContact;
import org.flowengine.partner.domain.query.FePartnerContactQuery;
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
 * 伙伴联系人接口（契约 01 卷资源 contact，owner 档子资源）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 */
@Slf4j
@RestController("partnerContactController")
@RequestMapping("/partner/contact")
@RequiredArgsConstructor
public class FePartnerContactController {

    private final FePartnerContactService contactService;

    @SaCheckPermission("partner:contact:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerContact> list(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                FePartnerContactQuery query) {
        PageResult<FePartnerContact> result = contactService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:contact:query")
    @GetMapping("/{id}")
    public R<FePartnerContact> detail(@PathVariable String id) {
        return R.ok(contactService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:contact:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerContactCmd cmd) {
        return R.ok("操作成功", String.valueOf(contactService.create(cmd)));
    }

    @SaCheckPermission("partner:contact:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerContactCmd cmd) {
        contactService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:contact:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        contactService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerMessageReadAllCmd;
import org.flowengine.partner.application.cmd.PartnerMessageReadCmd;
import org.flowengine.partner.application.service.FePartnerNotifyService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMessage;
import org.flowengine.partner.domain.query.FePartnerMessageQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内信接口（契约 05 卷 §5.9 专项族 notify：/partner/notify，message/list + message/read + message/read-all）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 权限：list → partner:notify:list；read/read-all → partner:notify:edit（菜单迁移随收尾批补）。
 * read 纯动作 R.ok()；read-all 回含计数的成功文案 R.okMsg。cmd 体一律 required=false 透传，null 守卫由服务层给出。
 * 契约无 subscription/expiry 端点（demo-only，不实现）。</p>
 */
@Slf4j
@RestController("partnerNotifyController")
@RequestMapping("/partner/notify")
@RequiredArgsConstructor
public class FePartnerNotifyController {

    private final FePartnerNotifyService notifyService;

    @SaCheckPermission("partner:notify:list")
    @GetMapping("/message/list")
    public TableDataInfo<FePartnerMessage> list(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                FePartnerMessageQuery query) {
        PageResult<FePartnerMessage> result = notifyService.pageMessage(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:notify:edit")
    @PostMapping("/message/read")
    public R<Void> read(@RequestBody(required = false) PartnerMessageReadCmd cmd) {
        notifyService.markRead(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:notify:edit")
    @PostMapping("/message/read-all")
    public R<Void> readAll(@RequestBody(required = false) PartnerMessageReadAllCmd cmd) {
        return R.okMsg(notifyService.markAllRead(cmd));
    }
}

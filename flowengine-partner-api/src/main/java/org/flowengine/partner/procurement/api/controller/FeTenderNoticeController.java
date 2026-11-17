package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.procurement.application.cmd.TenderNoticePublishCmd;
import org.flowengine.partner.procurement.application.service.FeTenderNoticeService;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.query.FeTenderNoticeQuery;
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
 * 招标公告接口（契约 06 卷 §6.5.1 读 + §6.5.2 发布 + §6.5.3 主档 CRUD）。
 *
 * <p>20261117-chenweihua：发布成功文案「公告已发布」经 R.okMsg 原样回传。
 * 权限段 partner:procurement:notice:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderNoticeController")
@RequestMapping("/partner/procurement/notice")
@RequiredArgsConstructor
public class FeTenderNoticeController {

    private final FeTenderNoticeService noticeService;

    @SaCheckPermission("partner:procurement:notice:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderNotice> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              FeTenderNoticeQuery query) {
        PageResult<FeTenderNotice> result = noticeService.pageNotice(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:notice:edit")
    @PostMapping
    public R<String> create(@RequestBody(required = false) FeTenderNotice entity) {
        return R.ok("操作成功", String.valueOf(noticeService.createNotice(entity)));
    }

    @SaCheckPermission("partner:procurement:notice:edit")
    @PutMapping
    public R<Void> update(@RequestBody(required = false) FeTenderNotice entity) {
        noticeService.updateNotice(entity);
        return R.ok();
    }

    @SaCheckPermission("partner:procurement:notice:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        noticeService.deleteNotice(PartnerIds.parseList(ids));
        return R.ok();
    }

    @SaCheckPermission("partner:procurement:notice:edit")
    @PostMapping("/publish")
    public R<FeTenderNotice> publish(@RequestBody(required = false) TenderNoticePublishCmd cmd) {
        return R.okMsg("公告已发布", noticeService.publish(cmd));
    }
}
package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerChangeLogCmd;
import org.flowengine.partner.application.service.FePartnerChangeLogService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 伙伴变更流水接口（契约 01 卷资源 changelog，owner 档子资源）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 *
 * <p><b>只写不改</b>（契约 01 卷 §1.6）：刻意不暴露 PUT / DELETE ——
 * 任何人不得 UPDATE/DELETE 变更流水，这是验收要点 §1.7.3「旧记录不可改」。
 */
@Slf4j
@RestController("partnerChangeLogController")
@RequestMapping("/partner/changelog")
@RequiredArgsConstructor
public class FePartnerChangeLogController {

    private final FePartnerChangeLogService changeLogService;

    @SaCheckPermission("partner:changelog:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerChangeLog> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerChangeLogQuery query) {
        PageResult<FePartnerChangeLog> result = changeLogService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:changelog:query")
    @GetMapping("/{id}")
    public R<FePartnerChangeLog> detail(@PathVariable String id) {
        return R.ok(changeLogService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:changelog:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerChangeLogCmd cmd) {
        return R.ok("操作成功", String.valueOf(changeLogService.create(cmd)));
    }
}
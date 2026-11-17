package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerChangeImplementCmd;
import org.flowengine.partner.application.cmd.PartnerChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerChangeSubmitCmd;
import org.flowengine.partner.application.service.FePartnerChangeRequestService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerChangeRequest;
import org.flowengine.partner.domain.query.FePartnerChangeRequestQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 变更管理接口（契约 05 卷 §5.9 专项族 change：/partner/change，list + 提交 + {id}/review + {id}/implement）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 权限：list → partner:change:list；提交 → partner:change:add；review/implement → partner:change:edit（菜单迁移随收尾批补）。
 * 提交回成功文案 R.okMsg（demo submitChange 返回 boolean 非 id，契约明列文案 ⇒ 不回 id）；review 契约未列文案 ⇒ R.ok()；
 * implement 回含单号与生效日期的成功文案 R.okMsg。id 路径按 String 接收经 PartnerIds 转 Long；cmd 体 required=false 透传。</p>
 */
@Slf4j
@RestController("partnerChangeController")
@RequestMapping("/partner/change")
@RequiredArgsConstructor
public class FePartnerChangeController {

    private final FePartnerChangeRequestService changeRequestService;

    @SaCheckPermission("partner:change:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerChangeRequest> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerChangeRequestQuery query) {
        PageResult<FePartnerChangeRequest> result = changeRequestService.pageChange(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:change:add")
    @PostMapping
    public R<Void> submit(@RequestBody(required = false) PartnerChangeSubmitCmd cmd) {
        return R.okMsg(changeRequestService.submit(cmd));
    }

    @SaCheckPermission("partner:change:edit")
    @PostMapping("/{id}/review")
    public R<Void> review(@PathVariable String id, @RequestBody(required = false) PartnerChangeReviewCmd cmd) {
        changeRequestService.review(PartnerIds.parse(id), cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:change:edit")
    @PostMapping("/{id}/implement")
    public R<Void> implement(@PathVariable String id, @RequestBody(required = false) PartnerChangeImplementCmd cmd) {
        return R.okMsg(changeRequestService.implement(PartnerIds.parse(id), cmd));
    }
}

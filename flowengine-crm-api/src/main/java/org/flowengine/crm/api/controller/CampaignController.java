package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.CampaignCmd;
import org.flowengine.crm.application.cmd.CampaignStatusCmd;
import org.flowengine.crm.application.service.CampaignApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCampaign;
import org.flowengine.crm.domain.query.CampaignQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 营销活动接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmCampaignController")
@RequestMapping("/crm/campaign")
@RequiredArgsConstructor
public class CampaignController {

    private final CampaignApplicationService campaignService;

    /** 营销活动分页列表 */
    @SaCheckPermission("crm:campaign:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmCampaign>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                CampaignQuery query) {
        PageResult<FeCrmCampaign> result = campaignService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 营销活动列表（下拉选择用） */
    @SaCheckPermission("crm:campaign:list")
    @GetMapping("/list")
    public R<List<FeCrmCampaign>> list(CampaignQuery query) {
        return R.ok(campaignService.list(query));
    }

    /** 营销活动详情 */
    @SaCheckPermission("crm:campaign:query")
    @GetMapping("/{id}")
    public R<FeCrmCampaign> detail(@PathVariable Long id) {
        return R.ok(campaignService.detail(id));
    }

    /** 新建营销活动 */
    @SaCheckPermission("crm:campaign:add")
    @PostMapping
    public R<String> create(@RequestBody CampaignCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(campaignService.create(cmd)));
    }

    /** 修改营销活动 */
    @SaCheckPermission("crm:campaign:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody CampaignCmd cmd) {
        campaignService.update(cmd);
        return R.ok();
    }

    /** 删除营销活动 */
    @SaCheckPermission("crm:campaign:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        campaignService.remove(id);
        return R.ok();
    }

    /** 营销活动状态流转 */
    @SaCheckPermission("crm:campaign:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable Long id, @RequestBody CampaignStatusCmd cmd) {
        campaignService.changeStatus(id, cmd);
        return R.ok();
    }
}

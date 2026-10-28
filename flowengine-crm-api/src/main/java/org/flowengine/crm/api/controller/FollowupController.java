package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.FollowupCmd;
import org.flowengine.crm.application.service.FollowupApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.query.FollowupQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 跟进记录接口（契约 §4.2）。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 */
@Slf4j
@RestController("crmFollowupController")
@RequestMapping("/crm/followup")
@RequiredArgsConstructor
public class FollowupController {

    private final FollowupApplicationService followupService;

    /** 跟进记录分页列表 */
    @SaCheckPermission("crm:followup:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmFollowup>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                FollowupQuery query) {
        PageResult<FeCrmFollowup> result = followupService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 跟进记录列表 */
    @SaCheckPermission("crm:followup:list")
    @GetMapping("/list")
    public R<List<FeCrmFollowup>> list(FollowupQuery query) {
        return R.ok(followupService.list(query));
    }

    /** 跟进记录详情 */
    @SaCheckPermission("crm:followup:query")
    @GetMapping("/{id}")
    public R<FeCrmFollowup> detail(@PathVariable Long id) {
        return R.ok(followupService.detail(id));
    }

    /** 新增跟进记录 */
    @SaCheckPermission("crm:followup:add")
    @PostMapping
    public R<String> create(@RequestBody FollowupCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能用 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(followupService.create(cmd)));
    }

    /** 修改跟进记录 */
    @SaCheckPermission("crm:followup:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody FollowupCmd cmd) {
        followupService.update(cmd);
        return R.ok();
    }

    /** 删除跟进记录 */
    @SaCheckPermission("crm:followup:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        followupService.remove(id);
        return R.ok();
    }
}

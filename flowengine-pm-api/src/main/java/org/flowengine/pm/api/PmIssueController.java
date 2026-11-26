package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmIssueApplicationService;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 问题日志接口（20261127-chenweihua，契约 05 §14）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/issue")
public class PmIssueController {

    private final PmIssueApplicationService issueService;

    @SaCheckPermission("pm:issue:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmIssue>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                          @RequestParam(defaultValue = "10") Integer pageSize,
                                          @RequestParam(required = false) String projectId,
                                          @RequestParam(required = false) String status,
                                          @RequestParam(required = false) String priority) {
        return R.ok(TableDataInfo.build(issueService.page(pageNum, pageSize, PmIds.parse(projectId), status, priority)));
    }

    @SaCheckPermission("pm:issue:query")
    @GetMapping("/{id}")
    public R<PmIssue> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(issueService.get(longId));
    }

    @SaCheckPermission("pm:issue:add")
    @PostMapping
    public R<String> add(@RequestBody PmIssue entity) {
        return R.ok("成功", String.valueOf(issueService.insert(entity)));
    }

    @SaCheckPermission("pm:issue:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmIssue entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(issueService.update(entity));
    }

    @SaCheckPermission("pm:issue:edit")
    @PostMapping("/{id}/escalate")
    public R<Void> escalate(@PathVariable String id,
                            @RequestBody(required = false) Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        issueService.escalate(longId, cmd == null ? null : cmd.get("escalationPath"));
        return R.ok();
    }

    @SaCheckPermission("pm:issue:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的问题");
        }
        issueService.delete(idList);
        return R.ok();
    }
}
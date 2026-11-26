package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmWorklogApplicationService;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 工时接口（20261127-chenweihua，契约 05 §11）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/worklog")
public class PmWorklogController {

    private final PmWorklogApplicationService worklogService;

    @SaCheckPermission("pm:worklog:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmWorklog>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                            @RequestParam(defaultValue = "10") Integer pageSize,
                                            @RequestParam(required = false) String projectId,
                                            @RequestParam(required = false) String taskId,
                                            @RequestParam(required = false) String userId,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String dateFrom,
                                            @RequestParam(required = false) String dateTo) {
        return R.ok(TableDataInfo.build(worklogService.page(pageNum, pageSize, PmIds.parse(projectId),
                PmIds.parse(taskId), PmIds.parse(userId), status, dateFrom, dateTo)));
    }

    @SaCheckPermission("pm:worklog:query")
    @GetMapping("/my")
    public R<TableDataInfo<PmWorklog>> my(@RequestParam(defaultValue = "1") Integer pageNum,
                                          @RequestParam(defaultValue = "10") Integer pageSize,
                                          @RequestParam(required = false) String status,
                                          @RequestParam(required = false) String dateFrom,
                                          @RequestParam(required = false) String dateTo) {
        return R.ok(TableDataInfo.build(worklogService.my(pageNum, pageSize, status, dateFrom, dateTo)));
    }

    @SaCheckPermission("pm:worklog:add")
    @PostMapping
    public R<String> add(@RequestBody PmWorklog entity) {
        Map<String, Object> result = worklogService.create(entity);
        String id = (String) result.get("id");
        Object message = result.get("message");
        // 超 8h 软提示不拒绝：走 okMsg 由前端弹提示
        return message == null ? R.ok("成功", id) : R.okMsg(String.valueOf(message), id);
    }

    @SaCheckPermission("pm:worklog:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmWorklog entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(worklogService.update(entity));
    }

    @SaCheckPermission("pm:worklog:edit")
    @PostMapping("/submit")
    public R<Void> submit(@RequestBody Map<String, Object> body) {
        List<Long> ids = parseIds(body.get("ids"));
        if (ids.isEmpty()) {
            return R.fail("请选择要提交的工时");
        }
        worklogService.submit(ids);
        return R.ok();
    }

    @SaCheckPermission("pm:worklog:approve")
    @PostMapping("/approve")
    public R<Void> approve(@RequestBody Map<String, Object> body) {
        List<Long> ids = parseIds(body.get("ids"));
        if (ids.isEmpty()) {
            return R.fail("请选择要审批的工时");
        }
        boolean approved = Boolean.TRUE.equals(body.get("approved"));
        worklogService.approve(ids, approved, Objects.toString(body.get("reason"), null));
        return R.ok();
    }

    @SaCheckPermission("pm:worklog:edit")
    @PostMapping("/{id}/red-flush")
    public R<String> redFlush(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok("成功", String.valueOf(worklogService.redFlush(longId)));
    }

    @SaCheckPermission("pm:worklog:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的工时");
        }
        worklogService.delete(idList);
        return R.ok();
    }

    @SaCheckPermission("pm:worklog:query")
    @GetMapping("/stats")
    public R<Map<String, Object>> stats(@RequestParam String projectId,
                                        @RequestParam(required = false) String dateFrom,
                                        @RequestParam(required = false) String dateTo) {
        Long longId = PmIds.parse(projectId);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(worklogService.stats(longId, dateFrom, dateTo));
    }

    /** 请求体 ids[] 解析：元素可能是字符串或数字，统一走 PmIds */
    private static List<Long> parseIds(Object raw) {
        List<Long> out = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                Long id = PmIds.parse(item == null ? null : String.valueOf(item));
                if (id != null) {
                    out.add(id);
                }
            }
        }
        return out;
    }
}
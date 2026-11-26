package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmResourceApplicationService;
import org.flowengine.pm.domain.model.entity.PmCalendar;
import org.flowengine.pm.domain.model.entity.PmCapacity;
import org.flowengine.pm.domain.model.entity.PmLeave;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 资源负载接口（20261127-chenweihua，契约 05 §25）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/resource")
public class PmResourceController {

    private final PmResourceApplicationService resourceService;

    @SaCheckPermission("pm:resource:query")
    @GetMapping("/workload")
    public R<List<Map<String, Object>>> workload(@RequestParam(required = false) List<String> userIds,
                                                 @RequestParam(required = false) String deptId,
                                                 @RequestParam String dateFrom,
                                                 @RequestParam String dateTo) {
        List<Long> ids = userIds == null ? List.of()
                : userIds.stream().map(PmIds::parse).filter(Objects::nonNull).toList();
        return R.ok(resourceService.workload(ids, PmIds.parse(deptId), dateFrom, dateTo));
    }

    @SaCheckPermission("pm:resource:query")
    @GetMapping("/capacity")
    public R<PmCapacity> capacityGet(@RequestParam String userId) {
        Long id = PmIds.parse(userId);
        if (id == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(resourceService.capacityGet(id));
    }

    @SaCheckPermission("pm:resource:capacity")
    @PutMapping("/capacity")
    public R<Void> capacityPut(@RequestBody PmCapacity cmd) {
        resourceService.capacityPut(cmd);
        return R.ok();
    }

    @SaCheckPermission("pm:resource:query")
    @GetMapping("/leave")
    public R<List<PmLeave>> leaveList(@RequestParam(required = false) String userId,
                                      @RequestParam(required = false) String dateFrom,
                                      @RequestParam(required = false) String dateTo) {
        return R.ok(resourceService.leaveList(PmIds.parse(userId), dateFrom, dateTo));
    }

    @SaCheckPermission("pm:resource:capacity")
    @PostMapping("/leave")
    public R<String> leavePost(@RequestBody PmLeave cmd) {
        return R.ok("成功", String.valueOf(resourceService.leavePost(cmd)));
    }

    @SaCheckPermission("pm:resource:capacity")
    @DeleteMapping("/leave/{ids}")
    public R<Void> leaveDelete(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的请假记录");
        }
        resourceService.leaveDelete(idList);
        return R.ok();
    }

    @SaCheckPermission("pm:resource:query")
    @GetMapping("/calendar")
    public R<List<PmCalendar>> calendar(@RequestParam(required = false) Integer year) {
        return R.ok(resourceService.calendar(year));
    }

    @SaCheckPermission("pm:resource:level")
    @PostMapping("/level/preview")
    public R<List<Map<String, Object>>> levelPreview(@RequestBody Map<String, String> cmd) {
        Long userId = PmIds.parse(cmd.get("userId"));
        if (userId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(resourceService.levelPreview(userId, cmd.get("dateFrom"), cmd.get("dateTo")));
    }

    @SaCheckPermission("pm:resource:level")
    @PostMapping("/level/apply")
    public R<Map<String, Object>> levelApply(@RequestBody Map<String, Object> body) {
        return R.ok(resourceService.levelApply(body));
    }
}
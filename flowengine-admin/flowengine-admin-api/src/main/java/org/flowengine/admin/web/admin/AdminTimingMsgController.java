package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.admin.application.service.AdminTimingMsgApplicationService;
import org.flowengine.admin.domain.entity.AdminTimingMsg;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController("feAdminTimingMsgController")
@RequiredArgsConstructor
@RequestMapping("/fe/admin/timingMsg")
public class AdminTimingMsgController {

    private final AdminTimingMsgApplicationService timingMsgService;

    @GetMapping("/list")
    public R<List<AdminTimingMsg>> list(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) Integer sendFlag) {
        try {
            return R.ok(timingMsgService.list(userId, sendFlag));
        } catch (Exception e) {
            log.error("查询定时消息列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<AdminTimingMsg> detail(@PathVariable String id) {
        try {
            AdminTimingMsg msg = timingMsgService.getById(id);
            if (msg == null) {
                return R.fail("记录不存在");
            }
            return R.ok(msg);
        } catch (Exception e) {
            log.error("查询定时消息详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping
    @SaCheckPermission("system:timingMsg:edit")
    public R<Void> save(@RequestBody AdminTimingMsg msg) {
        try {
            String userId = LoginHelper.getUserIdStr();
            timingMsgService.save(msg, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存定时消息失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("system:timingMsg:remove")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!timingMsgService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除定时消息失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}

package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmNotificationApplicationService;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.springframework.web.bind.annotation.*;

/**
 * 通知中心接口（20261127-chenweihua，契约 05 §22）
 * <p>
 * 登录即可（本人数据），无 pm 权限码。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/notification")
public class PmNotificationController {

    private final PmNotificationApplicationService notificationService;

    @SaCheckLogin
    @GetMapping("/page")
    public R<TableDataInfo<PmNotification>> page(@RequestParam(required = false) String isRead,
                                         @RequestParam(required = false) Integer pageNum,
                                         @RequestParam(required = false) Integer pageSize) {
        return R.ok(TableDataInfo.build(notificationService.page(isRead, pageNum, pageSize)));
    }

    @SaCheckLogin
    @GetMapping("/unread-count")
    public R<Long> unreadCount() {
        return R.ok(notificationService.unreadCount());
    }

    @SaCheckLogin
    @PostMapping("/{id}/read")
    public R<Void> read(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        notificationService.read(longId);
        return R.ok();
    }

    @SaCheckLogin
    @PostMapping("/read-all")
    public R<Integer> readAll() {
        return R.ok(notificationService.readAll());
    }
}
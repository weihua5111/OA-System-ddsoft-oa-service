package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.meeting.application.service.ArchiveAppService;
import org.springframework.web.bind.annotation.*;

/**
 * 会议归档接口：归档与恢复归档（归档态唯一逆向写路径）。
 */
@SaCheckLogin
@RestController("meetingArchiveController")
@RequestMapping("/api/meeting")
@RequiredArgsConstructor
public class ArchiveController {

    private final ArchiveAppService archiveAppService;

    @PostMapping("/{id}/archive")
    public R<Void> archive(@PathVariable Long id) {
        archiveAppService.archive(id);
        return R.ok();
    }

    @PostMapping("/{id}/restore")
    public R<Void> restore(@PathVariable Long id) {
        archiveAppService.restore(id);
        return R.ok();
    }
}

package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.NoticeDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 公告REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/notice")
@Tag(name = "公告管理", description = "公告相关接口")
@SaCheckLogin
public class NoticeController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取公告列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取公告列表", description = "获取公告列表")
    public R<List<NoticeDTO>> getNoticeList() {
        log.info("获取公告列表");
        List<NoticeDTO> notices = homeDashboardAppService.getNoticeList();
        return R.ok(notices);
    }
}

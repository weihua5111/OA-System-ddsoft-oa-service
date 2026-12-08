package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImMessageReportService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * IM 消息举报Controller。
 * 20261206-chenweihua
 */
@Slf4j
@Tag(name = "IM消息举报", description = "举报违规消息")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/report")
public class ImMessageReportController {

    private final ImMessageReportService reportService;

    @SaCheckLogin
    @PostMapping("/submit")
    @Operation(summary = "提交举报", description = "同一用户对同一条消息只允许举报一次")
    public R<Void> submit(
            @Parameter(description = "被举报消息ID") @RequestParam String msgId,
            @Parameter(description = "举报原因码：spam/porn/abuse/illegal/privacy/other") @RequestParam String reason,
            @Parameter(description = "补充说明，可空") @RequestParam(required = false) String description) {
        try {
            reportService.submit(msgId, reason, description);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Report] 举报失败: msgId={}, reason={}, err={}", msgId, reason, e.getMessage());
            return R.fail(e.getMessage());
        }
    }
}

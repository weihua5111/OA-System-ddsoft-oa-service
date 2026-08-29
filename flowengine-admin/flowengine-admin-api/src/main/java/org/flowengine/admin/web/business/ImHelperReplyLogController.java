package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.ImHelperReplyLogService;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImHelperReplyLog;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * IM 提示词日志控制器（只读 + IM 内部写入）
 * 路径：/system/im/helper/reply/log
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feImHelperReplyLogController")
@RequestMapping("/system/im/helper/reply/log")
@RequiredArgsConstructor
public class ImHelperReplyLogController {

    private final ImHelperReplyLogService service;

    @SaCheckPermission("system:imHelper:list")
    @GetMapping("/page")
    public R<PageVO<ImHelperReplyLog>> page(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) Long settingId) {
        return R.ok(service.page(pageNo, pageSize, settingId));
    }
}
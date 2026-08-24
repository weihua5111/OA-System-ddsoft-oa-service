package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.OssAccessUrlService;
import org.flowengine.admin.application.vo.OssAccessUrlVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 文件访问 URL 控制器
 * 路径：/system/oss/accessUrl
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feOssAccessUrlController")
@RequestMapping("/system/oss/accessUrl")
@RequiredArgsConstructor
public class OssAccessUrlController {

    private final OssAccessUrlService service;

    @SaCheckLogin
    @GetMapping("/{fileId}")
    public R<OssAccessUrlVO> get(
            @PathVariable Long fileId,
            @RequestParam(defaultValue = "permanent") String accessType,
            @RequestParam(required = false) Integer ttlSeconds) {
        return R.ok(service.get(fileId, accessType, ttlSeconds));
    }
}
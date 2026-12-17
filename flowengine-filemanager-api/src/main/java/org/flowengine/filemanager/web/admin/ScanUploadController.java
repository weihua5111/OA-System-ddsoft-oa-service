package org.flowengine.filemanager.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaIgnore;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.ScanSessionCreatedDTO;
import org.flowengine.filemanager.application.filemanager.dto.ScanSessionStateDTO;
import org.flowengine.filemanager.application.filemanager.dto.ScanUploadResultDTO;
import org.flowengine.filemanager.application.filemanager.service.FeScanUploadService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 20261215-chenweihua：表单附件「扫码上传」。
 *
 * <p>三个桌面端接口需要登录并校验会话归属；{@code /scan/upload} 是手机端免登录入口，
 * 凭一次性令牌上传，令牌只能上传、读不到任何文件。匿名放行按仓库既有做法逐方法标 {@code @SaIgnore}，
 * 不往 security.excludes 加业务前缀。</p>
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_upload")
public class ScanUploadController {

    private final FeScanUploadService scanUploadService;

    public ScanUploadController(FeScanUploadService scanUploadService) {
        this.scanUploadService = scanUploadService;
    }

    /** 桌面端创建会话：返回一次性令牌，前端把它拼进二维码链接。 */
    @SaCheckLogin
    @PostMapping("/scan/session")
    public R<ScanSessionCreatedDTO> createSession(@RequestBody(required = false) Map<String, Object> body) {
        try {
            String accept = body == null ? null : (String) body.get("accept");
            Integer maxFiles = body == null || body.get("maxFiles") == null
                    ? null : Integer.valueOf(String.valueOf(body.get("maxFiles")));
            return R.ok(scanUploadService.createSession(accept, maxFiles));
        } catch (ServiceException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 桌面端轮询：只有会话创建者能读到已上传文件列表。 */
    @SaCheckLogin
    @GetMapping("/scan/session/{sessionId}")
    public R<ScanSessionStateDTO> getSession(@PathVariable String sessionId) {
        try {
            return R.ok(scanUploadService.getSession(sessionId, LoginHelper.getUserIdStr()));
        } catch (ServiceException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 桌面端关闭弹窗时作废会话，令牌立即失效。 */
    @SaCheckLogin
    @DeleteMapping("/scan/session/{sessionId}")
    public R<Void> closeSession(@PathVariable String sessionId) {
        try {
            scanUploadService.closeSession(sessionId, LoginHelper.getUserIdStr());
            return R.ok();
        } catch (ServiceException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 手机端上传（免登录）：任意手机浏览器扫二维码后调用。
     * 模块固定 form，不接受 path / parentId / type，挡掉目录穿越与跨模块落盘。
     */
    @SaIgnore
    @PostMapping("/scan/upload")
    public R<ScanUploadResultDTO> upload(@RequestParam("token") String token,
                                         @RequestParam(value = "file", required = false) MultipartFile file,
                                         @RequestParam(value = "upfile", required = false) MultipartFile upfile) {
        try {
            MultipartFile uploadFile = file != null && !file.isEmpty() ? file : upfile;
            return R.ok(scanUploadService.uploadByToken(token, uploadFile));
        } catch (ServiceException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            // 匿名端点不向外透出内部异常细节，只留服务端日志
            log.error("[扫码上传] 失败: {}", e.getMessage(), e);
            return R.fail("上传失败，请重试");
        }
    }
}

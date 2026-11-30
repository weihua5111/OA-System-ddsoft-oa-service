package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.pm.application.PmAttachmentApplicationService;
import org.flowengine.pm.domain.model.entity.PmAttachment;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 多态附件接口（，契约 05 §20）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/attachment")
public class PmAttachmentController {

    private final PmAttachmentApplicationService attachmentService;

    @SaCheckPermission("pm:attachment:query")
    @GetMapping("/list")
    public R<List<PmAttachment>> list(@RequestParam String targetType, @RequestParam String targetId) {
        Long tid = PmIds.parse(targetId);
        if (tid == null) {
            return R.fail("目标ID格式错误");
        }
        return R.ok(attachmentService.list(targetType, tid));
    }

    @SaCheckPermission("pm:attachment:add")
    @PostMapping
    public R<String> add(@RequestBody PmAttachment entity) {
        return R.ok("成功", String.valueOf(attachmentService.insert(entity)));
    }

    @SaCheckPermission("pm:attachment:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的附件");
        }
        attachmentService.delete(idList);
        return R.ok();
    }

    /**
     * 附件下载（：磁盘化）。
     * <p>不复用 /admin/file_upload/download：那个按 fe_file_manager 上传者归属鉴权，
     * 项目成员≠上传者会 403。这里改由 PM 权限 requireView 把关，再从磁盘读字节回流。
     * 业务校验失败（不存在/越权/历史无文件）会抛 ServiceException，经全局异常处理以
     * JSON 形式返回；前端按 blob 下载需识别 JSON-in-200 并提示，与导出一致。
     */
    @SaCheckPermission("pm:attachment:query")
    @GetMapping("/download/{id}")
    public void download(@PathVariable Long id, HttpServletResponse response) {
        PmAttachment a = attachmentService.requireReadable(id);
        String rel = a.getFileHref();
        while (rel.startsWith("/") || rel.startsWith("\\")) {
            rel = rel.substring(1);
        }
        String fullPath;
        try {
            // 纵深防御：即便库内 href 被写脏，resolveWithinRoot 也会把结果收口在存储根内
            fullPath = SecurityPathUtils.resolveWithinRoot(FileStorageUtils.getBasePath(), rel);
        } catch (IllegalArgumentException e) {
            log.warn("PM 附件下载命中越权路径，已拒绝: id={}", id);
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        File file = new File(fullPath);
        if (!file.exists() || !file.isFile()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String downloadName = (a.getFileName() == null || a.getFileName().isBlank())
                ? file.getName() : a.getFileName();
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment;filename*=utf-8''" + URLEncoder.encode(downloadName, StandardCharsets.UTF_8));
        response.setContentLengthLong(file.length());
        try (InputStream in = new java.io.FileInputStream(file);
             OutputStream out = response.getOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
        } catch (IOException e) {
            log.error("PM 附件下载失败: id={}", id, e);
        }
    }
}
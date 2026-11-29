package org.flowengine.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.FlowEngineFileUploadUtils;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.ISysOssService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * FlowEngine 统一文件上传接口
 *
 * <p>参考 srjeeping 项目设计，提供统一的文件上传接口。
 *
 * <p>支持的功能：
 * <ul>
 *   <li>单文件上传</li>
 *   <li>多文件上传</li>
 *   <li>按模块分类存储</li>
 *   <li>自动按年月创建目录</li>
 *   <li>文件信息存入数据库</li>
 * </ul>
 *
 * <p>存储结构: {basePath}/{module}/{yyyy-MM}/{filename}
 * <p>示例: D:/project/flowengine/uploads/workflow/2026-07/abc123_1234567890.png
 *
 * <p>访问URL: /{module}/{yyyy-MM}/{filename}
 * <p>示例: http://localhost:8083/workflow/2026-07/abc123_1234567890.png
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequestMapping("/flowengine/file")
@RequiredArgsConstructor
// 20261129 P1：原类无任何鉴权注解，文件读写入口裸露。类级要求登录，写操作再叠加权限码。
@SaCheckLogin
public class FlowEngineFileController {

    private final ISysOssService ossService;

    /**
     * 单文件上传（不入库，仅上传文件）
     *
     * @param file   上传的文件
     * @param module 模块名称，使用 FlowEngineFileUploadUtils.MODULE_* 常量
     * @return 上传结果
     */
    @PostMapping("/upload")
    @SaCheckPermission("workflow:attachment:upload")
    public R<Map<String, Object>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "module", defaultValue = "common") String module) {

        log.info("[FlowEngineFileController] 上传文件: originalName={}, module={}, size={}",
                file.getOriginalFilename(), module, file.getSize());

        FlowEngineFileUploadUtils.FileUploadResult result = FlowEngineFileUploadUtils.upload(file, module);

        Map<String, Object> data = new HashMap<>();
        data.put("url", result.getUrl());
        data.put("filename", result.getFilename());
        data.put("originalFilename", result.getOriginalFilename());
        data.put("fileSize", result.getFileSize());
        data.put("contentType", result.getContentType());
        data.put("suffix", result.getSuffix());
        data.put("module", result.getModule());
        data.put("yearMonth", result.getYearMonth());
        data.put("relativePath", result.getRelativePath());

        return R.ok(data);
    }

    // 20261123-chenweihua：以下两个端点已删除，统一入口是 POST /admin/file_upload/direct。
    // 删除依据：oa-web / oa-electron / appfa 三个仓全量检索，调用次数均为 0；
    // uploadWithRecord 额外写的 sys_oss 记录也由统一入口的 fe_file_manager 记录取代，
    // uploadMultiple 改为前端循环调统一入口（并发 ≤3）。

    /**
     * 删除文件
     *
     * @param relativePath 数据库中存储的相对路径
     * @return 删除结果
     */
    @DeleteMapping("/delete")
    @SaCheckPermission("workflow:attachment:delete")
    public R<Void> delete(@RequestParam String relativePath) {
        log.info("[FlowEngineFileController] 删除文件: relativePath={}", relativePath);

        boolean success = FlowEngineFileUploadUtils.deleteFile(relativePath);
        if (success) {
            return R.ok();
        } else {
            return R.fail("删除文件失败");
        }
    }

    /**
     * 检查文件是否存在
     *
     * @param relativePath 数据库中存储的相对路径
     * @return 检查结果
     */
    @GetMapping("/exists")
    @SaCheckPermission("workflow:attachment:query")
    public R<Boolean> exists(@RequestParam String relativePath) {
        boolean exists = FlowEngineFileUploadUtils.exists(relativePath);
        return R.ok(exists);
    }

    /**
     * 获取文件的访问URL
     *
     * @param relativePath 数据库中存储的相对路径
     * @return 访问URL
     */
    @GetMapping("/url")
    @SaCheckPermission("workflow:attachment:query")
    public R<String> getUrl(@RequestParam String relativePath) {
        String url = FlowEngineFileUploadUtils.getAccessUrl(relativePath);
        return R.ok(url);
    }

    /**
     * 获取预览URL（用于图片等可直接预览的文件）
     *
     * <p>预览URL直接使用访问URL，浏览器可直接打开
     *
     * @param relativePath 数据库中存储的相对路径
     * @return 预览URL
     */
    @GetMapping("/preview")
    @SaCheckPermission("workflow:attachment:query")
    public R<String> getPreviewUrl(@RequestParam String relativePath) {
        // 预览URL就是访问URL，本地存储直接可访问
        String previewUrl = FlowEngineFileUploadUtils.getAccessUrl(relativePath);
        return R.ok(previewUrl);
    }

    /**
     * 获取下载URL
     *
     * <p>下载URL使用后端代理下载接口，确保文件正确下载
     *
     * @param ossId 文件在 sys_oss 表中的主键
     * @return 下载URL
     */
    @GetMapping("/download")
    @SaCheckPermission("workflow:attachment:query")
    public R<String> getDownloadUrl(@RequestParam Long ossId) {
        // 返回后端下载接口
        String downloadUrl = "/resource/oss/download/" + ossId;
        return R.ok(downloadUrl);
    }

    /**
     * 获取模块列表
     *
     * @return 支持的模块列表
     */
    @GetMapping("/modules")
    public R<Map<String, String>> getModules() {
        Map<String, String> modules = new HashMap<>();
        modules.put("MODULE_FILEMANAGER", FlowEngineFileUploadUtils.MODULE_FILEMANAGER);
        modules.put("MODULE_WORKFLOW", FlowEngineFileUploadUtils.MODULE_WORKFLOW);
        modules.put("MODULE_AVATAR", FlowEngineFileUploadUtils.MODULE_AVATAR);
        modules.put("MODULE_PDF", FlowEngineFileUploadUtils.MODULE_PDF);
        modules.put("MODULE_CAROUSEL", FlowEngineFileUploadUtils.MODULE_CAROUSEL);
        modules.put("MODULE_IM", FlowEngineFileUploadUtils.MODULE_IM);
        modules.put("MODULE_FORM", FlowEngineFileUploadUtils.MODULE_FORM);
        modules.put("MODULE_ONLINEFORM", FlowEngineFileUploadUtils.MODULE_ONLINEFORM);
        modules.put("MODULE_COMMUNITY", FlowEngineFileUploadUtils.MODULE_COMMUNITY);
        modules.put("MODULE_PERSONNEL", FlowEngineFileUploadUtils.MODULE_PERSONNEL);
        modules.put("MODULE_APP", FlowEngineFileUploadUtils.MODULE_APP);
        modules.put("MODULE_WIKI", FlowEngineFileUploadUtils.MODULE_WIKI);
        modules.put("MODULE_MEETING", FlowEngineFileUploadUtils.MODULE_MEETING);
        modules.put("MODULE_OAPROJECT", FlowEngineFileUploadUtils.MODULE_OAPROJECT);
        modules.put("MODULE_EBOOK", FlowEngineFileUploadUtils.MODULE_EBOOK);
        modules.put("MODULE_NEWS", FlowEngineFileUploadUtils.MODULE_NEWS);
        modules.put("MODULE_QUESTIONNAIRE", FlowEngineFileUploadUtils.MODULE_QUESTIONNAIRE);
        modules.put("MODULE_VOTE", FlowEngineFileUploadUtils.MODULE_VOTE);
        modules.put("MODULE_HOME", FlowEngineFileUploadUtils.MODULE_HOME);
        modules.put("MODULE_PANEL", FlowEngineFileUploadUtils.MODULE_PANEL);
        modules.put("MODULE_REPORT", FlowEngineFileUploadUtils.MODULE_REPORT);
        modules.put("MODULE_LIBRARY", FlowEngineFileUploadUtils.MODULE_LIBRARY);
        modules.put("MODULE_ATTENDANCE", FlowEngineFileUploadUtils.MODULE_ATTENDANCE);
        modules.put("MODULE_CMS", FlowEngineFileUploadUtils.MODULE_CMS);
        modules.put("MODULE_NOTE", FlowEngineFileUploadUtils.MODULE_NOTE);
        modules.put("MODULE_COMMON", FlowEngineFileUploadUtils.MODULE_COMMON);
        return R.ok(modules);
    }
}

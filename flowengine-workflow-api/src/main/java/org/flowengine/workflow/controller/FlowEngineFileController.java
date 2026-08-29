package org.flowengine.workflow.controller;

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

    /**
     * 单文件上传（入库，保存到 sys_oss 表）
     *
     * @param file   上传的文件
     * @param module 模块名称，使用 FlowEngineFileUploadUtils.MODULE_* 常量
     * @return 上传结果，包含 ossId 可用于后续操作
     */
    @PostMapping("/uploadWithRecord")
    public R<Map<String, Object>> uploadWithRecord(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "module", defaultValue = "common") String module) {

        log.info("[FlowEngineFileController] 上传文件(入库): originalName={}, module={}, size={}",
                file.getOriginalFilename(), module, file.getSize());

        // 20260729-修复：原先 ossService.upload(file) 会二次调 FlowEngineFileUploadUtils.upload(file, "common")
        // 导致重复写盘 + 入库 module 永远是 common。
        // 现在用重载 upload(file, module)：写盘一次（module 正确），sys_oss 记录对应 module。
        org.flowengine.system.domain.vo.SysOssVo oss = ossService.upload(file, module);

        Map<String, Object> data = new HashMap<>();
        // 从 sys_oss 读 url，兼容 service 把 url 转成预签名等形式
        data.put("url", oss.getUrl());
        data.put("filename", oss.getFileName());
        data.put("originalFilename", oss.getOriginalName());
        data.put("fileSize", oss.getFileSize());
        data.put("contentType", oss.getContentType());
        data.put("suffix", oss.getFileSuffix());
        data.put("module", module);
        data.put("yearMonth", oss.getYearMonth());
        // 始终返回 relativePath（兼容老 ossVo 没有 relativePath 字段的情况）
        data.put("relativePath", oss.getUrl() != null && oss.getUrl().startsWith("/")
            ? oss.getUrl().substring(1)
            : oss.getFileName() != null && !oss.getFileName().startsWith("/")
                ? oss.getFileName()
                : "");
        data.put("ossId", oss.getOssId());

        return R.ok(data);
    }

    /**
     * 多文件上传
     *
     * @param files  上传的文件列表
     * @param module 模块名称
     * @return 上传结果列表
     */
    @PostMapping("/uploadMultiple")
    public R<List<Map<String, Object>>> uploadMultiple(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "module", defaultValue = "common") String module) {

        log.info("[FlowEngineFileController] 批量上传文件: count={}, module={}", files.size(), module);

        List<Map<String, Object>> results = files.stream()
                .map(file -> {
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
                    return data;
                })
                .toList();

        return R.ok(results);
    }

    /**
     * 删除文件
     *
     * @param relativePath 数据库中存储的相对路径
     * @return 删除结果
     */
    @DeleteMapping("/delete")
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

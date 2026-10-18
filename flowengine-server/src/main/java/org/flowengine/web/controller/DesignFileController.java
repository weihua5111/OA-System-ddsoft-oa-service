package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.ISysOssService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Design file controller - Compatible with srjeeping frontend
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "DesignFileController", name = "Design File API")
@RestController
@RequestMapping("/api/design")
public class DesignFileController {

    private final ISysOssService ossService;

    @Operation(summary = "Parse file", description = "Compatible with srjeeping old path")
    @PostMapping("/parse/file")
    @SaCheckLogin
    public R<Map<String, Object>> parseFile(
            @RequestPart("file") MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        log.info("[parseFile] Upload file: {}, size: {} bytes", originalFilename, file.getSize());
        if (originalFilename == null || (!originalFilename.endsWith(".json") && !originalFilename.endsWith(".yaml") && !originalFilename.endsWith(".yml"))) {
            return R.fail("Only JSON or YAML files supported");
        }
        try {
            String content = new String(file.getBytes(), "UTF-8");
            if (originalFilename.endsWith(".json")) {
                if (!content.trim().startsWith("[")) {
                    if (!content.contains("\"templates\"")) {
                        return R.fail("Invalid JSON format");
                    }
                }
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("filename", originalFilename);
            result.put("size", file.getSize());
            result.put("content", content);
            result.put("templates", parseTemplatesFromContent(content));
            log.info("[parseFile] File parsed successfully: {}", originalFilename);
            return R.ok(result);
        } catch (IOException e) {
            log.error("[parseFile] File read failed: {}", originalFilename, e);
            return R.fail("File read failed: " + e.getMessage());
        } catch (Exception e) {
            log.error("[parseFile] File parse failed: {}", originalFilename, e);
            return R.fail("File parse failed: " + e.getMessage());
        }
    }

    @Operation(summary = "Export file", description = "Compatible with srjeeping old path")
    @PostMapping("/export/file")
    @SaCheckLogin
    public R<Map<String, Object>> exportFile(@RequestBody Map<String, Object> data) {
        String filename = (String) data.getOrDefault("filename", "design-template.json");
        Object templateData = data.get("data");
        log.info("[exportFile] Export file: {}", filename);
        try {
            String content;
            if (templateData instanceof String) {
                content = (String) templateData;
            } else {
                content = cn.hutool.json.JSONUtil.toJsonPrettyStr(templateData);
            }
            String uniqueFilename = System.currentTimeMillis() + "_" + filename;
            if (!uniqueFilename.endsWith(".json")) {
                uniqueFilename += ".json";
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("filename", uniqueFilename);
            result.put("content", content);
            result.put("contentType", "application/json;charset=utf-8");
            return R.ok(result);
        } catch (Exception e) {
            log.error("[exportFile] Export failed", e);
            return R.fail("Export failed: " + e.getMessage());
        }
    }

    @Operation(summary = "Image matting upload", description = "Compatible with srjeeping old path")
    @PostMapping("/matting/file")
    @SaCheckLogin
    public R<Map<String, Object>> mattingFile(@RequestPart("image") MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        // R2-E 修复：控制器层先做图片扩展名白名单 + 大小上限校验，避免非图片/超大文件进入 OSS
        String ext = originalFilename == null ? "" : originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase();
        if (!List.of("png", "jpg", "jpeg", "gif", "webp", "bmp").contains(ext)) {
            return R.fail("仅支持上传图片文件（png/jpg/jpeg/gif/webp/bmp）");
        }
        if (file.getSize() > 10L * 1024 * 1024) {
            return R.fail("图片大小不能超过 10MB");
        }
        log.info("[mattingFile] Upload image: {}, size: {} bytes", originalFilename, file.getSize());
        try {
            var oss = ossService.upload(file);
            String url = oss.getUrl();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("url", url);
            result.put("originalUrl", url);
            result.put("mattingUrl", url);
            result.put("filename", originalFilename);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[mattingFile] Image upload failed", e);
            return R.fail("Image upload failed: " + e.getMessage());
        }
    }

    @Operation(summary = "URL matting", description = "Compatible with srjeeping old path")
    @PostMapping("/matting/url")
    @SaCheckLogin
    public R<Map<String, Object>> mattingUrl(@RequestBody Map<String, Object> data) {
        String imageUrl = (String) data.get("image");
        if (imageUrl == null || imageUrl.isBlank()) {
            return R.fail("Image URL cannot be empty");
        }
        log.info("[mattingUrl] Received URL: {}", imageUrl);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("originalUrl", imageUrl);
        result.put("mattingUrl", imageUrl);
        result.put("message", "Matting requires third-party AI API integration, currently returns original URL");
        return R.ok(result);
    }

    private Object parseTemplatesFromContent(String content) {
        try {
            if (content.trim().startsWith("[")) {
                return cn.hutool.json.JSONUtil.parseArray(content);
            }
            cn.hutool.json.JSONObject obj = cn.hutool.json.JSONUtil.parseObj(content);
            if (obj.containsKey("templates")) {
                return obj.get("templates");
            }
            return obj;
        } catch (Exception e) {
            log.warn("[parseTemplatesFromContent] Parse failed", e);
            return new cn.hutool.json.JSONArray();
        }
    }
}

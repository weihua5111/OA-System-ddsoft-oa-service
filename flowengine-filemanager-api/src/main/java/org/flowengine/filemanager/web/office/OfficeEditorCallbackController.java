package org.flowengine.filemanager.web.office;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeCallbackDTO;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeService;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeUtil;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * 20260405-Office 编辑器回调控制器
 * 处理 OnlyOffice Document Server 的回调请求
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office/callback")
@Tag(name = "Office回调处理", description = "OnlyOffice文档服务器回调接口")
public class OfficeEditorCallbackController {

    private final OnlyOfficeService onlyOfficeService;
    private final OnlyOfficeUtil onlyOfficeUtil;
    private final FileRecordRepository fileRecordRepository;

    public OfficeEditorCallbackController(OnlyOfficeService onlyOfficeService,
                                       OnlyOfficeUtil onlyOfficeUtil,
                                       FileRecordRepository fileRecordRepository) {
        this.onlyOfficeService = onlyOfficeService;
        this.onlyOfficeUtil = onlyOfficeUtil;
        this.fileRecordRepository = fileRecordRepository;
    }

    /**
     * 20260405-OnlyOffice 回调处理
     */
    @RequestMapping
    @Operation(summary = "OnlyOffice回调接口", description = "文档服务器保存文档时回调此接口")
    public void callback(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PrintWriter writer = response.getWriter();

        try {
            // 读取请求体
            String body = readRequestBody(request);
            log.info("OnlyOffice回调请求: {}", body);

            // 解析回调数据
            OfficeCallbackDTO callbackData = parseCallbackData(body, request);

            // 处理回调
            int resultCode = processCallback(callbackData);

            // 返回响应
            writer.write("{\"error\":" + resultCode + "}");
            writer.flush();

            log.info("OnlyOffice回调处理完成: status={}, resultCode={}", callbackData.getStatus(), resultCode);

        } catch (Exception e) {
            log.error("OnlyOffice回调处理异常", e);
            writer.write("{\"error\":1}");
            writer.flush();
        } finally {
            if (writer != null) {
                writer.close();
            }
        }
    }

    /**
     * 20260405-回调处理(POST方式)
     */
    @PostMapping
    @Operation(summary = "OnlyOffice回调接口(POST)", description = "文档服务器保存文档时回调此接口")
    public Map<String, Object> callbackPost(@RequestBody Map<String, Object> requestData,
                                            @RequestParam(required = false) String key,
                                            @RequestParam(required = false) String fileId,
                                            @RequestParam(required = false) String fileName,
                                            @RequestParam(required = false) String fileType,
                                            @RequestParam(required = false) String userAccessToken,
                                            @RequestParam(required = false) String userAuthToken,
                                            @RequestParam(required = false) Integer tempFileType,
                                            @RequestParam(required = false) String callbackMethod,
                                            @RequestParam(required = false) String userAddress) {

        Map<String, Object> result = new HashMap<>();

        try {
            log.info("OnlyOffice POST回调请求: key={}, fileId={}", key, fileId);

            // 构建回调数据
            OfficeCallbackDTO callbackData = OfficeCallbackDTO.builder()
                    .status(requestData.get("status") != null ? ((Number) requestData.get("status")).intValue() : null)
                    .key(key)
                    .url((String) requestData.get("url"))
                    .fileId(fileId)
                    .fileName(fileName)
                    .fileType(fileType)
                    .userAccessToken(userAccessToken)
                    .userAuthToken(userAuthToken)
                    .tempFileType(tempFileType)
                    .callbackMethod(callbackMethod)
                    .userAddress(userAddress)
                    .build();

            // 处理回调
            int resultCode = processCallback(callbackData);

            result.put("error", resultCode);
            if (resultCode == 0) {
                result.put("code", "0");
                result.put("message", "成功");
            } else {
                result.put("code", "1");
                result.put("message", "失败");
            }

        } catch (Exception e) {
            log.error("OnlyOffice POST回调处理异常", e);
            result.put("error", 1);
            result.put("code", "1");
            result.put("message", "处理异常: " + e.getMessage());
        }

        return result;
    }

    /**
     * 处理回调
     */
    private int processCallback(OfficeCallbackDTO callbackData) {
        if (callbackData == null || callbackData.getStatus() == null) {
            return 1;
        }

        try {
            switch (callbackData.getStatus()) {
                case 1: // 正在编辑
                    return handleEditing(callbackData);
                case 2: // 文档已准备好保存
                    return handleReadyToSave(callbackData);
                case 4: // 文档已关闭无修改
                    return handleClosedNoChange(callbackData);
                case 6: // 文档正在编辑且已保存
                    return handleEditingAndSaved(callbackData);
                default:
                    return 0;
            }
        } catch (Exception e) {
            log.error("处理回调异常: key={}", callbackData.getKey(), e);
            return 1;
        }
    }

    /**
     * 处理正在编辑状态
     */
    private int handleEditing(OfficeCallbackDTO callbackData) {
        if (StrUtil.isNotBlank(callbackData.getFileId())) {
            onlyOfficeService.addFileEditSign(Long.parseLong(callbackData.getFileId()));
            log.info("文件开始编辑: fileId={}", callbackData.getFileId());
        }
        return 0;
    }

    /**
     * 处理准备保存状态
     */
    private int handleReadyToSave(OfficeCallbackDTO callbackData) throws Exception {
        if (StrUtil.isBlank(callbackData.getKey()) || StrUtil.isBlank(callbackData.getFileId())) {
            log.warn("回调参数不完整");
            return 1;
        }

        // 获取缓存的文件URL
        Object fileUrlObj = onlyOfficeService.getFileUrl(callbackData.getKey());
        if (fileUrlObj == null) {
            log.warn("文件URL缓存不存在: key={}", callbackData.getKey());
            return 1;
        }
        String fileUrl = fileUrlObj.toString();

        // 下载文件
        if (StrUtil.isBlank(callbackData.getUrl())) {
            log.warn("下载URL为空: key={}", callbackData.getKey());
            return 1;
        }

        // 下载并保存文件
        boolean downloadSuccess = downloadAndSaveFile(callbackData.getUrl(), fileUrl);
        if (!downloadSuccess) {
            return 1;
        }

        // 调用保存后的处理方法
        executeCallbackMethod(callbackData);

        // 更新文件版本
        updateFileVersion(callbackData.getFileId());

        // 清理缓存
        cleanupAfterSave(callbackData);

        return 0;
    }

    /**
     * 处理关闭无修改状态
     */
    private int handleClosedNoChange(OfficeCallbackDTO callbackData) {
        cleanupAfterSave(callbackData);
        return 0;
    }

    /**
     * 处理编辑并保存状态
     */
    private int handleEditingAndSaved(OfficeCallbackDTO callbackData) throws Exception {
        return handleReadyToSave(callbackData);
    }

    /**
     * 下载并保存文件
     */
    private boolean downloadAndSaveFile(String downloadUrl, String fileUrl) {
        HttpURLConnection connection = null;
        InputStream inputStream = null;
        FileOutputStream outputStream = null;

        try {
            URL url = new URL(downloadUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(30000);
            connection.setReadTimeout(30000);
            connection.setRequestMethod("GET");

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                log.error("下载文件失败: HTTP {}", responseCode);
                return false;
            }

            inputStream = connection.getInputStream();

            // 确保目录存在
            Path filePath = Paths.get(fileUrl);
            Files.createDirectories(filePath.getParent());

            // 保存文件
            outputStream = new FileOutputStream(filePath.toFile());
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            outputStream.flush();

            log.info("文件下载并保存成功: fileUrl={}", fileUrl);
            return true;

        } catch (Exception e) {
            log.error("下载并保存文件异常: downloadUrl={}, fileUrl={}", downloadUrl, fileUrl, e);
            return false;
        } finally {
            closeQuietly(inputStream);
            closeQuietly(outputStream);
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * 执行回调方法
     */
    private void executeCallbackMethod(OfficeCallbackDTO callbackData) {
        if (StrUtil.isBlank(callbackData.getCallbackMethod())) {
            return;
        }

        try {
            // 回调方法格式: com.xxx.ClassName.methodName
            String method = callbackData.getCallbackMethod();
            int lastDot = method.lastIndexOf('.');
            if (lastDot <= 0) return;

            String className = method.substring(0, lastDot);
            String methodName = method.substring(lastDot + 1);

            // 反射调用方法
            Class<?> clazz = Class.forName(className);
            Object instance = clazz.getDeclaredConstructor().newInstance();
            java.lang.reflect.Method methodObj = clazz.getMethod(methodName, Map.class);

            Map<String, String> params = new HashMap<>();
            params.put("fileId", callbackData.getFileId());
            params.put("fileName", callbackData.getFileName());
            params.put("fileType", callbackData.getFileType());

            methodObj.invoke(instance, params);

            log.info("回调方法执行成功: method={}", callbackData.getCallbackMethod());

        } catch (Exception e) {
            log.warn("回调方法执行失败: method={}", callbackData.getCallbackMethod(), e);
        }
    }

    /**
     * 更新文件版本号
     */
    private void updateFileVersion(String fileId) {
        try {
            Optional<FileRecord> fileOpt = fileRecordRepository.findById(Long.parseLong(fileId));
            if (fileOpt.isPresent()) {
                FileRecord fileRecord = fileOpt.get();
                fileRecord.setVersionNum(fileRecord.getVersionNum() + 1);
                fileRecord.setUpdateTime(LocalDateTime.now());
                fileRecordRepository.save(fileRecord);
                log.info("文件版本更新: fileId={}, newVersion={}", fileId, fileRecord.getVersionNum());
            }
        } catch (Exception e) {
            log.error("更新文件版本异常: fileId={}", fileId, e);
        }
    }

    /**
     * 保存后清理缓存
     */
    private void cleanupAfterSave(OfficeCallbackDTO callbackData) {
        try {
            // 删除缓存的URL
            if (StrUtil.isNotBlank(callbackData.getKey())) {
                onlyOfficeService.delFileUrl(callbackData.getKey());
                onlyOfficeService.delTempFileUrl(callbackData.getKey());
            }

            // 删除编辑锁
            if (StrUtil.isNotBlank(callbackData.getFileId())) {
                onlyOfficeService.delFileEditSign(Long.parseLong(callbackData.getFileId()));
                onlyOfficeService.delFileKey(Long.parseLong(callbackData.getFileId()));
            }

            // 如果是临时文件，删除原文件
            if (callbackData.getTempFileType() != null && callbackData.getTempFileType() == 1) {
                Object tempUrl = onlyOfficeService.getTempFileUrl(callbackData.getKey());
                if (tempUrl != null) {
                    Files.deleteIfExists(Paths.get(tempUrl.toString()));
                    log.info("临时文件已删除: {}", tempUrl);
                }
            }

        } catch (Exception e) {
            log.error("清理缓存异常", e);
        }
    }

    /**
     * 读取请求体
     */
    private String readRequestBody(HttpServletRequest request) throws IOException {
        StringBuilder body = new StringBuilder();
        BufferedReader reader = request.getReader();
        String line;
        while ((line = reader.readLine()) != null) {
            body.append(line);
        }
        return body.toString();
    }

    /**
     * 解析回调数据
     */
    private OfficeCallbackDTO parseCallbackData(String body, HttpServletRequest request) {
        try {
            JSONObject json = JSON.parseObject(body);
            if (json == null) {
                return null;
            }

            return OfficeCallbackDTO.builder()
                    .status(json.getInteger("status"))
                    .key(json.getString("key"))
                    .url(json.getString("url"))
                    .fileId(request.getParameter("fileId"))
                    .fileName(request.getParameter("fileName"))
                    .fileType(request.getParameter("fileType"))
                    .userAccessToken(request.getParameter("userAccessToken"))
                    .userAuthToken(request.getParameter("userAuthToken"))
                    .tempFileType(request.getParameter("tempFileType") != null
                            ? Integer.parseInt(request.getParameter("tempFileType")) : null)
                    .callbackMethod(request.getParameter("callbackMethod"))
                    .userAddress(request.getParameter("userAddress"))
                    .build();

        } catch (Exception e) {
            log.error("解析回调数据异常", e);
            return null;
        }
    }

    /**
     * 文件保存后的回调方法
     */
    public Map<String, Object> onFileSaved(Map<String, String> params) {
        Map<String, Object> result = new HashMap<>();
        try {
            String fileId = params.get("fileId");
            log.info("文件保存回调触发: fileId={}", fileId);

            // 更新文件版本
            updateFileVersion(fileId);

            result.put("code", "0");
            result.put("message", "成功");
        } catch (Exception e) {
            log.error("文件保存回调处理异常", e);
            result.put("code", "1");
            result.put("message", "失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 关闭流
     */
    private void closeQuietly(Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (IOException ignored) {
            }
        }
    }
}

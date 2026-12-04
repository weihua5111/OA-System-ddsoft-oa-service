package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeConversionDTO.*;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SsrfGuard;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 提供文档到PDF/HTML/PNG的转换功能
 */
@Slf4j
@Service
public class OfficeConversionService {
    
    private final OnlyOfficeProperties properties;
    private final RestTemplate restTemplate;
    private final RedissonClient redissonClient;
    private final ObjectMapper objectMapper;
    private final OnlyOfficeUtil onlyOfficeUtil;

    public OfficeConversionService(OnlyOfficeProperties properties,
                                  RestTemplate restTemplate,
                                  RedissonClient redissonClient,
                                  ObjectMapper objectMapper,
                                  OnlyOfficeUtil onlyOfficeUtil) {
        this.properties = properties;
        this.restTemplate = restTemplate;
        this.redissonClient = redissonClient;
        this.objectMapper = objectMapper;
        this.onlyOfficeUtil = onlyOfficeUtil;
    }

    /**
     * 缓存前缀常量
     */
    private static final String PREFIX_CONVERSION_STATUS = "filemanager:onlyoffice:conversion:status:";
    private static final String PREFIX_CONVERSION_RESULT = "filemanager:onlyoffice:conversion:result:";
    private static final String PREFIX_CONVERSION_TASK = "filemanager:onlyoffice:conversion:task:";

    /**
     * 转换状态常量
     */
    private static final String STATUS_PENDING = "pending";
    private static final String STATUS_RUNNING = "running";
    private static final String STATUS_COMPLETED = "completed";
    private static final String STATUS_FAILED = "failed";

    /**
     * 同步转换文档为PDF
     */
    public ConversionResultDTO convertToPdf(String fileUrl) {
        return convert(fileUrl, "pdf");
    }

    /**
     * 同步转换文档为HTML
     */
    public ConversionResultDTO convertToHtml(String fileUrl) {
        return convert(fileUrl, "html");
    }

    /**
     * 同步转换文档为指定格式
     */
    public ConversionResultDTO convert(String fileUrl, String targetFormat) {
        String taskId = IdUtil.fastSimpleUUID();
        long startTime = System.currentTimeMillis();

        try {
            log.info("开始同步转换: taskId={}, fileUrl={}, targetFormat={}", taskId, fileUrl, targetFormat);

            // 初始化任务状态
            initTaskStatus(taskId, fileUrl, targetFormat);

            // 调用OnlyOffice转换API
            OnlyOfficeConversionResponse response = callConversionApi(fileUrl, targetFormat, taskId);

            if (response != null && Boolean.TRUE.equals(response.getEnd())) {
                // 转换完成
                ConversionStatusDTO status = getConversionStatus(taskId);
                status.setStatus(STATUS_COMPLETED);
                status.setResultUrl(response.getFileUrl());
                status.setEndTime(LocalDateTime.now());
                saveTaskStatus(taskId, status);

                long processTime = System.currentTimeMillis() - startTime;
                return buildSuccessResult(taskId, response.getFileUrl(), targetFormat, processTime);
            } else {
                // 转换失败
                ConversionStatusDTO status = new ConversionStatusDTO();
                status.setTaskId(taskId);
                status.setStatus(STATUS_FAILED);
                status.setError("转换未完成或返回异常");
                saveTaskStatus(taskId, status);

                return buildFailedResult(taskId, "转换未完成或返回异常", System.currentTimeMillis() - startTime);
            }

        } catch (Exception e) {
            log.error("转换异常: taskId={}", taskId, e);
            saveTaskStatus(taskId, ConversionStatusDTO.builder()
                    .taskId(taskId)
                    .status(STATUS_FAILED)
                    .error(e.getMessage())
                    .build());

            return buildFailedResult(taskId, e.getMessage(), System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 异步转换文档，返回taskId
     */
    public String submitAsyncConversion(String fileUrl, String targetFormat) {
        String taskId = IdUtil.fastSimpleUUID();

        log.info("提交异步转换任务: taskId={}, fileUrl={}, targetFormat={}", taskId, fileUrl, targetFormat);

        // 初始化任务状态
        ConversionStatusDTO status = ConversionStatusDTO.builder()
                .taskId(taskId)
                .status(STATUS_PENDING)
                .progress(0)
                .sourceUrl(fileUrl)
                .targetFormat(targetFormat)
                .startTime(LocalDateTime.now())
                .build();
        saveTaskStatus(taskId, status);

        // 异步执行转换
        CompletableFuture.runAsync(() -> executeAsyncConversion(taskId, fileUrl, targetFormat));

        return taskId;
    }

    /**
     * 异步转换文档(CompletableFuture版本)
     */
    public CompletableFuture<ConversionResultDTO> convertAsync(String fileUrl, String targetFormat) {
        String taskId = IdUtil.fastSimpleUUID();
        long startTime = System.currentTimeMillis();

        return CompletableFuture.supplyAsync(() -> {
            try {
                log.info("开始异步转换: taskId={}, fileUrl={}", taskId, fileUrl);

                initTaskStatus(taskId, fileUrl, targetFormat);

                OnlyOfficeConversionResponse response = callConversionApi(fileUrl, targetFormat, taskId);

                if (response != null && Boolean.TRUE.equals(response.getEnd())) {
                    long processTime = System.currentTimeMillis() - startTime;
                    ConversionResultDTO result = buildSuccessResult(taskId, response.getFileUrl(), targetFormat, processTime);

                    // 缓存结果
                    cacheConversionResult(taskId, result);

                    return result;
                } else {
                    return buildFailedResult(taskId, "转换未完成", System.currentTimeMillis() - startTime);
                }

            } catch (Exception e) {
                log.error("异步转换异常: taskId={}", taskId, e);
                return buildFailedResult(taskId, e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    /**
     * 生成缩略图
     */
    public ThumbnailResultDTO generateThumbnail(String fileUrl, int width, int height) {
        String taskId = IdUtil.fastSimpleUUID();

        try {
            log.info("生成缩略图: taskId={}, fileUrl={}, width={}, height={}", taskId, fileUrl, width, height);

            // 调用OnlyOffice缩略图API (PNG格式)
            String resultUrl = callThumbnailApi(fileUrl, width, height);

            if (StrUtil.isNotBlank(resultUrl)) {
                return ThumbnailResultDTO.builder()
                        .thumbnailUrl(resultUrl)
                        .width(width)
                        .height(height)
                        .build();
            } else {
                return ThumbnailResultDTO.builder()
                        .build();
            }

        } catch (Exception e) {
            log.error("生成缩略图异常: taskId={}", taskId, e);
            return ThumbnailResultDTO.builder()
                    .build();
        }
    }

    /**
     * 获取转换状态
     */
    public ConversionStatusDTO getConversionStatus(String taskId) {
        String cacheKey = PREFIX_CONVERSION_STATUS + taskId;
        RBucket<String> bucket = redissonClient.getBucket(cacheKey);

        String statusJson = bucket.get();
        if (StrUtil.isBlank(statusJson)) {
            return ConversionStatusDTO.builder()
                    .taskId(taskId)
                    .status(STATUS_PENDING)
                    .progress(0)
                    .error("任务不存在或已过期")
                    .build();
        }

        try {
            return objectMapper.readValue(statusJson, ConversionStatusDTO.class);
        } catch (Exception e) {
            log.error("解析转换状态失败: taskId={}", taskId, e);
            return ConversionStatusDTO.builder()
                    .taskId(taskId)
                    .status(STATUS_PENDING)
                    .error("状态解析失败")
                    .build();
        }
    }

    /**
     * 获取转换结果
     */
    public ConversionResultDTO getConversionResult(String taskId) {
        String cacheKey = PREFIX_CONVERSION_RESULT + taskId;
        RBucket<String> bucket = redissonClient.getBucket(cacheKey);

        String resultJson = bucket.get();
        if (StrUtil.isBlank(resultJson)) {
            // 尝试从状态中获取
            ConversionStatusDTO status = getConversionStatus(taskId);
            if (status != null && STATUS_COMPLETED.equals(status.getStatus())) {
                return ConversionResultDTO.builder()
                        .taskId(taskId)
                        .status(STATUS_COMPLETED)
                        .progress(100)
                        .convertedFileUrl(status.getResultUrl())
                        .fileSize(status.getFileSize())
                        .build();
            }
            return null;
        }

        try {
            return objectMapper.readValue(resultJson, ConversionResultDTO.class);
        } catch (Exception e) {
            log.error("解析转换结果失败: taskId={}", taskId, e);
            return null;
        }
    }

    /**
     * 下载转换后的文件
     */
    public byte[] downloadConvertedFile(String taskId) {
        ConversionResultDTO result = getConversionResult(taskId);
        if (result == null || StrUtil.isBlank(result.getConvertedFileUrl())) {
            return null;
        }

        try {
            // 安全加固（20261113 审计 P1-12）：resultUrl 来自 DS 响应，回源抓取前锚定到 DS 主机防 SSRF
            assertResultUrlAllowed(result.getConvertedFileUrl());
            return restTemplate.getForObject(URI.create(result.getConvertedFileUrl()), byte[].class);
        } catch (Exception e) {
            log.error("下载转换文件失败: taskId={}", taskId, e);
            return null;
        }
    }

    // ==================== 私有方法 ====================

    /**
     * 安全加固（20261113 审计 P1-12）：fileUrl 主机锚定。
     *
     * <p>转换/缩略图接口把用户可控的 fileUrl 透传给 OnlyOffice DS 回源抓取，构成 SSRF。
     * 合法 fileUrl 指向本站后端文件下载端点（{@code file-download-url} 主机），
     * 不能盲用 {@link SsrfGuard}（它会拦内网地址，误伤正常转换）。此处锚定到配置的后端主机：
     * 主机匹配放行；不匹配拒绝；未配置锚点时回退通用 SsrfGuard（宁可拒绝也不放行任意地址）。
     */
    private void assertFileUrlAllowed(String fileUrl) {
        assertHostAnchored(fileUrl, backendAnchorHost(), "文件URL");
    }

    /** resultUrl 来自 DS 响应，回源抓取前锚定到 DS 主机（{@code api-url}）。 */
    private void assertResultUrlAllowed(String resultUrl) {
        assertHostAnchored(resultUrl, hostOf(properties.getApiUrl()), "转换结果URL");
    }

    private void assertHostAnchored(String rawUrl, String anchorHost, String label) {
        if (StrUtil.isBlank(rawUrl)) {
            throw new ServiceException(label + "为空");
        }
        URI uri;
        try {
            uri = new URI(rawUrl.trim());
        } catch (Exception e) {
            throw new ServiceException(label + "格式非法");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new ServiceException(label + "仅支持 http/https");
        }
        String host = uri.getHost();
        if (StrUtil.isBlank(host)) {
            throw new ServiceException(label + "缺少主机名");
        }
        if (anchorHost == null) {
            // 无可信锚点：回退通用 SSRF 守卫
            SsrfGuard.assertUrlAllowed(rawUrl);
            return;
        }
        if (!anchorHost.equalsIgnoreCase(host)) {
            throw new ServiceException(label + "主机[" + host + "]不在可信范围[" + anchorHost + "]");
        }
    }

    /** 本站后端主机：优先 file-download-url，回退 callback-url（二者均指向本服务）。 */
    private String backendAnchorHost() {
        String h = hostOf(properties.getFileDownloadUrl());
        return h != null ? h : hostOf(properties.getCallbackUrl());
    }

    /** 取地址主机名；地址为空、格式非法或非 http/https 时返回 null。 */
    private String hostOf(String url) {
        if (StrUtil.isBlank(url)) {
            return null;
        }
        try {
            URI uri = new URI(url.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                return null;
            }
            return uri.getHost();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 初始化任务状态
     */
    private void initTaskStatus(String taskId, String fileUrl, String targetFormat) {
        ConversionStatusDTO status = ConversionStatusDTO.builder()
                .taskId(taskId)
                .status(STATUS_RUNNING)
                .progress(0)
                .sourceUrl(fileUrl)
                .targetFormat(targetFormat)
                .startTime(LocalDateTime.now())
                .build();
        saveTaskStatus(taskId, status);
    }

    /**
     * 保存任务状态到Redis
     */
    private void saveTaskStatus(String taskId, ConversionStatusDTO status) {
        String cacheKey = PREFIX_CONVERSION_STATUS + taskId;
        RBucket<String> bucket = redissonClient.getBucket(cacheKey);
        try {
            String json = objectMapper.writeValueAsString(status);
            bucket.set(json, 30, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.error("保存任务状态失败: taskId={}", taskId, e);
        }
    }

    /**
     * 缓存转换结果
     */
    private void cacheConversionResult(String taskId, ConversionResultDTO result) {
        String cacheKey = PREFIX_CONVERSION_RESULT + taskId;
        RBucket<String> bucket = redissonClient.getBucket(cacheKey);
        try {
            String json = objectMapper.writeValueAsString(result);
            bucket.set(json, 60, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.error("缓存转换结果失败: taskId={}", taskId, e);
        }
    }

    /**
     * 执行异步转换
     */
    private void executeAsyncConversion(String taskId, String fileUrl, String targetFormat) {
        long startTime = System.currentTimeMillis();

        try {
            log.info("执行异步转换: taskId={}", taskId);

            // 更新状态为运行中
            ConversionStatusDTO status = getConversionStatus(taskId);
            status.setStatus(STATUS_RUNNING);
            status.setProgress(10);
            saveTaskStatus(taskId, status);

            // 调用转换API
            OnlyOfficeConversionResponse response = callConversionApi(fileUrl, targetFormat, taskId);

            status.setProgress(90);
            saveTaskStatus(taskId, status);

            if (response != null && Boolean.TRUE.equals(response.getEnd())) {
                long processTime = System.currentTimeMillis() - startTime;

                // 更新状态为完成
                status.setStatus(STATUS_COMPLETED);
                status.setProgress(100);
                status.setResultUrl(response.getFileUrl());
                status.setEndTime(LocalDateTime.now());
                saveTaskStatus(taskId, status);

                // 缓存结果
                ConversionResultDTO result = buildSuccessResult(taskId, response.getFileUrl(), targetFormat, processTime);
                cacheConversionResult(taskId, result);

                log.info("异步转换完成: taskId={}, processTime={}ms", taskId, processTime);

            } else {
                status.setStatus(STATUS_FAILED);
                status.setError("转换未完成");
                saveTaskStatus(taskId, status);

                log.warn("异步转换失败: taskId={}", taskId);
            }

        } catch (Exception e) {
            log.error("异步转换执行异常: taskId={}", taskId, e);

            ConversionStatusDTO status = getConversionStatus(taskId);
            status.setStatus(STATUS_FAILED);
            status.setError(e.getMessage());
            saveTaskStatus(taskId, status);
        }
    }

    /**
     * 调用OnlyOffice转换API
     */
    private OnlyOfficeConversionResponse callConversionApi(String fileUrl, String targetFormat, String taskId) {
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            throw new ServiceException("OnlyOffice API地址未配置");
        }
        // 安全加固（20261113 审计 P1-12）：fileUrl 用户可控且透传给 DS 回源抓取，锚定到本站后端主机防 SSRF
        assertFileUrlAllowed(fileUrl);

        // OnlyOffice 转换API: POST /ConvertService.ashx
        String url = apiUrl.endsWith("/") ? apiUrl + "ConvertService.ashx" : apiUrl + "/ConvertService.ashx";

        // 构建请求体（20261204-chenweihua，参数名按 DS 转换接口的约定，改错会直接失败）：
        //  · async=false：本服务没有回调接收端，async=true 只会建一个空转任务，
        //    响应里 endConvert 永远是 false ⇒ 每次都判「转换未完成」。
        //  · outputtype 是**扁平的小写字符串**（"pdf"），不是 {type:"pdf"} 这种对象；
        //    写成对象 DS 认不出来，会当成没指定输出格式。
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("async", false);
        requestBody.put("key", taskId);
        requestBody.put("url", fileUrl);
        requestBody.put("outputtype", targetFormat);

        // JWT：DS 侧 token.request.inBody=true，转换请求必须把签名后的 token 放进请求体，
        // payload 就是本次请求的参数；密钥用的是编辑器同一个 flowengine.onlyoffice.jwt-secret。
        // 没配密钥（或 OnlyOffice 总开关关闭）时 createToken 返回 null，此时不带 token 直接发。
        String token = onlyOfficeUtil.createToken(new HashMap<>(requestBody));
        if (StrUtil.isNotBlank(token)) {
            requestBody.put("token", token);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        // 必须显式要 JSON：DS 的 ConvertService 默认吐 XML（<FileResult>），
        // Jackson 解析不了会直接抛异常，看起来就像"转换服务坏了"。
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        log.debug("调用OnlyOffice转换API: url={}, request={}", url, requestBody);

        ResponseEntity<OnlyOfficeConversionResponse> responseEntity = restTemplate.exchange(
                url,
                HttpMethod.POST,
                entity,
                OnlyOfficeConversionResponse.class
        );

        OnlyOfficeConversionResponse response = responseEntity.getBody();
        log.debug("OnlyOffice转换响应: {}", response);

        return response;
    }

    /**
     * 调用OnlyOffice缩略图API
     */
    private String callThumbnailApi(String fileUrl, int width, int height) {
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            throw new ServiceException("OnlyOffice API地址未配置");
        }
        // 安全加固（20261113 审计 P1-12）：fileUrl 用户可控且透传给 DS 回源抓取，锚定到本站后端主机防 SSRF
        assertFileUrlAllowed(fileUrl);

        // OnlyOffice 缩略图API: GET /thumbnail?url=xxx&width=xxx&height=xxx
        String url = String.format("%s/thumbnail?url=%s&width=%d&height=%d",
                apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl,
                fileUrl, width, height);

        log.debug("调用OnlyOffice缩略图API: url={}", url);

        try {
            ResponseEntity<String> responseEntity = restTemplate.getForEntity(url, String.class);
            if (responseEntity.getStatusCode().is2xxSuccessful()) {
                // 返回缩略图URL（如果是远程返回，可能是base64或URL）
                return responseEntity.getBody();
            }
        } catch (Exception e) {
            log.error("缩略图API调用失败", e);
        }

        return null;
    }

    /**
     * 构建成功结果
     */
    private ConversionResultDTO buildSuccessResult(String taskId, String resultUrl, String targetFormat, long processTime) {
        return ConversionResultDTO.builder()
                .taskId(taskId)
                .status(STATUS_COMPLETED)
                .progress(100)
                .convertedFileUrl(resultUrl)
                .build();
    }

    /**
     * 构建失败结果
     */
    private ConversionResultDTO buildFailedResult(String taskId, String errorMessage, long processTime) {
        return ConversionResultDTO.builder()
                .taskId(taskId)
                .status(STATUS_FAILED)
                .errorMsg(errorMessage)
                .build();
    }

    /**
     * 检查文件格式是否支持转换
     */
    public boolean isConvertible(String extension) {
        if (extension == null) return false;
        String ext = extension.startsWith(".") ? extension.substring(1).toLowerCase() : extension.toLowerCase();
        return properties.getConvertDocsArray() != null &&
               StrUtil.containsIgnoreCase(properties.getConvertDocs(), ext);
    }

    /**
     */
    public ConversionStatusDTO getStatus(String taskId) {
        return getConversionStatus(taskId);
    }

    /**
     */
    public ConversionResultDTO getResult(String taskId) {
        return getConversionResult(taskId);
    }

    /**
     */
    public SupportedFormatsDTO getSupportedFormats() {
        return SupportedFormatsDTO.builder()
                .inputFormats(java.util.Arrays.asList(properties.getConvertDocsArray()))
                .outputFormats(java.util.Arrays.asList("pdf", "html", "png", "jpg"))
                .defaultOutputFormat("pdf")
                .build();
    }
}
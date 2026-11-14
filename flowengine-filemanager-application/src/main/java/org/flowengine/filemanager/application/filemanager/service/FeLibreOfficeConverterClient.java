package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.nio.file.Files;

/**
 * 20261114-chenweihua：LibreOffice 转换容器客户端。
 *
 * <p>封面生成需要把 Office 文档渲染成真实排版，最靠谱的方式是 LibreOffice。
 * 生产上 LibreOffice 跑在独立容器（oa-docker 的 libreoffice-converter），只在 compose
 * 内网可达、不映射宿主端口。本类负责把文件字节 POST 过去，拿回 PDF 字节。</p>
 *
 * <p>约定：{@code flowengine.file.cover.converter-url} 为空即视为未部署该容器，
 * 直接返回 null 让上层降级，不影响应用启动。</p>
 *
 * @author chenweihua
 * @since 2026-11-14
 */
@Slf4j
@Component
public class FeLibreOfficeConverterClient {

    /** 转换服务一次最多接收 100MB，超过直接跳过（封面只是缩略图，不值得为大文件排队） */
    private static final long MAX_SOURCE_BYTES = 100L * 1024 * 1024;

    private final String baseUrl;
    private final String token;
    private final RestTemplate restTemplate;

    public FeLibreOfficeConverterClient(
            @Value("${flowengine.file.cover.converter-url:}") String baseUrl,
            @Value("${flowengine.file.cover.converter-token:}") String token) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        this.token = token == null ? "" : token.trim();
        // 连接 10s：容器内网正常是毫秒级；读取 180s：留给 LibreOffice 冷启动 + 大文档
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(180_000);
        this.restTemplate = new RestTemplate(factory);
    }

    /** 是否配置了转换容器地址与口令（两者都必须有，缺一即视为未部署） */
    public boolean isEnabled() {
        return !baseUrl.isEmpty() && !token.isEmpty();
    }

    /**
     * 把文件交给容器转成 PDF。
     *
     * @return PDF 字节；未部署 / 文件不存在 / 转换失败都返回 null，由调用方降级
     */
    public byte[] convertToPdf(File source) {
        if (!isEnabled() || source == null || !source.isFile()) {
            return null;
        }
        if (source.length() > MAX_SOURCE_BYTES) {
            log.debug("文件超过 100MB，跳过容器转换: {}", source.getName());
            return null;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            // 容器按扩展名决定输入格式；只允许白名单内的扩展名
            headers.set("X-File-Ext", resolveExtension(source.getName()));
            headers.set("X-Auth-Token", token);
            byte[] body = Files.readAllBytes(source.toPath());
            ResponseEntity<byte[]> response = restTemplate.exchange(
                    baseUrl + "/convert", HttpMethod.POST, new HttpEntity<>(body, headers), byte[].class);
            byte[] pdf = response.getBody();
            return pdf == null || pdf.length == 0 ? null : pdf;
        } catch (Exception e) {
            // 容器没起、重启中、转换超时都走这里，只记 warn 后降级，不向上抛
            log.warn("LibreOffice 容器转换失败，降级处理: file={}, err={}", source.getName(), e.getMessage());
            return null;
        }
    }

    /** 取小写扩展名（含点），无扩展名返回空串，容器会直接拒绝 */
    private String resolveExtension(String fileName) {
        int dot = fileName == null ? -1 : fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot).toLowerCase();
    }
}

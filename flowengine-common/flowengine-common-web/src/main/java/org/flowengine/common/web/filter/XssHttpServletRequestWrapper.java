package org.flowengine.common.web.filter;

import cn.hutool.core.io.IoUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.xss.HtmlEscapeUtils;
import org.flowengine.common.core.xss.XssSanitizer;
import org.flowengine.common.web.config.properties.XssConstants;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * XSS 过滤 Request 包装器（增强版）
 *
 * <p>支持三种清理模式：
 * <ul>
 *   <li>STRICT - 严格模式</li>
 *   <li>NORMAL - 普通模式（默认）</li>
 *   <li>RICH_TEXT - 富文本模式</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class XssHttpServletRequestWrapper extends HttpServletRequestWrapper {

    private final String xssMode;

    public XssHttpServletRequestWrapper(HttpServletRequest request) {
        this(request, XssConstants.XSS_MODE_NORMAL);
    }

    public XssHttpServletRequestWrapper(HttpServletRequest request, String mode) {
        super(request);
        this.xssMode = mode != null ? mode : XssConstants.XSS_MODE_NORMAL;
    }

    @Override
    public String getParameter(String name) {
        String value = super.getParameter(name);
        if (value == null) {
            return null;
        }
        return sanitize(value).trim();
    }

    @Override
    public Map<String, String[]> getParameterMap() {
        Map<String, String[]> valueMap = super.getParameterMap();
        if (MapUtil.isEmpty(valueMap)) {
            return valueMap;
        }
        Map<String, String[]> map = new HashMap<>(valueMap.size());
        map.putAll(valueMap);
        for (Map.Entry<String, String[]> entry : map.entrySet()) {
            String[] values = entry.getValue();
            if (values != null) {
                int length = values.length;
                String[] escapedValues = new String[length];
                for (int i = 0; i < length; i++) {
                    escapedValues[i] = sanitize(values[i]).trim();
                }
                map.put(entry.getKey(), escapedValues);
            }
        }
        return map;
    }

    @Override
    public String[] getParameterValues(String name) {
        String[] values = super.getParameterValues(name);
        if (ArrayUtil.isEmpty(values)) {
            return values;
        }
        int length = values.length;
        String[] escapedValues = new String[length];
        for (int i = 0; i < length; i++) {
            escapedValues[i] = sanitize(values[i]).trim();
        }
        return escapedValues;
    }

    @Override
    public ServletInputStream getInputStream() throws IOException {
        // 非json类型，直接返回
        if (!isJsonRequest()) {
            return super.getInputStream();
        }

        // 为空，直接返回
        String json = StrUtil.str(IoUtil.readBytes(super.getInputStream(), false), StandardCharsets.UTF_8);
        if (StrUtil.isBlank(json)) {
            return super.getInputStream();
        }

        // XSS 过滤（针对 JSON 特殊处理）
        String sanitized = sanitizeJson(json);
        byte[] jsonBytes = sanitized.getBytes(StandardCharsets.UTF_8);
        final ByteArrayInputStream bis = IoUtil.toStream(jsonBytes);

        return new ServletInputStream() {
            @Override
            public boolean isFinished() {
                return true;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public int available() throws IOException {
                return jsonBytes.length;
            }

            @Override
            public void setReadListener(ReadListener readListener) {
            }

            @Override
            public int read() throws IOException {
                return bis.read();
            }
        };
    }

    /**
     * 根据 XSS 模式清理 HTML
     */
    private String sanitize(String value) {
        switch (xssMode) {
            case XssConstants.XSS_MODE_STRICT:
                return XssSanitizer.sanitizeStrict(value);
            case XssConstants.XSS_MODE_RICH:
                return XssSanitizer.sanitizeRichText(value);
            case XssConstants.XSS_MODE_NORMAL:
            default:
                return XssSanitizer.sanitizeNormal(value);
        }
    }

    /**
     * 清理 JSON 请求体 - 仅清理字符串值，不破坏 JSON 结构
     */
    private String sanitizeJson(String json) {
        try {
            return JsonHelper.sanitizeJsonValues(json, xssMode);
        } catch (Exception e) {
            log.warn("JSON sanitization failed, returning original: {}", e.getMessage());
            return json;
        }
    }

    /**
     * 是否是 Json 请求
     */
    public boolean isJsonRequest() {
        String header = super.getHeader(HttpHeaders.CONTENT_TYPE);
        return StrUtil.isNotBlank(header) && header.toLowerCase().startsWith(MediaType.APPLICATION_JSON_VALUE.toLowerCase());
    }
}

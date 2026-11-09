package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.xss.XssSanitizer;
import org.flowengine.system.domain.WecomServicesConfig;
import org.flowengine.system.domain.bo.WecomServicesConfigBo;
import org.flowengine.system.domain.vo.WecomServicesConfigVo;
import org.flowengine.system.mapper.WecomServicesConfigMapper;
import org.flowengine.system.service.IWecomServicesConfigService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 企业微信服务页配置服务实现。
 */
@Service
@RequiredArgsConstructor
public class WecomServicesConfigServiceImpl implements IWecomServicesConfigService {

    /** 整表只存一行，主键是业务常量而非雪花 ID */
    private static final String CONFIG_KEY = "wecom_services";

    /** 后台下拉与展示端同一上限：服务支持最多 4 个应用入口 */
    private static final int MAX_APP_COUNT = 4;

    /** 富文本按页面实际渲染容量设限，避免单行配置无限膨胀 */
    private static final int MAX_HTML_LENGTH = 20000;

    private static final Pattern ID_PATTERN = Pattern.compile("\\d{1,32}");

    private final WecomServicesConfigMapper mapper;

    @Override
    public WecomServicesConfigVo get() {
        WecomServicesConfig entity = mapper.selectById(CONFIG_KEY);
        WecomServicesConfigVo vo = new WecomServicesConfigVo();
        vo.setCarouselId(entity == null ? "" : emptyIfNull(entity.getCarouselId()));
        vo.setInfoColumnId(entity == null ? "" : emptyIfNull(entity.getInfoColumnId()));
        vo.setHelpColumnId(entity == null ? "" : emptyIfNull(entity.getHelpColumnId()));
        vo.setServiceImage(entity == null ? "" : emptyIfNull(entity.getServiceImage()));
        vo.setServiceHtml(entity == null ? "" : emptyIfNull(entity.getServiceHtml()));
        vo.setAppIds(parseAppIds(entity == null ? "" : entity.getAppIds()));
        vo.setUpdateTime(entity == null ? null : entity.getUpdateTime());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(WecomServicesConfigBo bo) {
        List<String> appIds = normalizeAppIds(bo.getAppIds());
        // 该接口在 xss.excludeUrls 中豁免了过滤器，落库前必须自己按富文本白名单清洗，
        // 否则 serviceHtml 里的 script/iframe 会随 v-html 原样执行。
        String html = XssSanitizer.sanitizeRichText(emptyIfNull(bo.getServiceHtml()));
        if (html.length() > MAX_HTML_LENGTH) {
            throw new ServiceException("服务支持文本长度不能超过 20000 字符");
        }

        WecomServicesConfig entity = new WecomServicesConfig();
        entity.setConfigKey(CONFIG_KEY);
        entity.setCarouselId(normalizeId(bo.getCarouselId()));
        entity.setInfoColumnId(normalizeId(bo.getInfoColumnId()));
        entity.setHelpColumnId(normalizeId(bo.getHelpColumnId()));
        entity.setServiceImage(emptyIfNull(bo.getServiceImage()).trim());
        entity.setServiceHtml(html);
        entity.setAppIds(String.join(",", appIds));
        entity.setUpdateTime(LocalDateTime.now());

        WecomServicesConfig existed = mapper.selectById(CONFIG_KEY);
        if (existed == null) {
            entity.setCreateTime(entity.getUpdateTime());
            mapper.insert(entity);
        } else {
            entity.setCreateTime(existed.getCreateTime());
            mapper.updateById(entity);
        }
    }

    // ==================== 私有方法 ====================

    private List<String> normalizeAppIds(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> ids = raw.stream()
            .filter(id -> id != null && !id.isBlank())
            .map(String::trim)
            .filter(id -> ID_PATTERN.matcher(id).matches())
            .distinct()
            .toList();
        if (ids.size() > MAX_APP_COUNT) {
            throw new ServiceException("服务支持最多只能配置 4 个应用");
        }
        return ids;
    }

    private String normalizeId(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String id = raw.trim();
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new ServiceException("轮播或信息栏目 ID 格式不正确");
        }
        return id;
    }

    private List<String> parseAppIds(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
            .map(String::trim)
            .filter(id -> !id.isEmpty())
            .toList();
    }

    private String emptyIfNull(String value) {
        return value == null ? "" : value;
    }
}

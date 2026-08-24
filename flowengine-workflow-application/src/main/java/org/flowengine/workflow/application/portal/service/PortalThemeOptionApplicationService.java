package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.portal.dto.PortalThemeOptionDTO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 门户主题应用服务
 */
@Service
@RequiredArgsConstructor
public class PortalThemeOptionApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PortalThemeOptionApplicationService.class);

    /**
     * 获取所有可用主题（预置主题列表）
     */
    public List<PortalThemeOptionDTO> getAllThemes() {
        log.info("获取所有可用主题");
        return PortalThemeOptionDTO.PRESET_THEMES;
    }

    /**
     * 根据主题Key获取主题
     */
    public PortalThemeOptionDTO getThemeByKey(String themeKey) {
        log.info("获取主题: themeKey={}", themeKey);
        return PortalThemeOptionDTO.PRESET_THEMES.stream()
            .filter(t -> t.getThemeKey().equals(themeKey))
            .findFirst()
            .orElse(null);
    }

    /**
     * 获取默认主题
     */
    public PortalThemeOptionDTO getDefaultTheme() {
        log.info("获取默认主题");
        return PortalThemeOptionDTO.PRESET_THEMES.stream()
            .filter(t -> t.getIsDefault() != null && t.getIsDefault() == 1)
            .findFirst()
            .orElse(PortalThemeOptionDTO.PRESET_THEMES.get(0));
    }

    /**
     * 获取亮色主题列表
     */
    public List<PortalThemeOptionDTO> getLightThemes() {
        log.info("获取亮色主题列表");
        return PortalThemeOptionDTO.PRESET_THEMES.stream()
            .filter(t -> "light".equals(t.getThemeType()))
            .toList();
    }

    /**
     * 获取暗色主题列表
     */
    public List<PortalThemeOptionDTO> getDarkThemes() {
        log.info("获取暗色主题列表");
        return PortalThemeOptionDTO.PRESET_THEMES.stream()
            .filter(t -> "dark".equals(t.getThemeType()))
            .toList();
    }
}

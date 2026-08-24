package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 门户主题配置数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PortalThemeOptionDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String themeKey;
    private String themeName;
    private String themeType;
    private String primaryColor;
    private String logo;
    private String favicon;
    private String customCss;
    private String configData;
    private Integer isDefault;
    private Integer status;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private String themeKey;
        private String themeName;
        private String themeType;
        private String primaryColor;
        private String logo;
        private String favicon;
        private String customCss;
        private String configData;
        private Integer isDefault;
        private Integer status;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder themeKey(String themeKey) { this.themeKey = themeKey; return this; }
        public Builder themeName(String themeName) { this.themeName = themeName; return this; }
        public Builder themeType(String themeType) { this.themeType = themeType; return this; }
        public Builder primaryColor(String primaryColor) { this.primaryColor = primaryColor; return this; }
        public Builder logo(String logo) { this.logo = logo; return this; }
        public Builder favicon(String favicon) { this.favicon = favicon; return this; }
        public Builder customCss(String customCss) { this.customCss = customCss; return this; }
        public Builder configData(String configData) { this.configData = configData; return this; }
        public Builder isDefault(Integer isDefault) { this.isDefault = isDefault; return this; }
        public Builder status(Integer status) { this.status = status; return this; }

        public PortalThemeOptionDTO build() {
            return new PortalThemeOptionDTO(id, themeKey, themeName, themeType, primaryColor,
                logo, favicon, customCss, configData, isDefault, status);
        }
    }

    /**
     * 预置主题常量
     */
    public static final List<PortalThemeOptionDTO> PRESET_THEMES = List.of(
        PortalThemeOptionDTO.builder()
            .themeKey("light")
            .themeName("明亮主题")
            .themeType("light")
            .primaryColor("#1890ff")
            .isDefault(1)
            .status(1)
            .build(),
        PortalThemeOptionDTO.builder()
            .themeKey("dark")
            .themeName("深色主题")
            .themeType("dark")
            .primaryColor("#1890ff")
            .isDefault(0)
            .status(1)
            .build(),
        PortalThemeOptionDTO.builder()
            .themeKey("ocean")
            .themeName("海洋蓝")
            .themeType("light")
            .primaryColor("#0066cc")
            .isDefault(0)
            .status(1)
            .build(),
        PortalThemeOptionDTO.builder()
            .themeKey("forest")
            .themeName("森林绿")
            .themeType("light")
            .primaryColor("#52c41a")
            .isDefault(0)
            .status(1)
            .build(),
        PortalThemeOptionDTO.builder()
            .themeKey("sunset")
            .themeName("晚霞橙")
            .themeType("light")
            .primaryColor("#fa8c16")
            .isDefault(0)
            .status(1)
            .build()
    );
}

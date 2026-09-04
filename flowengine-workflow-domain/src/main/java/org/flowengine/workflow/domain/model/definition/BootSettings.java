package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 引导配置领域模型
 * 
 * 开发时间：2026-09-04
 * 职责：引导配置的核心领域对象，包含流程引导相关的配置信息
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BootSettings {

    private Long id;
    private String definitionId;
    private String bootCreateStatus;
    private String traditionCreateStatus;
    private String bootCreateValue;
    private String traditionCreateValue;
    private String css;
    private String tabCss;
    private String title;
    private String content;
    private String backgroundPicture;
    private String headSetting;
    private String tabSetting;
    private String rightSetting;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    /**
     * 判断是否启用引导新建
     * @return 是否启用
     */
    public boolean isBootCreateEnabled() {
        return "1".equals(bootCreateStatus);
    }

    /**
     * 判断是否启用传统新建
     * @return 是否启用
     */
    public boolean isTraditionCreateEnabled() {
        return "1".equals(traditionCreateStatus);
    }
}
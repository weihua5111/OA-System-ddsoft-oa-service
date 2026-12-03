package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** InfoColumn（domain 模型，字段严格对齐 InfoColumnPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoColumn {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private String moduleId;
    private String name;
    private Integer sort;
    private String managerAuth;
    private Integer backgroundType;
    private String backgroundColor;
    private String backgroundImage;
    private String description;
    private String logo;
    private String application;
    private String applicationName;
    private String title;
    private String fontSize;
    private String fontColor;
    private String userList;
}

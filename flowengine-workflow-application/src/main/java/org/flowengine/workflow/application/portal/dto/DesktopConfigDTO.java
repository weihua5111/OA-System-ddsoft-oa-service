package org.flowengine.workflow.application.portal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 桌面配置数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DesktopConfigDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String userId;
    private Integer configType;
    private String configName;
    private String configData;
    private Integer isDefault;
    private Integer sortOrder;
    private Integer status;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private String userId;
        private Integer configType;
        private String configName;
        private String configData;
        private Integer isDefault;
        private Integer sortOrder;
        private Integer status;
        private String createBy;
        private LocalDateTime createTime;
        private String updateBy;
        private LocalDateTime updateTime;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder userId(String userId) { this.userId = userId; return this; }
        public Builder configType(Integer configType) { this.configType = configType; return this; }
        public Builder configName(String configName) { this.configName = configName; return this; }
        public Builder configData(String configData) { this.configData = configData; return this; }
        public Builder isDefault(Integer isDefault) { this.isDefault = isDefault; return this; }
        public Builder sortOrder(Integer sortOrder) { this.sortOrder = sortOrder; return this; }
        public Builder status(Integer status) { this.status = status; return this; }
        public Builder createBy(String createBy) { this.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }
        public Builder updateBy(String updateBy) { this.updateBy = updateBy; return this; }
        public Builder updateTime(LocalDateTime updateTime) { this.updateTime = updateTime; return this; }

        public DesktopConfigDTO build() {
            return new DesktopConfigDTO(id, userId, configType, configName, configData,
                isDefault, sortOrder, status, createBy, createTime, updateBy, updateTime);
        }
    }
}

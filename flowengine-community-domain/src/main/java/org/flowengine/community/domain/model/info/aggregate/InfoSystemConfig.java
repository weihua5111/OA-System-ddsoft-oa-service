package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** InfoSystemConfig（domain 模型，字段严格对齐 InfoSystemConfigPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoSystemConfig {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private String configKey;
    private String configValue;
    private String remark;
}

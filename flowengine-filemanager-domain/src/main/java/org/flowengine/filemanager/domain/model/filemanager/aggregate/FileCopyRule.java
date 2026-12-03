package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/**
 * FileCopyRule（domain 模型）。
 *
 * <p>字段严格对齐 infrastructure 的 FeFileCopyRulePO，保证直接序列化时 JSON 形状不变。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileCopyRule {

    private Long id;
    private String ruleName;
    private String ruleType;
    private String copyMode;
    private Long targetLibraryId;
    private Long targetFolderId;
    private Integer retainDays;
    private String autoDeleteOldVersion;
    private String status;
    private Integer priority;
    private String description;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}

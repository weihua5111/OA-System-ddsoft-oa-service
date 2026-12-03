package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** Questionnaire（domain 模型，字段严格对齐 QuestionnairePO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Questionnaire {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private String title;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String state;
    private String anonymous;
    private Integer submittedCount;
    private String userId;
    private String userName;
}

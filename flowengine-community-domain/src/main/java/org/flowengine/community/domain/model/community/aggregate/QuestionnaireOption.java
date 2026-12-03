package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** QuestionnaireOption（domain 模型，字段严格对齐 QuestionnaireOptionPO）。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionnaireOption {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private Long questionId;
    private String optionContent;
    private Integer selectCount;
    private Integer sort;
}

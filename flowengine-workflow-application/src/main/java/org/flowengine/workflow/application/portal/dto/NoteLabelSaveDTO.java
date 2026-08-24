package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 笔记标签保存请求对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteLabelSaveDTO {

    private Integer operationType;
    private String labelName;
    private String labelColor;
}

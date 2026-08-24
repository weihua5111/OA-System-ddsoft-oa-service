package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 笔记保存请求对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteSaveDTO {

    private Long id;
    private String noteTitle;
    private String noteContent;
    private String noteLabel;
    private Integer operationType;
}

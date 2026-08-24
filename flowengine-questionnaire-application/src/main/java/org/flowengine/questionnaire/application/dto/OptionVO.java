package org.flowengine.questionnaire.application.dto;

import lombok.Data;

/**
 * 选项响应VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class OptionVO {

    private String id;
    private String content;
    private String value;
    private Integer sortOrder;
    private Boolean isDefault;
}

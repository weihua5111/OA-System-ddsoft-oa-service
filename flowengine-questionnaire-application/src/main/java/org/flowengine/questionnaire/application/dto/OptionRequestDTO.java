package org.flowengine.questionnaire.application.dto;

import lombok.Data;

/**
 * 选项请求DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class OptionRequestDTO {

    /**
     * 选项内容
     */
    private String content;

    /**
     * 选项值
     */
    private String value;

    /**
     * 是否默认选中
     */
    private Boolean isDefault = false;
}

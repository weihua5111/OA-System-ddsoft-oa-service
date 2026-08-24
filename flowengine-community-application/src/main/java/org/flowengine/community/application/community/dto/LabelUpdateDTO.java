package org.flowengine.community.application.community.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 标签更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class LabelUpdateDTO {

    /**
     * 标签名称
     */
    @Size(max = 20, message = "标签名称不能超过20个字符")
    private String labelName;

    /**
     * 标签颜色
     */
    private String labelColor;

    /**
     * 排序
     */
    private Integer sort;
}

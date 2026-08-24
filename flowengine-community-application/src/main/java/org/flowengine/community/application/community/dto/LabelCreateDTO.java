package org.flowengine.community.application.community.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 标签创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class LabelCreateDTO {

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 标签名称
     */
    @NotBlank(message = "标签名称不能为空")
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

package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 任务检查清单DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@lombok.Data
public final class OaTaskCheckListDTO {

    /** 检查项ID */
    private String id;

    /** 任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    /** 检查项内容 */
    @NotBlank(message = "检查项内容不能为空")
    @Size(max = 500, message = "检查项内容长度不能超过500")
    private String content;

    /** 排序 */
    private Integer sort;

    /** 是否完成: 0否 1是 */
    private Integer isChecked;
}

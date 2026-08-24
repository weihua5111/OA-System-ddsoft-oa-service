package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 小组创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "小组创建DTO")
public class GroupCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "小组名称不能为空")
    @Size(max = 50, message = "小组名称长度不能超过50")
    @Schema(description = "小组名称")
    private String groupName;

    @Size(max = 500, message = "小组描述长度不能超过500")
    @Schema(description = "小组描述")
    private String description;

    @Schema(description = "小组头像")
    private String avatar;

    @Schema(description = "是否公开: 0-私密, 1-公开")
    private Integer isPublic = 1;

    @Schema(description = "加入方式: 0-自由加入, 1-需要审核")
    private Integer joinType;

    @Schema(description = "名称")
    private String name;
}

package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 小组更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "小组更新DTO")
public class GroupUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "小组ID")
    private Long id;

    @Schema(description = "小组名称")
    private String name;

    @Schema(description = "小组描述")
    private String description;

    @Schema(description = "小组头像")
    private String avatar;

    @Schema(description = "是否公开")
    private Integer isPublic;

    @Schema(description = "加入方式")
    private Integer joinType;
}

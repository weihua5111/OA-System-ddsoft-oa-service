package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;

/**
 * 小组查询 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "小组查询DTO")
public class GroupQueryDTO extends PageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关键词（小组名称/描述）")
    private String keyword;

    @Schema(description = "小组状态: 0-禁用, 1-启用")
    private Integer status;

    @Schema(description = "创建者ID")
    private String creatorId;
}

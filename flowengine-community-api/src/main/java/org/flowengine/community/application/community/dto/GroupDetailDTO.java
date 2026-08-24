package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 小组详情 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "小组详情DTO")
public class GroupDetailDTO implements Serializable {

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

    @Schema(description = "成员数量")
    private Integer memberCount;

    @Schema(description = "文章数量")
    private Integer articleCount;

    @Schema(description = "创建者ID")
    private String creatorId;

    @Schema(description = "创建者名称")
    private String creatorName;

    @Schema(description = "创建时间")
    private Long createTime;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "是否公开")
    private Integer isPublic;
}

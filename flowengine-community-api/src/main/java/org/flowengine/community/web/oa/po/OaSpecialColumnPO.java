package org.flowengine.community.web.oa.po;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA专题专栏 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "OA专题专栏PO")
public class OaSpecialColumnPO {

    @Schema(description = "专栏ID")
    private Long id;

    @Schema(description = "专栏名称")
    private String name;

    @Schema(description = "专栏描述")
    private String description;

    @Schema(description = "封面图")
    private String coverUrl;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
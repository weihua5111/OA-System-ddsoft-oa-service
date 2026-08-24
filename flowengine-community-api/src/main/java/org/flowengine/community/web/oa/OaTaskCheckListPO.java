package org.flowengine.community.web.oa;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务检查项 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "OA任务检查项PO")
public class OaTaskCheckListPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "检查项ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "检查项内容")
    private String content;

    @Schema(description = "是否完成")
    private Boolean isDone;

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
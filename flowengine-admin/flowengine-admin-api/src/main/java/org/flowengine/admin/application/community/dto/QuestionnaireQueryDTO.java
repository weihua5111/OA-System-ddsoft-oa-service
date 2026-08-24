package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 问卷调查分页查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问卷调查分页查询DTO")
public class QuestionnaireQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码", example = "1")
    private Integer pageNo = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "问卷标题")
    private String title;

    @Schema(description = "问卷状态")
    private String status;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "开始日期")
    private String startDate;

    @Schema(description = "结束日期")
    private String endDate;
}

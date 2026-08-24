package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 投票创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "投票创建DTO")
public class VoteCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "投票ID，更新时必填")
    private Long id;

    @NotBlank(message = "投票标题不能为空")
    @Size(max = 200, message = "投票标题长度不能超过200")
    @Schema(description = "投票标题")
    private String title;

    @Schema(description = "投票描述")
    private String description;

    @Schema(description = "投票类型: 1-单选, 2-多选")
    private Integer voteType;

    @Schema(description = "投票选项，JSON数组")
    private String options;

    @Schema(description = "开始时间")
    private Long startTime;

    @Schema(description = "结束时间")
    private Long endTime;

    @Schema(description = "是否多选")
    private Integer allowMultiSelect;

    @Schema(description = "最大选择数")
    private Integer maxSelect;

    @Schema(description = "是否匿名投票")
    private Integer isAnonymous;
}
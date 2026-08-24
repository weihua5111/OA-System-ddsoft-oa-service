package org.flowengine.admin.application.recruit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 招聘信息查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "招聘信息查询DTO")
public class RecruitPostQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "岗位名称")
    private String postName;

    @Schema(description = "职位类型")
    private String postType;

    @Schema(description = "工作地点")
    private String workAddress;

    @Schema(description = "薪资最低")
    private Long salaryMin;

    @Schema(description = "薪资最高")
    private Long salaryMax;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "关键词")
    private String keyword;
}

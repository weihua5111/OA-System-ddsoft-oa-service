package org.flowengine.admin.application.recruit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 招聘信息保存/更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "招聘信息保存/更新DTO")
public class RecruitPostSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    @NotBlank(message = "岗位名称不能为空")
    @Size(min = 1, max = 100, message = "岗位名称长度必须在1-100之间")
    @Schema(description = "岗位名称")
    private String postName;

    @Schema(description = "岗位编码")
    private String postCode;

    @NotNull(message = "招聘人数不能为空")
    @Schema(description = "招聘人数")
    private Integer recruitNum;

    @Schema(description = "薪资范围-最低")
    private BigDecimal salaryMin;

    @Schema(description = "薪资范围-最高")
    private BigDecimal salaryMax;

    @Schema(description = "薪资单位（月薪/年薪）")
    private String salaryUnit;

    @Schema(description = "工作地点")
    private String workAddress;

    @Schema(description = "职位类型（全职/兼职/实习）")
    private String postType;

    @Schema(description = "学历要求")
    private String education;

    @Schema(description = "工作经验")
    private String workExperience;

    @Schema(description = "年龄要求")
    private String ageRequirement;

    @Schema(description = "岗位描述")
    private String postDescription;

    @Schema(description = "任职要求")
    private String requirements;

    @Schema(description = "福利待遇")
    private String benefits;

    @Schema(description = "联系方式")
    private String contact;

    @Schema(description = "联系邮箱")
    private String contactEmail;

    @Schema(description = "联系电话")
    private String contactPhone;

    @Schema(description = "招聘状态（0-下架 1-招聘中 2-已招满）")
    private String status;

    @Schema(description = "置顶状态（0-否 1-是）")
    private String isTop;

    @Schema(description = "发布开始时间")
    private LocalDateTime publishStartTime;

    @Schema(description = "发布结束时间")
    private LocalDateTime publishEndTime;

    @Schema(description = "备注")
    private String remark;
}

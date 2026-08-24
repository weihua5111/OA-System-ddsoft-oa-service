package org.flowengine.admin.application.recruit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 简历保存/更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "简历保存/更新DTO")
public class ResumeSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    @NotBlank(message = "姓名不能为空")
    @Size(min = 1, max = 50, message = "姓名长度必须在1-50之间")
    @Schema(description = "求职者姓名")
    private String name;

    @Schema(description = "性别")
    private String sex;

    @Schema(description = "年龄")
    private Integer age;

    @NotBlank(message = "联系电话不能为空")
    @Schema(description = "联系电话")
    private String phone;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "最高学历")
    private String education;

    @Schema(description = "毕业院校")
    private String school;

    @Schema(description = "所学专业")
    private String major;

    @Schema(description = "工作年限")
    private Integer workYears;

    @Schema(description = "当前公司")
    private String currentCompany;

    @Schema(description = "当前职位")
    private String currentPosition;

    @Schema(description = "期望薪资-最低")
    private BigDecimal expectedSalaryMin;

    @Schema(description = "期望薪资-最高")
    private BigDecimal expectedSalaryMax;

    @Schema(description = "期望职位")
    private String expectedPosition;

    @Schema(description = "期望工作地点")
    private String expectedLocation;

    @Schema(description = "简历文件路径")
    private String resumeFile;

    @Schema(description = "简历文件名称")
    private String resumeFileName;

    @Schema(description = "求职意向岗位ID")
    private Long targetPostId;

    @Schema(description = "求职意向岗位名称")
    private String targetPostName;

    @Schema(description = "个人优势")
    private String selfEvaluation;

    @Schema(description = "工作经历")
    private String workExperience;

    @Schema(description = "项目经验")
    private String projectExperience;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "审核状态")
    private String auditStatus;
}

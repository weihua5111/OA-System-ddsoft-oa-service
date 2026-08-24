package org.flowengine.admin.web.personnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 员工批量导入请求 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "员工批量导入请求")
public class EmployeeImportDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "导入的员工列表")
    private List<EmployeeImportItem> items;

    @Schema(description = "覆盖模式: true-覆盖已有数据 false-跳过已存在")
    private Boolean overwriteMode = false;

    @Schema(description = "验证模式: true-仅验证 false-验证并导入")
    private Boolean validateOnly = false;

    @Data
    public static class EmployeeImportItem {
        @Schema(description = "姓名", required = true)
        private String personnelName;

        @Schema(description = "登录账号")
        private String loginName;

        @Schema(description = "工号")
        private String no;

        @Schema(description = "性别: 0-未知 1-男 2-女")
        private String gender;

        @Schema(description = "手机号")
        private String phone;

        @Schema(description = "邮箱")
        private String email;

        @Schema(description = "身份证号")
        private String idCard;

        @Schema(description = "出生日期")
        private String birthday;

        @Schema(description = "民族")
        private String nation;

        @Schema(description = "籍贯")
        private String nativePlace;

        @Schema(description = "婚姻状态: 0-未婚 1-已婚 2-离婚 3-丧偶")
        private String maritalStatus;

        @Schema(description = "部门名称")
        private String departmentName;

        @Schema(description = "岗位名称")
        private String postName;

        @Schema(description = "入职日期")
        private String entryDate;

        @Schema(description = "在职状态: 0-离职 1-在职 2-停薪 3-离退 4-实习")
        private String onJobStatus;

        @Schema(description = "合同类型")
        private String contractType;

        @Schema(description = "合同开始日期")
        private String contractStart;

        @Schema(description = "合同结束日期")
        private String contractEnd;

        @Schema(description = "薪资")
        private java.math.BigDecimal salary;

        @Schema(description = "学历")
        private String education;

        @Schema(description = "毕业院校")
        private String graduateSchool;

        @Schema(description = "专业")
        private String major;
    }
}

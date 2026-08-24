package org.flowengine.admin.web.personnel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.admin.domain.model.personnel.entity.EmployeePO;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeEducationPO;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeFamilyPO;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeWorkPO;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 员工综合档案详情 VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "员工综合档案详情")
public class EmployeeDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "员工基本信息")
    private EmployeePO baseInfo;

    @Schema(description = "工作经历列表")
    private List<EmployeeWorkPO> workList;

    @Schema(description = "家庭成员列表")
    private List<EmployeeFamilyPO> familyList;

    @Schema(description = "学历信息列表")
    private List<EmployeeEducationPO> educationList;

    @Schema(description = "关联的用户ID")
    private Long userId;

    @Schema(description = "关联的系统用户信息")
    private UserInfo userInfo;

    @Data
    public static class UserInfo {
        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "用户昵称")
        private String nickName;

        @Schema(description = "用户邮箱")
        private String email;

        @Schema(description = "手机号码")
        private String phonenumber;

        @Schema(description = "用户性别")
        private String sex;

        @Schema(description = "头像URL")
        private String avatar;

        @Schema(description = "用户状态")
        private String status;

        @Schema(description = "最后登录IP")
        private String loginIp;

        @Schema(description = "最后登录时间")
        private String loginDate;
    }
}

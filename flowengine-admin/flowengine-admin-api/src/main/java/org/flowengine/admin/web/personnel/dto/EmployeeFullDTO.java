package org.flowengine.admin.web.personnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.admin.domain.model.personnel.entity.EmployeePO;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeFamilyPO;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeWorkPO;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 员工综合档案保存 DTO（支持关联信息）
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "员工综合档案保存请求")
public class EmployeeFullDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "员工基本信息")
    private EmployeePO employee;

    @Schema(description = "工作经历列表")
    private List<EmployeeWorkPO> workList;

    @Schema(description = "家庭成员列表")
    private List<EmployeeFamilyPO> familyList;

    @Schema(description = "是否发送欢迎通知")
    private Boolean sendWelcomeNotice = false;

    @Schema(description = "备注")
    private String remark;
}

package org.flowengine.admin.web.personnel;

import io.swagger.v3.oas.annotations.media.Schema;
import org.flowengine.admin.domain.model.personnel.entity.*;
import java.util.List;

/**
 * 员工档案保存 DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "员工档案")
public class EmployeeDTO {

    @Schema(description = "员工信息")
    private EmployeePO employee;

    @Schema(description = "工作经历列表")
    private List<EmployeeWorkPO> workList;

    @Schema(description = "家庭成员列表")
    private List<EmployeeFamilyPO> familyList;

    public EmployeeDTO() {}

    public EmployeePO getEmployee() { return employee; }
    public void setEmployee(EmployeePO employee) { this.employee = employee; }

    public List<EmployeeWorkPO> getWorkList() { return workList; }
    public void setWorkList(List<EmployeeWorkPO> workList) { this.workList = workList; }

    public List<EmployeeFamilyPO> getFamilyList() { return familyList; }
    public void setFamilyList(List<EmployeeFamilyPO> familyList) { this.familyList = familyList; }
}

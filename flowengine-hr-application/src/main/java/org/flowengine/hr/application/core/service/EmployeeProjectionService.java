package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrEmployeeProfileCmd;
import org.flowengine.hr.application.core.query.HrEmployeeQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;

/**
 * 员工投影应用服务接口（资源 employee，花名册/档案）。
 * 20261117-chenweihua：读走 sys_user+extension+dept+post 只读 join 投影（不建第二份员工表）；
 * 写转发 ISysUserService（updateUserProfile/updateUserStatus），不直接 UPDATE sys_user；
 * 建账号/删账号属入职生效（T6）与系统管理域，B0 不提供 employee create/delete。
 */
public interface EmployeeProjectionService {

    /** 花名册分页：keyword 姓名/账号/工号模糊，deptId/status 精确（pageSize 上限 500） */
    PageResult<HrEmployeeView> page(int pageNum, int pageSize, HrEmployeeQuery query);

    /** 档案详情（含 otherPostIds），不存在抛「员工不存在或已删除」 */
    HrEmployeeView detail(Long userId);

    /** 修改基本资料（转发 updateUserProfile，先读后合并防整列 SET 清空；逐字段变更留痕） */
    void updateProfile(HrEmployeeProfileCmd cmd);

    /** 修改账号状态（转发 updateUserStatus；0 正常 / 1 停用；变更留痕） */
    void updateStatus(Long userId, String status);
}
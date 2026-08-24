package org.flowengine.system.service;

import org.flowengine.system.domain.vo.SysDeptVo;
import java.util.List;

/**
 * 部门服务接口
 *
 * @author 陈伟华
 * @note 20260410-新增：部门服务接口
 */
public interface ISysDeptService {

    List<SysDeptVo> selectDeptTreeList(SysDeptVo dept);

    SysDeptVo selectDeptById(Long deptId);

    List<SysDeptVo> selectDeptList(SysDeptVo dept);

    int insertDept(SysDeptVo dept);

    int updateDept(SysDeptVo dept);

    int deleteDeptById(Long deptId);

    /**
     * 通过部门ID串查询部门
     *
     * @param deptIds 部门id串
     * @return 部门列表信息
     */
    List<SysDeptVo> selectDeptByIds(List<Long> deptIds);

    boolean hasChildByDeptId(Long deptId);

    boolean checkDeptExistUser(Long deptId);

    List<Long> selectDeptListByRoleId(Long roleId);
}

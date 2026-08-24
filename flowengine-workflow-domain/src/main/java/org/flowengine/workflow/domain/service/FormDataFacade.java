package org.flowengine.workflow.domain.service;

import java.util.List;

/**
 * 表单数据门面接口
 * 
 * 封装对流程表单数据的查询操作
 * 
 * @author ChenWeihua
 */
public interface FormDataFacade {

    /**
     * 获取表单字段值
     *
     * @param instId  流程实例ID
     * @param stepId  步骤ID
     * @param fieldId 字段ID
     * @return 字段值
     */
    Object getFieldValue(String instId, String stepId, String fieldId);

    /**
     * 获取用户属性值
     *
     * @param userId    用户ID
     * @param attrName  属性名称
     * @return 属性值
     */
    Object getUserAttrValue(String userId, String attrName);

    /**
     * 根据部门ID获取用户列表
     *
     * @param deptId 部门ID
     * @return 用户ID列表
     */
    List<String> getUsersByDeptId(String deptId);

    /**
     * 根据角色ID获取用户列表
     *
     * @param roleId 角色ID
     * @return 用户ID列表
     */
    List<String> getUsersByRoleId(String roleId);
}

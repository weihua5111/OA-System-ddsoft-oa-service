package org.flowengine.infrastructure.form.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表格设计权限 Mapper 接口
 */
@Mapper
public interface FormTablePermissionMapper {

    /**
     * 20260328-陈伟华-根据表单ID查询有权限的用户列表
     */
    List<Map<String, Object>> getTableUserList(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-添加表格使用权限
     */
    int saveTableUser(@Param("formId") Integer formId, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-删除表格使用权限
     */
    int deleteTableUser(@Param("formId") Integer formId, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-删除表格所有使用权限
     */
    int deleteAllTableUser(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-检查用户是否有权限访问表格
     */
    Integer existsTableUser(@Param("formId") Integer formId, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-批量添加表格使用权限
     */
    int batchSaveTableUser(@Param("formId") Integer formId, @Param("userIds") List<String> userIds);
}

package org.flowengine.workflow.config.facade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.service.FormDataFacade;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * 表单数据门面适配器
 *
 * <p>实现 FormDataFacade 接口，提供表单数据和用户属性查询功能
 *
 * @author ChenWeihua
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FormDataFacadeAdapter implements FormDataFacade {

    @Override
    public Object getFieldValue(String instId, String stepId, String fieldId) {
        log.debug("获取表单字段值: instId={}, stepId={}, fieldId={}", instId, stepId, fieldId);
        return null;
    }

    @Override
    public Object getUserAttrValue(String userId, String attrName) {
        log.debug("获取用户属性值: userId={}, attrName={}", userId, attrName);
        return null;
    }

    @Override
    public List<String> getUsersByDeptId(String deptId) {
        log.debug("按部门查询用户: deptId={}", deptId);
        return Collections.emptyList();
    }

    @Override
    public List<String> getUsersByRoleId(String roleId) {
        log.debug("按角色查询用户: roleId={}", roleId);
        return Collections.emptyList();
    }
}

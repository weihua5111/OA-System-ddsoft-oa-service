package org.flowengine.workflow.config.facade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.FormDataApplicationService;
import org.flowengine.workflow.domain.service.FormDataFacade;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * 表单数据门面适配器
 *
 * <p>实现 FormDataFacade 接口，提供表单数据和用户属性查询功能
 *
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FormDataFacadeAdapter implements FormDataFacade {

    /**
     * 原实现恒返回 null，导致「指定表单字段」预选人员、
     * deptType=2 表单部门、条件用户的表单条件全部失效。这里改为读步骤实例 form_data，
     * 与 FormDataApplicationService / 自动化取数保持同一口径（fieldId → value）。
     */
    private final FormDataApplicationService formDataApplicationService;

    @Override
    public Object getFieldValue(String instId, String stepId, String fieldId) {
        log.debug("获取表单字段值: instId={}, stepId={}, fieldId={}", instId, stepId, fieldId);
        if (instId == null || stepId == null || fieldId == null) {
            return null;
        }
        try {
            return formDataApplicationService.getFormFieldValue(instId, stepId, null, fieldId);
        } catch (Exception e) {
            log.warn("获取表单字段值失败: instId={}, stepId={}, fieldId={}, err={}",
                    instId, stepId, fieldId, e.getMessage());
            return null;
        }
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

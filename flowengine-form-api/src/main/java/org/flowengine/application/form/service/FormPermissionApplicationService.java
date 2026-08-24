package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.dto.FormPermissionDTO;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.infrastructure.form.mapper.FormDesignMapper;
import org.flowengine.infrastructure.form.persistence.FormDesignPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表单权限应用服务
 * 用于表单权限管理
 */
@Service
@RequiredArgsConstructor
public class FormPermissionApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormPermissionApplicationService.class);

    private final FormDesignRepository repository;
    private final FormDesignMapper formDesignMapper;

    /**
     * 20260328-陈伟华-保存表单权限
     */
    @Transactional
    public boolean savePermission(FormPermissionDTO dto, String userId) {
        FormDesign form = repository.findById(dto.getFormId())
                .orElseThrow(() -> new RuntimeException("表单不存在"));

        form.setUserList(dto.getUserList());
        form.setDeptList(dto.getDeptList());
        form.setRoleList(dto.getRoleList());
        form.setSelectDeptList(dto.getSelectDeptList());
        form.setPersonResponsible(dto.getPersonResponsible());
        form.setResponsibleDepartment(dto.getResponsibleDepartment());
        form.setExportUserList(dto.getExportUserList());
        form.setUpdateBy(userId);
        form.setUpdateTime(java.time.LocalDateTime.now());

        repository.save(form);
        return true;
    }

    /**
     * 20260328-陈伟华-获取表单权限
     */
    public FormPermissionDTO getPermission(Integer formId) {
        FormDesign form = repository.findById(formId)
                .orElseThrow(() -> new RuntimeException("表单不存在"));

        FormPermissionDTO dto = new FormPermissionDTO();
        dto.setFormId(form.getFormId());
        dto.setUserList(form.getUserList());
        dto.setDeptList(form.getDeptList());
        dto.setRoleList(form.getRoleList());
        dto.setSelectDeptList(form.getSelectDeptList());
        dto.setPersonResponsible(form.getPersonResponsible());
        dto.setResponsibleDepartment(form.getResponsibleDepartment());
        dto.setExportUserList(form.getExportUserList());

        return dto;
    }

    /**
     * 20260328-陈伟华-检查用户是否有表单访问权限
     */
    public boolean hasPermission(Integer formId, String userId) {
        FormDesign form = repository.findById(formId).orElse(null);
        if (form == null) {
            return false;
        }
        // 创建者有权限
        if (userId.equals(form.getCreateBy())) {
            return true;
        }
        // 指定用户有权限
        if (form.getUserList() != null && !form.getUserList().isEmpty()) {
            if (java.util.Arrays.asList(form.getUserList().split(",")).contains(userId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 20260604-分页查询表单列表
     */
    public Map<String, Object> findFormPage(String formName, String formGroup, Integer type,
                                          Integer pageNo, Integer pageSize) {
        Map<String, Object> result = new HashMap<>();

        int offset = (pageNo - 1) * pageSize;

        // 查询列表
        List<FormDesignPO> list = formDesignMapper.selectFormListWithFollow(
                null, formName, formGroup, null, type, null, null, null, "create_time desc", offset, pageSize);

        // 统计总数
        int total = formDesignMapper.countFormListWithFollow(null, formName, formGroup, null, type, null, null, null);

        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("totalPages", (total + pageSize - 1) / pageSize);

        return result;
    }
}

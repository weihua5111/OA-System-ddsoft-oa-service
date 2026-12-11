package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.dto.FormPermissionDTO;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.domain.model.form.repository.FormTablePermissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 表单权限应用服务
 * 用于表单权限管理
 */
@Service
@RequiredArgsConstructor
public class FormPermissionApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormPermissionApplicationService.class);

    private final FormDesignRepository repository;

    private final FormTablePermissionRepository tablePermissionRepository;

    /**
     * 保存表单权限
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
     * 获取表单权限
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
     * 检查用户是否有表单访问权限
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
     */
    public Map<String, Object> findFormPage(String formName, String formGroup, Integer type,
                                          Integer pageNo, Integer pageSize) {
        Map<String, Object> result = new HashMap<>();

        // 通过领域仓储分页查询，避免应用层直连 Mapper；查询条件与原 Mapper 一致
        org.flowengine.application.form.dto.FormDesignQueryDTO query =
                new org.flowengine.application.form.dto.FormDesignQueryDTO();
        query.setFormName(formName);
        query.setFormGroup(formGroup);
        if (type != null) {
            query.setType(String.valueOf(type));
        }
        query.setPageNo(pageNo);
        query.setPageSize(pageSize);

        List<FormDesign> list = repository.findFormPage(query);
        long total = repository.countFormPage(query);

        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("totalPages", (total + pageSize - 1) / pageSize);

        return result;
    }

    // ==================== 表格使用权限（form_table_design_user） ====================
    // 2026-12-12 M3 存量债务解除：以下 6 个方法自 FormTablePermissionController 下沉。
    // Controller 原先直连 FormTablePermissionMapper，现经领域端口转发；
    // 参数与返回口径逐字保持原样，异常原样上抛由 Controller 统一组装文案。
    // 写操作均为单条 SQL（upsert / 软删 UPDATE / 单 INSERT 多 VALUES），
    // 事务边界收进应用层不改变提交语义。

    /**
     * 获取表格可使用人员列表（排序由 SQL 侧 user_name ASC 保证，原样透传）
     */
    public List<Map<String, Object>> getTableUserList(Integer formId) {
        return tablePermissionRepository.getTableUserList(formId);
    }

    /**
     * 保存表格可使用人员（已存在则恢复 del_flag = 0）
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveTableUser(Integer formId, String userId) {
        tablePermissionRepository.saveTableUser(formId, userId);
    }

    /**
     * 批量保存表格可使用人员（名单顺序与内容原样下发，空名单不擅自拦截）
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveTableUser(Integer formId, List<String> userIds) {
        tablePermissionRepository.batchSaveTableUser(formId, userIds);
    }

    /**
     * 删除表格可使用人员（软删）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteTableUser(Integer formId, String userId) {
        tablePermissionRepository.deleteTableUser(formId, userId);
    }

    /**
     * 删除表格所有可使用人员（软删）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllTableUser(Integer formId) {
        tablePermissionRepository.deleteAllTableUser(formId);
    }

    /**
     * 检查用户是否有表格访问权限。
     * 判定口径与原 Controller 逐字一致：count != null && count > 0。
     */
    public boolean hasTablePermission(Integer formId, String userId) {
        Integer count = tablePermissionRepository.existsTableUser(formId, userId);
        return count != null && count > 0;
    }
}

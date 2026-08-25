package org.flowengine.dynamic.application.dynamic.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.dynamic.infrastructure.dynamic.mapper.FeDynamicAttributeMapper;
import org.flowengine.dynamic.infrastructure.dynamic.mapper.FeDynamicButtonMapper;
import org.flowengine.dynamic.infrastructure.dynamic.mapper.FeDynamicTableMapper;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicAttributePO;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicButtonPO;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicTablePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-动态表单服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicFormService {

    private final FeDynamicTableMapper tableMapper;
    private final FeDynamicAttributeMapper attributeMapper;
    private final FeDynamicButtonMapper buttonMapper;

    // ==================== 表管理 ====================

    /**
     * 20260328-陈伟华-分页查询动态表
     */
    public Map<String, Object> findTableList(String keyword, int pageNo, int pageSize) {
        List<FeDynamicTablePO> list = tableMapper.selectAll();
        int total = list.size();
        int start = (pageNo - 1) * pageSize;
        int end = Math.min(start + pageSize, total);
        List<FeDynamicTablePO> pageList = start < total ? list.subList(start, end) : List.of();
        return Map.of("list", pageList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260328-陈伟华-获取表详情(含字段和按钮)
     */
    public Map<String, Object> getTableDetail(String signName) {
        FeDynamicTablePO table = tableMapper.selectBySignName(signName);
        if (table == null) {
            return Map.of("table", null);
        }
        List<FeDynamicAttributePO> attrs = attributeMapper.selectByTableSign(signName);
        List<FeDynamicButtonPO> buttons = buttonMapper.selectByTableSign(signName);
        table.setAttributeList(attrs);
        table.setButtonList(buttons);
        return Map.of("table", table, "attributes", attrs, "buttons", buttons);
    }

    /**
     * 20260328-陈伟华-创建动态表
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createTable(FeDynamicTablePO table, String userId) {
        // 生成拼音标识：取中文首字母或直接使用原名
        String signName = generateSignName(table.getShowName());
        table.setSignName(signName);
        table.setCreateForm(1);
        table.setExport(0);
        table.setShowSort(1);
        table.setShowNewCreate(1);
        table.setShowOption(1);
        table.setBatchImport(0);
        table.setDelFlag("0");
        table.setCreateBy(userId);
        table.setCreateTime(LocalDateTime.now());
        table.setUpdateBy(userId);
        table.setUpdateTime(LocalDateTime.now());
        table.setTenantCode("");
        tableMapper.insertTable(table);

        // 保存字段
        if (table.getAttributeList() != null && !table.getAttributeList().isEmpty()) {
            for (FeDynamicAttributePO attr : table.getAttributeList()) {
                attr.setTableSign(table.getSignName());
                attr.setDelFlag("0");
                attr.setCreateBy(userId);
                attr.setCreateTime(LocalDateTime.now());
                attr.setUpdateBy(userId);
                attr.setUpdateTime(LocalDateTime.now());
            }
            attributeMapper.batchInsertAttribute(table.getAttributeList());
        }

        log.info("[DynamicForm] 创建动态表成功 signName={}, userId={}", table.getSignName(), userId);
        return table.getId();
    }

    /**
     * 20260328-陈伟华-更新动态表
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTable(FeDynamicTablePO table, String userId) {
        FeDynamicTablePO existing = tableMapper.selectBySignName(table.getSignName());
        if (existing == null) {
            return false;
        }
        existing.setShowName(table.getShowName());
        existing.setType(table.getType());
        existing.setCreateForm(table.getCreateForm());
        existing.setExport(table.getExport());
        existing.setShowSort(table.getShowSort());
        existing.setShowNewCreate(table.getShowNewCreate());
        existing.setShowOption(table.getShowOption());
        existing.setBatchImport(table.getBatchImport());
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        return tableMapper.updateTable(existing) > 0;
    }

    /**
     * 20260328-陈伟华-删除动态表
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTable(String signName) {
        attributeMapper.deleteByTableSign(signName);
        buttonMapper.deleteByTableSign(signName);
        return tableMapper.deleteById(Long.parseLong(signName)) > 0;
    }

    // ==================== 字段管理 ====================

    /**
     * 20260328-陈伟华-添加字段
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addAttribute(FeDynamicAttributePO attr, String userId) {
        attr.setDelFlag("0");
        attr.setCreateBy(userId);
        attr.setCreateTime(LocalDateTime.now());
        attr.setUpdateBy(userId);
        attr.setUpdateTime(LocalDateTime.now());
        attributeMapper.insertAttribute(attr);
        return attr.getId();
    }

    /**
     * 20260328-陈伟华-删除字段
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAttribute(Long attrId) {
        return attributeMapper.deleteById(attrId) > 0;
    }

    /**
     * 20260328-陈伟华-批量添加字段(从Excel导入)
     */
    @Transactional(rollbackFor = Exception.class)
    public List<FeDynamicAttributePO> importFromExcel(List<FeDynamicAttributePO> attrs, String userId) {
        for (FeDynamicAttributePO attr : attrs) {
            attr.setDelFlag("0");
            attr.setCreateBy(userId);
            attr.setCreateTime(LocalDateTime.now());
            attr.setUpdateBy(userId);
            attr.setUpdateTime(LocalDateTime.now());
            attr.setShowInList(1);
            attr.setShowInForm(1);
            attr.setShowInQuery(0);
            attr.setExportable(1);
            attr.setDisabled(0);
        }
        attributeMapper.batchInsertAttribute(attrs);
        return attrs;
    }

    // ==================== 按钮管理 ====================

    /**
     * 20260328-陈伟华-添加按钮
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addButton(FeDynamicButtonPO button, String userId) {
        button.setDelFlag("0");
        button.setIsEnabled(1);
        button.setCreateBy(userId);
        button.setCreateTime(LocalDateTime.now());
        button.setUpdateBy(userId);
        button.setUpdateTime(LocalDateTime.now());
        buttonMapper.insertButton(button);
        return button.getId();
    }

    /**
     * 20260328-陈伟华-删除按钮
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteButton(Long buttonId) {
        return buttonMapper.deleteById(buttonId) > 0;
    }

    // ==================== 辅助方法 ====================

    /**
     * 20260328-陈伟华-获取数据类型列表
     */
    public Map<String, String> getDataTypes() {
        Map<String, String> types = new HashMap<>();
        types.put("varchar", "字符串");
        types.put("text", "文本");
        types.put("integer", "整数");
        types.put("bigint", "长整数");
        types.put("decimal", "小数");
        types.put("date", "日期");
        types.put("datetime", "日期时间");
        types.put("boolean", "布尔");
        types.put("json", "JSON");
        return types;
    }

    /**
     * 20260328-陈伟华-生成标识名称（首字母缩写）
     */
    private String generateSignName(String showName) {
        if (showName == null || showName.isEmpty()) {
            return "untitled";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : showName.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                sb.append(c);
            } else if (c >= 'a' && c <= 'z') {
                sb.append(c);
            } else if (c >= '0' && c <= '9') {
                sb.append(c);
            }
        }
        String result = sb.toString().toLowerCase();
        if (result.isEmpty()) {
            result = "table_" + System.currentTimeMillis();
        }
        return result;
    }
}

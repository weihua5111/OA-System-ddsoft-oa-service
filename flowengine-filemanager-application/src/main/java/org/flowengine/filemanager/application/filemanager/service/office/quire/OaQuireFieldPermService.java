package org.flowengine.filemanager.application.filemanager.service.office.quire;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 20261111-chenweihua：表单组件的流程环节级权限（B 线 T0-13，契约 §4.4.5 / §5.4 / §5.5）。
 *
 * <p>语义：<b>没有配置行 = 该环节所有组件按默认（可写/可见/可复制）处理</b>，保证存量流程与
 * 未配置文档不受影响；一旦有行，只认行里的三个开关。</p>
 *
 * <p>存储：oa_quire_field_perm 独立表，不动存量 fe_wf_form_field_link（那张表是表单设计器的
 * 字段级配置，语义不同，混用会让两套配置互相覆盖）。</p>
 */
@Slf4j
@Service
public class OaQuireFieldPermService {

    /** 单环节最多配置的组件数：正常文档几十个字段，超了多半是前端把全集刷了三遍 */
    private static final int MAX_FIELDS = 2000;
    /** 组件 ID 契约：fld_ + 6 位小写十六进制 */
    private static final Pattern COMPONENT_ID = Pattern.compile("^fld_[0-9a-f]{6}$");
    /** component_label 列长度 */
    private static final int MAX_LABEL_LENGTH = 255;
    /** model_key 列长度 */
    private static final int MAX_MODEL_KEY_LENGTH = 128;

    private final JdbcTemplate jdbcTemplate;

    public OaQuireFieldPermService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 读某环节的权限配置。
     *
     * @return 只返回显式配置过的组件；无配置返回空列表（前端按「全部 true」处理）
     */
    public List<Map<String, Object>> list(Long fileId, String definitionId, Integer procVersion, String stepId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT component_id, component_label, is_writable, is_visible, is_copyable "
                        + "FROM oa_quire_field_perm "
                        + "WHERE file_id = ? AND definition_id = ? AND proc_version = ? AND step_id = ? "
                        + "AND del_flag = '0' ORDER BY create_time, component_id",
                fileId, definitionId, procVersion, stepId);
        List<Map<String, Object>> fields = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>(6);
            item.put("componentId", row.get("component_id"));
            item.put("label", row.get("component_label"));
            item.put("writable", toBoolean(row.get("is_writable")));
            item.put("visible", toBoolean(row.get("is_visible")));
            item.put("copyable", toBoolean(row.get("is_copyable")));
            fields.add(item);
        }
        return fields;
    }

    /**
     * 覆盖保存某环节的配置（整体替换，幂等）。
     *
     * <p>用「硬删 + 重新插入」而不是软删：配置行没有审计价值，软删会让每次保存都多出一批
     * 死数据，还得在每个查询里记得带 del_flag 条件，得不偿失。</p>
     *
     * @param fields [{componentId, label, writable, visible, copyable}]；空数组 = 清除配置
     * @return 实际落库条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int replace(Long fileId, String definitionId, Integer procVersion, String modelKey,
                       String stepId, List<Map<String, Object>> fields) {
        List<Map<String, Object>> source = fields == null ? List.of() : fields;
        if (source.size() > MAX_FIELDS) {
            throw new ServiceException("字段配置数量超出上限 " + MAX_FIELDS, 400);
        }
        // 同一组件出现多次以最后一次为准：唯一索引是 (…, component_id)，重复行会撞索引
        Map<String, Map<String, Object>> merged = new LinkedHashMap<>();
        for (Map<String, Object> field : source) {
            String componentId = field == null ? null : string(field.get("componentId"));
            if (componentId == null || !COMPONENT_ID.matcher(componentId).matches()) {
                log.warn("[OaQuireFieldPerm] 忽略非法组件 ID: fileId={}, raw={}", fileId, componentId);
                continue;
            }
            merged.put(componentId, field);
        }

        jdbcTemplate.update(
                "DELETE FROM oa_quire_field_perm "
                        + "WHERE file_id = ? AND definition_id = ? AND proc_version = ? AND step_id = ?",
                fileId, definitionId, procVersion, stepId);
        if (merged.isEmpty()) {
            return 0;
        }
        String tenantId = tenantId();
        String safeModelKey = truncate(modelKey, MAX_MODEL_KEY_LENGTH);
        List<Object[]> batch = new ArrayList<>(merged.size());
        for (Map.Entry<String, Map<String, Object>> entry : merged.entrySet()) {
            Map<String, Object> field = entry.getValue();
            batch.add(new Object[]{
                    IdUtil.getSnowflakeNextId(), fileId, definitionId, procVersion, safeModelKey, stepId,
                    entry.getKey(), truncate(string(field.get("label")), MAX_LABEL_LENGTH),
                    flag(field.get("writable")), flag(field.get("visible")), flag(field.get("copyable")),
                    tenantId});
        }
        jdbcTemplate.batchUpdate(
                "INSERT INTO oa_quire_field_perm (id, file_id, definition_id, proc_version, model_key, step_id, "
                        + "component_id, component_label, is_writable, is_visible, is_copyable, "
                        + "create_time, update_time, del_flag, tenant_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, '0', ?)",
                batch);
        log.info("[OaQuireFieldPerm] 保存环节字段权限: fileId={}, stepId={}, count={}",
                fileId, stepId, merged.size());
        return merged.size();
    }

    /**
     * 可写组件集合（写值时用来过滤）。
     *
     * @return null 表示该环节没有配置（全部可写）；非 null 时只有集合内组件可写
     */
    public Set<String> writableIds(Long fileId, String definitionId, Integer procVersion, String stepId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT component_id, is_writable FROM oa_quire_field_perm "
                        + "WHERE file_id = ? AND definition_id = ? AND proc_version = ? AND step_id = ? "
                        + "AND del_flag = '0'",
                fileId, definitionId, procVersion, stepId);
        if (rows.isEmpty()) {
            return null; // 没配置 = 不限制
        }
        Set<String> ids = new LinkedHashSet<>(rows.size());
        for (Map<String, Object> row : rows) {
            if (toBoolean(row.get("is_writable"))) {
                ids.add(String.valueOf(row.get("component_id")));
            }
        }
        return ids; // 有配置但全 0 时返回空集合，语义是「全部只读」
    }

    // ==================== 工具 ====================

    /** 库里的 smallint / Boolean / String 统一成布尔；缺省视为 true（不误伤未填字段） */
    private static boolean toBoolean(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        String s = String.valueOf(value).trim();
        return !"0".equals(s) && !"false".equalsIgnoreCase(s);
    }

    /** 三态开关 → SMALLINT；请求里没给这个键时默认 1（前端旧版本只传 writable 也不会把其余置只读） */
    private static short flag(Object value) {
        if (value == null) {
            return 1;
        }
        return (short) (toBoolean(value) ? 1 : 0);
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static String tenantId() {
        String tenantId = LoginHelper.getTenantId();
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId;
    }
}

package org.flowengine.form.api.formdata.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 跨版本查询请求体（批次 B7 / F7.1）
 *
 * <p>🔴 Boot 4 跨 Jackson 大版本：本类字段全部用 JDK 基础类型与
 * {@code Map}/{@code List}，<b>不使用 Jackson 2 的 JsonNode</b>。
 * {@code @RequestBody} 走的是 Jackson 3（tools.jackson），
 * DTO 里出现 Jackson 2 的 JsonNode 会直接抛 {@code InvalidDefinitionException}，
 * 该接口 100% 失败。</p>
 *
 * @author chenweihua
 */
@Data
public class CrossVersionQueryRequest {

    /** 表单 key */
    private String formKey;

    /** 要查的版本列表；不传则只查当前激活版本（默认安全，避免版本多时 UNION 劣化） */
    private List<Integer> versions;

    private Integer pageNum;
    private Integer pageSize;

    /** 过滤条件：{列名 → 值}，列名限 f_xxx 与 starter / data_status 等系统列 */
    private Map<String, Object> filters;

    /** 排序字段（列名） */
    private String orderBy;

    /**
     * 数据权限档位：ALL / DEPT / DEPT_AND_CHILD / SELF。
     * 不传走默认（本部门）。未知值降级为 DEPT（更严的一侧）。
     */
    private String scope;
}

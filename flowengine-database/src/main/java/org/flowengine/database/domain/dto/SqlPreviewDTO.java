package org.flowengine.database.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 「先预览 SQL 再执行」的返回结构（F3.2）。
 *
 * <p>借鉴 DBX / CloudBeaver 的核心交互：用户改单元格时<b>实时看到将要执行的 SQL</b>，
 * 再决定是否应用。这能把「误操作」提前到「看得见」的阶段。</p>
 *
 * @author chenweihua
 */
@Data
public class SqlPreviewDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 将要执行的 SQL（参数用 {@code $1} 占位）。
     *
     * <p>🔴 契约：<b>预览与实际执行必须是同一段 SQL 模板</b>。
     * 如果预览时拼 {@code $1}、执行时拼 {@code ?} 或反之，
     * 用户看到的东西就不是真正会执行的东西 —— 这个功能就失去了意义。
     * 因此两者共用同一段生成逻辑（{@code TableDataServiceImpl.buildUpdateSql}）。</p>
     */
    private String sql;

    /** 绑定参数（按 {@code $1,$2,…} 顺序） */
    private List<Object> params;

    /**
     * 风险提示。
     *
     * <p>不阻断操作，但必须如实告知，例如「该操作将影响 1 行」
     * 「列长度从 100 缩到 10，存量数据可能被截断」。</p>
     */
    private List<String> warnings;

    /** 受影响行数预估（仅对能预判的操作有意义） */
    private Integer estimatedRows;

    /** 目标表名 */
    private String tableName;

    /** 操作类型：INSERT / UPDATE / DELETE */
    private String operation;
}
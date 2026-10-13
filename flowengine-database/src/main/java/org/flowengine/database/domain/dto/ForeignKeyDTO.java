package org.flowengine.database.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261013-chenweihua: 外键定义。
 *
 * @author chenweihua
 */
@Data
public class ForeignKeyDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 约束名。为空则由服务端生成 */
    private String constraintName;

    /** 所在表（建外键时必填） */
    private String tableName;

    /** 本表列名数组 */
    private List<String> columns;

    /** 被引用表 */
    private String refTable;

    /** 被引用列 */
    private List<String> refColumns;

    /**
     * 级联动作：NO ACTION / CASCADE / SET NULL / RESTRICT。
     *
     * <p>🔴 这几个值是<b>原样拼进 DDL</b>的，所以必须走枚举白名单，
     * 不能直接用前端传值。未知值一律拒绝并列出合法取值。</p>
     */
    private String onDelete;

    private String onUpdate;
}
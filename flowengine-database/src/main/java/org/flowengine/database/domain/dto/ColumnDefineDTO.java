package org.flowengine.database.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261013-chenweihua: 列定义（建表/改表共用）。
 *
 * <p>⚠️ 本项目不用 jakarta validation 做业务校验（《规范》§5.2：手写校验 + ServiceException），
 * 字段上不挂校验注解，实际校验在 Service 层逐项手写并给出中文提示。</p>
 *
 * @author chenweihua
 */
@Data
public class ColumnDefineDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 列名。新增列时必填；改表接口里为空表示不动这一列。
     *
     * <p>格式校验走 {@code IdentifierValidator}。</p>
     */
    private String columnName;

    /** 列注释（PG 走 COMMENT ON COLUMN） */
    private String columnComment;

    /**
     * 数据类型，如 varchar / numeric / jsonb / timestamp。
     *
     * <p>🔴 该字符串会被原样拼进 DDL，因此必须过
     * {@code IdentifierValidator.validateDataType()} 白名单，
     * 绝不能直接信任前端。</p>
     */
    private String dataType;

    /** 长度（varchar 用）；与 {@link #dataType} 里的 (n) 二选一，以本字段优先 */
    private Integer length;

    /** numeric 总精度 */
    private Integer precision;

    /** numeric 小数位 */
    private Integer scale;

    /** 是否可空，默认 true */
    private Boolean nullable;

    /**
     * 默认值<b>字面量</b>。
     *
     * <p>⚠️ 这是本 DTO 里最危险的一个字段：默认值是拼进 DDL 的裸文本，
     * 传 {@code 0); DROP TABLE x; --} 就能注入。因此 Service 层
     * <b>不允许直接拼接</b>，只接受受限形态（数字 / NULL / 单引号字符串 / TRUE / FALSE），
     * 其余一律拒绝。</p>
     */
    private String defaultValue;

    /** 前端拖拽排序用，DDL 不使用 */
    private Integer ordinal;

    /** 该列是否为主键（改表时用于重建主键约束） */
    private Boolean primaryKey;
}
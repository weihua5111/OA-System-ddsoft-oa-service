package org.flowengine.database.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261013-chenweihua: 建表 / 改表定义（前端联调冻结契约）。
 *
 * @author chenweihua
 */
@Data
public class TableDefineDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 表名。走 {@code IdentifierValidator.validate}。
     *
     * <p>PUT {@code /database/object/table/{name}} 时以路径参数为准，本字段可空。</p>
     */
    private String tableName;

    /** 表注释 */
    private String tableComment;

    /** schema 名，默认 public */
    private String schemaName;

    /** 列定义。改表时为空表示不动列 */
    private List<ColumnDefineDTO> columns;

    /** 索引定义。null 表示不动 */
    private List<IndexDefineDTO> indexes;

    /** 外键定义。null 表示不动 */
    private List<ForeignKeyDTO> foreignKeys;
}
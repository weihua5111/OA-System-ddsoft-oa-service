package org.flowengine.dataquery.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.time.LocalDateTime;

/**
 * 查询系统配置持久化对象（fe_data_query）。
 *
 * <p>20261116-chenweihua：三个列定义列是 jsonb，字段一律用 String 承接并显式挂
 * {@link JsonbTypeHandler}——PG 不接受 varchar 直接写入 jsonb（见该 handler 注释），
 * 结构演进频繁，也不宜强类型化成 Java 对象塞进 PO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_data_query")
public class DataQueryPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String sysName;

    private String logoUrl;

    private String promptText;

    private Integer headerRow;

    private Integer startRow;

    @TableField(value = "result_columns", typeHandler = JsonbTypeHandler.class)
    private String resultColumns;

    @TableField(value = "query_columns", typeHandler = JsonbTypeHandler.class)
    private String queryColumns;

    @TableField(value = "column_names", typeHandler = JsonbTypeHandler.class)
    private String columnNames;

    private Integer queryLimit;

    private LocalDateTime deadline;

    private String anonymousFlag;

    private String status;

    private String accessCode;

    private String fileName;

    private Integer dataRowCount;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String remark;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}

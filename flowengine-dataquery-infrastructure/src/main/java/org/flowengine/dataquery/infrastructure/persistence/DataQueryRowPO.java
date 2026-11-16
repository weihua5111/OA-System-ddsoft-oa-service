package org.flowengine.dataquery.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.time.LocalDateTime;

/**
 * 行数据持久化对象（fe_data_query_data）。
 * 20261116-chenweihua：vals 是 jsonb（列下标 → 文本），match_key 是等值索引列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_data_query_data")
public class DataQueryRowPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long queryId;

    private Integer rowNo;

    @TableField(value = "vals", typeHandler = JsonbTypeHandler.class)
    private String vals;

    private String matchKey;

    private String tenantId;

    private LocalDateTime createTime;
}

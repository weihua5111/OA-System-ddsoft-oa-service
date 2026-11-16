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
 * 查询日志持久化对象（fe_data_query_log）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_data_query_log")
public class DataQueryLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long queryId;

    private String subjectType;

    private String subjectKey;

    @TableField(value = "conditions", typeHandler = JsonbTypeHandler.class)
    private String conditions;

    private Integer resultCount;

    private String deducted;

    private String outcome;

    private Integer elapsedMs;

    private String ip;

    private LocalDateTime createTime;

    private String delFlag;

    private String tenantId;
}

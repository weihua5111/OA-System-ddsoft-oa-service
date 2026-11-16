package org.flowengine.dataquery.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 次数计数持久化对象（fe_data_query_usage）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_data_query_usage")
public class DataQueryUsagePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long queryId;

    private String subjectType;

    private String subjectKey;

    private Integer usedCount;

    private String tenantId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

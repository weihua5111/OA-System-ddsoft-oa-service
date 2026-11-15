package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 血缘溯源轨迹持久化对象（ind_ops_trace）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_ops_trace")
public class IndOpsTracePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String indicatorId;

    private String indicatorName;

    private String srcSystem;

    private String realSrc;

    /** table 是 SQL 敏感词，已换名 */
    private String tableName;

    /** field 是 SQL 敏感词，已换名 */
    private String fieldName;

    private String way;

    private String freq;

    private String status;

    /** 三段灯色 JSON */
    private String chainJson;

    private Integer sortNo;

    private String tenantId;
}

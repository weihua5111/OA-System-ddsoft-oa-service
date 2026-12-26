package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 指标字典映射，供口径检索、血缘与治理共用。 */
@Data
@TableName("ind_indicator")
public class IndIndicator implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private String code;
    private String name;
    private String domain;
    private String unit;
    private String kind;
    private Integer dir;
    private String dept;
    private BigDecimal base;
    private BigDecimal target;
    private String source;
    private String cycle;
    private String definition;
    private String formula;
    private Integer precisionVal;
    private String boardsJson;
    private String levels;
    private String firstOut;
    private String status;
    private String monitorStatus;
    private String ingestStatus;
    private String ownerBiz;
    private String ownerData;
    private String indLevel;
    private String dataUpdatedAt;
    private String techJson;
    private String semanticsJson;
    private Integer sortNo;
    private String delFlag;
    private String tenantId;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}

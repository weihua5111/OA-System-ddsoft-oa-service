package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 指标字典持久化对象（ind_indicator）。
 * SQL 敏感词换名列：precisionVal→precision、indLevel→level（契约字段），映射在 converter。
 * boards/tech/semantics 为嵌套 JSON 文本，一指标一份不拆子表。
 * id 是业务码（I01...）或雪花数字串，varchar 保证 JSON 序列化后仍是字符串。
 */
@Data
@Accessors(chain = true)
@TableName("ind_indicator")
public class IndIndicatorPO {

    @TableId(type = IdType.INPUT)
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
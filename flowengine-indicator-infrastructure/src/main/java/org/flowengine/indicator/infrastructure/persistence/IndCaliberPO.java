package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 口径持久化对象（ind_caliber，当前态）。布尔用 char(1) '0'/'1'，与仓库其余模块一致。
 */
@Data
@Accessors(chain = true)
@TableName("ind_caliber")
public class IndCaliberPO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String indicatorId;

    private String name;

    private String isDefault;

    private String enabled;

    private String ingested;

    private String note;

    private String version;

    private String effectiveFrom;

    private String effectiveTo;

    private String owner;

    private String additive;

    private Integer sortNo;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
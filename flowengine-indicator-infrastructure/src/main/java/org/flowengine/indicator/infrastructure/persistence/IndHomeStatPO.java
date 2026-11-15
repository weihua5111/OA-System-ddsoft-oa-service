package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 首页统计（单行）持久化对象（ind_home_stat）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_home_stat")
public class IndHomeStatPO {

    @TableId(type = IdType.INPUT)
    private Integer id;

    private Integer total;

    private Integer ingested;

    private Integer direct;

    private Integer manual;

    private Integer monitored;

    /** 部门统计数组 JSON */
    private String deptStatsJson;

    /** 单位出数数组 JSON */
    private String unitIngestJson;

    private String tenantId;

    private LocalDateTime updateTime;
}

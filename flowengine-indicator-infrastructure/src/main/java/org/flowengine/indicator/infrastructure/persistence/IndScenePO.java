package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 监测场景持久化对象（ind_scene）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_scene")
public class IndScenePO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String name;

    private String domain;

    private String cat;

    private String level;

    private Integer visits;

    private Integer applies;

    private Integer favorites;

    private String perm;

    /** 关联指标 id 数组 JSON */
    private String indicatorsJson;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

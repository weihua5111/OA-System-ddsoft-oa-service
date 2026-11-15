package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 督办任务持久化对象（ind_supervision）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_supervision")
public class IndSupervisionPO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String content;

    private String dept;

    private String unitId;

    private String planDate;

    private String status;

    private Integer progress;

    private String type;

    private Integer urged;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

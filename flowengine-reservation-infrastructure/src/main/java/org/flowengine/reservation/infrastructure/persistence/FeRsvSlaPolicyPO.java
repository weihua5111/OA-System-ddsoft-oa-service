package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvSlaPolicy 持久化对象（fe_rsv_sla_policy）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_sla_policy")
public class FeRsvSlaPolicyPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String code;

    private Long serviceId;

    private String priority;

    private Integer firstResponseMin;

    private Integer resolveMin;

    private String clockType;

    private String businessHourOnly;

    private Integer warnRatio;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String warnTo;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String escalateTo;

    private String suspendOnWait;

    private String status;

    private String remark;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/**
 * 20261009-chenweihua
 * FeRsvServiceResult 持久化对象（fe_rsv_service_result）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service_result")
public class FeRsvServiceResultPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private String resultType;

    private String resultSummary;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String resultDetail;

    private BigDecimal costAmount;

    private Integer durationMinutes;

    private Integer attachmentCount;

    private String signRequired;

    private String signName;

    private LocalDateTime signTime;

    private Long confirmBy;

    private LocalDateTime confirmTime;

    private String confirmStatus;

    private String rejectReason;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

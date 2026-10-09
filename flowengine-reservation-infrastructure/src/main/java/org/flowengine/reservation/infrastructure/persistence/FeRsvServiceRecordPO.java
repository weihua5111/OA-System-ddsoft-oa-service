package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/**
 * 20261009-chenweihua
 * FeRsvServiceRecord 持久化对象（fe_rsv_service_record）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service_record")
public class FeRsvServiceRecordPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private String recordNo;

    private Long serviceFormId;

    private Integer serviceFormVersion;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String serviceData;

    private LocalDateTime actualStartTime;

    private LocalDateTime actualEndTime;

    private Integer durationMinutes;

    private String place;

    private String participants;

    private String processNote;

    private String checkinType;

    private LocalDateTime checkinTime;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String checkinLocation;

    private String abnormalFlag;

    private String abnormalReason;

    private Long operatorId;

    private String status;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

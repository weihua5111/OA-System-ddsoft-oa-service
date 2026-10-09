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
 * FeRsvCheckin 持久化对象（fe_rsv_checkin）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_checkin")
public class FeRsvCheckinPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private String checkinType;

    private LocalDateTime checkinTime;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String location;

    private String deviceInfo;

    private Long photoOssId;

    private Long operatorId;

    private String result;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

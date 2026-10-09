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
 * FeRsvResource 持久化对象（fe_rsv_resource）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_resource")
public class FeRsvResourcePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    private String resourceType;

    private String resourceKind;

    private String refType;

    private Long refId;

    private Long userId;

    private String name;

    private String code;

    private String title;

    private Long avatar;

    private String intro;

    private Long deptId;

    private String location;

    private Integer capacity;

    private Integer dailyQuota;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String tags;

    private String status;

    private Integer sort;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

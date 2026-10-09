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
 * FeRsvScene 持久化对象（fe_rsv_scene）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_scene")
public class FeRsvScenePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long parentId;

    private String code;

    private String name;

    private String icon;

    private Long cover;

    private String intro;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String featureFlags;

    private Integer sort;

    private String status;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

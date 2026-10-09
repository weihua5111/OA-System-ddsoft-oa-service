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
 * FeRsvBiPanel 持久化对象（fe_rsv_bi_panel）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_bi_panel")
public class FeRsvBiPanelPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String code;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String layout;

    private Integer refreshSeconds;

    private String scope;

    private String theme;

    private String status;

    private String remark;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

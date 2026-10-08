package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程模板。
 * 20261007-chenweihua：对应 fe_rsv_flow_template。
 * 步骤级超时/执行人配置的容器；服务（fe_rsv_service.flow_template_id）绑定后，
 * 状态机环节的编排改由模板步骤驱动，未绑定则回落九个 need_* 开关。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_flow_template")
public class FeRsvFlowTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 模板名称 */
    private String name;

    /** 模板编码（配置侧引用用，唯一性由应用层保证） */
    private String code;

    /** 版本号，保存时递增 */
    private Integer version;

    /** 0 启用 / 1 停用 */
    private String status;

    /** 逻辑删除标记：0 未删除 / 1 已删除，显式处理（理由同 FeRsvService#delFlag） */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
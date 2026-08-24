package org.flowengine.admin.domain.model.business.service.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务咨询实体
 * 对应前端 ServiceConsultDTO
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_service_consult")
public class ServiceConsultPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 服务ID(关联服务专题) */
    private String serviceId;

    /** 服务名称 */
    private String serviceName;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 咨询问题 */
    private String question;

    /** 回复内容 */
    private String answer;

    /** 回复时间 */
    private LocalDateTime answerTime;

    /** 回复人 */
    private String answerBy;

    /** 状态: 0-待回复 1-已回复 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    // ==================== 常量 ====================
    public static final Integer STATUS_PENDING = 0;
    public static final Integer STATUS_REPLIED = 1;
}

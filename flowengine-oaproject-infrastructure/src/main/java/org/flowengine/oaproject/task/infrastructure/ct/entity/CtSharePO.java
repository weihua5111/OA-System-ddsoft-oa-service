package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_share 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_share")
public class CtSharePO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 任务ID */
    private Long taskId;

    /** 分享令牌 */
    private String token;

    /** 权限 */
    private String permission;

    /** 密码哈希（BCrypt） */
    private String passwordHash;

    /** 过期时间 */
    private LocalDateTime expireTime;

    /** 水印 */
    private String watermark;

    /** 访问次数 */
    private Integer viewCount;

    /** 已撤销 */
    private Integer revoked;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 逻辑删除 0存在/1删除 */
    @TableLogic
    private Integer delFlag;

    /** 租户ID */
    private String tenantId;
}

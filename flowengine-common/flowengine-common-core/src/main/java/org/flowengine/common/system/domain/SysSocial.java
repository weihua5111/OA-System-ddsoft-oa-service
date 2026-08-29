package org.flowengine.common.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_social")
public class SysSocial extends BaseEntity {
    /**
     * 社交ID
     */
    @TableId(value = "social_id", type = IdType.ASSIGN_ID)
    private Long socialId;

    /**
     * 用户ID
     */
    private Long userId;
    private String socialName;
    private String socialType;
    private String openId;
    private String status;
}

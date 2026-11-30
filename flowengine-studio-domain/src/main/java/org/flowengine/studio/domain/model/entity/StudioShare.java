package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 项目分享令牌。明文便于再次出示链接，校验走哈希。
 */
@Data
@TableName("studio_share")
public class StudioShare {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String projectId;
    private String token;
    private String tokenHash;
    private String permission;
    private Integer delFlag;
}

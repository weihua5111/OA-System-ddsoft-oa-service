package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 项目成员。权限以这里为准。
 * 20260920-chenweihua
 */
@Data
@TableName("studio_member")
public class StudioMember {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String projectId;
    private String userId;
    private String userName;
    private String role;
    private Integer delFlag;
}

package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM群组持久化对象
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
@Data
@EqualsAndHashCode
@TableName("im_group")
public class ImGroupPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String groupId;
    private String groupName;
    private String groupAvatar;
    private String groupNum;
    private String createUser;
    private LocalDateTime createTime;
    private String groupStatus;
    private String appListJson;
    private String apps;
    /** 群文件夹ID（新建群时选择的文件管理目录） */
    private String folderId;
    /** 群文件夹名称 */
    private String folderName;
    /** 是否全员禁言（true 时仅群主/管理员可发言） */
    private Boolean allMuted;
    private String start;
    private String tenantId;
    private Integer delFlag;
    
    // 非持久化字段，用于前端展示
    @TableField(exist = false)
    private String createUserName;
    
    @TableField(exist = false)
    private String createUserAvatar;
    
    @TableField(exist = false)
    private Integer members;
}

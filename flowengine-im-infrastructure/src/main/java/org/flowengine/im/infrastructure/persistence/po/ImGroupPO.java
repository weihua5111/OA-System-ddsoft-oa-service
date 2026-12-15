package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;

/**
 * IM群组持久化对象（M4 im I1 批：表映射注解只允许出现在基础设施侧，
 * 字段集与注解为纯化前 {@code ImGroup} 实体的逐字承接，TableInfo 生成的 SQL 形态零变化）。
 */
@Data
@TableName("im_group")
public class ImGroupPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId
    private String groupId;
    private String groupName;
    private String groupAvatar;
    private String groupNum;
    private String createUser;
    @TableField(exist = false)
    private String createUserName;
    @TableField(exist = false)
    private String createUserAvatar;
    private LocalDateTime createTime;
    private boolean groupStatus;
    private String appListJson;
    private String apps;
    /** 群文件夹ID（新建群时选择的文件管理目录，可为空） */
    private String folderId;
    /** 群文件夹名称（冗余存储，群信息接口直接返回，避免再查文件模块） */
    private String folderName;
    /** 是否全员禁言（true 时仅群主/管理员可发言） */
    private boolean allMuted;
    private boolean start;
    private String tenantId;
    @TableField(exist = false)
    private boolean deleted;
    private Integer delFlag; // 数据库字段映射
    @TableField(exist = false)
    private List<ImGroupMember> members;
}

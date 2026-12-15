package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM群组成员持久化对象（M4 im I1 批：表映射注解只允许出现在基础设施侧，
 * 字段集与注解为纯化前 {@code ImGroupMember} 实体的逐字承接——
 * 注意不带 @TableLogic 与 fill 注解，MP 生成的 SQL 形态与剥离前逐字一致）。
 */
@Data
@EqualsAndHashCode
@TableName("im_group_member")
public class ImGroupMemberPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId
    private String id;
    private String groupId;
    private Long userId;
    private String userName;
    private String avatar;
    private String nickname;
    private Long deptId;
    private String deptName;
    private String role;
    private String joinType;
    private LocalDateTime joinTime;
    private LocalDateTime lastSpeakTime;
    private Integer speakCount;
    private LocalDateTime muteEndTime;
    private String isInGroup;
    private String isRead;
    private String lastReadMessageId;
    private Integer unreadCount;
    private String extData;
    private String delFlag;
    private LocalDateTime createTime;
    private String tenantId;
}

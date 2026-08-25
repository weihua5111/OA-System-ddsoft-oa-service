package org.flowengine.notice.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 站内信/消息通知实体
 * 表名 fe_oa_notice（独立于 RuoYi sys_notice，避免冲突）
 */
@Data
@Accessors(chain = true)
@TableName("fe_oa_notice")
public class FlowEngineSysNotice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String userId;
    private String toUserId;
    private String content;
    private String moduleCode;
    private String functionCode;
    private String readFlag;
    private LocalDateTime readDate;
    private String contentUrl;
    private String appContentUrl;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    // --- 非持久化字段（用于 join 查询） ---
    private String userName;
    private String userPhoto;
    private String toUserName;
    private String moduleName;
    private String functionName;

    public Long getId() {
        return id;
    }
}

package org.flowengine.notice.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户消息选项配置（用户级覆盖系统模块配置）
 */
@Data
@Accessors(chain = true)
@TableName("fe_oa_notice_options")
public class SysNoticeOptions implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String code;
    private String name;
    private String type;
    private Integer sortNo;
    private String status;
    private String packupMode;
    private String displayMode;
    private String ring;
    private String optionType;
    private String userId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    public String getId() {
        return id;
    }

    public SysNoticeOptions setId(String id) {
        this.id = id;
        return this;
    }

    public String getUserId() {
        return userId;
    }

    /** 20261212-chenweihua 无 id（null 或空串）视为新增，否则按 id 更新 */
    public boolean isNew() {
        return id == null || id.isEmpty();
    }
}

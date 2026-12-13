package org.flowengine.infrastructure.notice.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** fe_oa_notice 持久化对象（M4 notice 批：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致，含 join 回填的非持久化列位）。 */
@Data
@Accessors(chain = true)
@TableName("fe_oa_notice")
public class FlowEngineSysNoticePO implements Serializable {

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

    // --- 非持久化字段（用于 join 查询）：纯化前实体同样以普通列位参与 TableInfo，PO 逐字承接 ---
    private String userName;
    private String userPhoto;
    private String toUserName;
    private String moduleName;
    private String functionName;
}

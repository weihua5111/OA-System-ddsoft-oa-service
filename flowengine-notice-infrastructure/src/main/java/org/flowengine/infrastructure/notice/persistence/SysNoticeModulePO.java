package org.flowengine.infrastructure.notice.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** fe_oa_notice_module 持久化对象（M4 notice 批：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致，含未读数统计列位）。 */
@Data
@Accessors(chain = true)
@TableName("fe_oa_notice_module")
public class SysNoticeModulePO implements Serializable {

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
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    // --- 非持久化字段：纯化前实体同样以普通列位参与 TableInfo，PO 逐字承接 ---
    private Long count;
}

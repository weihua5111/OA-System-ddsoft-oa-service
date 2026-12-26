package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 表 audit_code_seq 的持久化对象（复合主键 tenant_id + code_prefix + period，无单 id）。 */
@Data
@TableName("audit_code_seq")
public class AuditCodeSeqDO {

    private String codePrefix;
    private String period;
    private Integer currentVal;
}
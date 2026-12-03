package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/**
 * DataSelectorUser（domain 模型）。
 *
 * <p>字段严格对齐 infrastructure 的 FeDataSelectorUserPO，保证直接序列化时 JSON 形状不变。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataSelectorUser {

    private Long id;
    private Long selectorId;
    private String userId;
    private String userName;
    private String deptId;
    private String deptName;
    private String autoAssign;
    private String remark;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}

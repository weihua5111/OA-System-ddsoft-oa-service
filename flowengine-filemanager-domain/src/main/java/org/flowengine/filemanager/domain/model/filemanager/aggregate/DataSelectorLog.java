package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/**
 * DataSelectorLog（domain 模型）。
 *
 * <p>字段严格对齐 infrastructure 的 FeDataSelectorLogsPO，保证直接序列化时 JSON 形状不变。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataSelectorLog {

    private Long id;
    private String queryUserId;
    private String queryUserName;
    private LocalDateTime queryTime;
    private String queryKeyword;
    private String queryResult;
    private Long orderId;
    private String selectorName;
    private String remark;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}

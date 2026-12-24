package org.flowengine.domain.model.form.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 表单数据表文档聚合根（对应 fe_form_table_doc）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormTableDoc {

    private Long id;

    private String docName;

    private String docType;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantId;

    /**
     * 工厂方法：创建新文档元数据（内容行由同事务写入 fe_form_table_content）。
     */
    public static FormTableDoc create(String docName, String docType, String tenantId, String createBy) {
        LocalDateTime now = LocalDateTime.now();
        return FormTableDoc.builder()
                .docName(docName)
                .docType(docType)
                .tenantId(tenantId)
                .createBy(createBy)
                .createTime(now)
                .updateBy(createBy)
                .updateTime(now)
                .delFlag("0")
                .build();
    }
}

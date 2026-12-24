package org.flowengine.domain.model.form.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 表单数据表文档内容（对应 fe_form_table_content）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormTableDocContent {

    private Long id;

    private Long docId;

    private String content;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantId;

    /**
     * 工厂方法：创建文档首版内容；docId 由仓储在文档元数据落库后回填。
     */
    public static FormTableDocContent create(String content, String tenantId, String createBy) {
        LocalDateTime now = LocalDateTime.now();
        return FormTableDocContent.builder()
                .content(content)
                .tenantId(tenantId)
                .createBy(createBy)
                .createTime(now)
                .updateBy(createBy)
                .updateTime(now)
                .delFlag("0")
                .build();
    }
}

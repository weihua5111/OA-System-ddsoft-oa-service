package org.flowengine.domain.model.form.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 表单字段版本聚合根
 *
 * 保存字段在不同版本下的属性变更记录
 *
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormFieldVersion {

    private String id;
    private String formId;
    private String fieldProp;
    private Integer versionNo;
    private String versionName;
    private String versionDesc;
    private String fieldContent;
    private Integer contentLength;
    private String createBy;
    private String createByName;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String remark;

    // 20261212-chenweihua 字段版本创建缺省收进实体：delFlag 恒 0、创建时间取当下，更新时间不写（既有口径）
    /**
     * 工厂方法：创建字段版本记录，业务字段原样透传。
     */
    public static FormFieldVersion initForCreate(String formId, String fieldProp, Integer versionNo,
                                                 String fieldContent, String createBy, String createByName) {
        return FormFieldVersion.builder()
                .formId(formId)
                .fieldProp(fieldProp)
                .versionNo(versionNo)
                .fieldContent(fieldContent)
                .createBy(createBy)
                .createByName(createByName)
                .createTime(LocalDateTime.now())
                .delFlag(0)
                .build();
    }
}
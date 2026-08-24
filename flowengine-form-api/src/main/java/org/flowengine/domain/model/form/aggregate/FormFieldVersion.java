package org.flowengine.domain.model.form.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 20260628-陈伟华-表单字段版本聚合根
 *
 * 保存字段在不同版本下的属性变更记录
 *
 * @author Cursor (20260628 完整实现)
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
}
package org.flowengine.form.domain.model.aggregate;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 快捷应用聚合根
 *
 * <p>M4 form F1 补收（ADR-0006）：表映射注解全部剥离，SQL 形态由
 * {@code org.flowengine.infrastructure.form.persistence.AppQuicklyPO} 逐字承接；
 * 本类字段集与 Jackson 序列化形状保持原样，由 AppFamilyPurityTest 差分锁定。
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class AppQuickly implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;

    private String title;
    private String appList;
    private String img;
    private Integer sortNo;
    private String status;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    private Integer delFlag;
}

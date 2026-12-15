package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM敏感词持久化对象（M4 im I1 批：字段与注解逐字承接纯化前 {@code ImSensitiveWord} 实体）。
 */
@Data
@TableName("im_sensitive_word")
public class ImSensitiveWordPO {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 分类 */
    private String category;

    /** 敏感词或正则表达式 */
    private String word;

    /** 是否为正则表达式 */
    private Boolean isRegex;

    /** 状态：0-禁用 1-启用 */
    private Integer status;

    /** 创建人 */
    private String createdBy;

    /** 创建时间 */
    private LocalDateTime createdTime;

    /** 更新人 */
    private String updatedBy;

    /** 更新时间 */
    private LocalDateTime updatedTime;

    /** 备注 */
    private String remark;
}

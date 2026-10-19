package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 快捷应用表 newtab_quick_app
 * 20260515-陈伟华-用户自定义快捷应用栏
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("newtab_quick_app")
public class NewtabQuickApp extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    // 表无 create_dept 列且 create_by 为 varchar，与 BaseEntity 的 Long 审计字段不符
    // （SELECT 会拼出不存在的 create_dept 导致整查询 500），参照 NewtabPageSettings 屏蔽
    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long updateBy;

    /**
     * 应用ID
     */
    private Long appId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 排序号
     */
    private Integer sortNo;

    /**
     * 来源:pc/mobile
     */
    private String source;

    /**
     * 删除标志:0-正常 1-已删除
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}

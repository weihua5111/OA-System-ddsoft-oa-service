package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serializable;
import java.util.Date;

/**
 * 新标签页专题表 newtab_topic
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("newtab_topic")
public class NewtabTopic extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * create_by/update_by 在 BaseEntity 中存在，但表使用 create_user 列名
     */
    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long updateBy;

    private String name;

    private String cover;

    private String description;

    private Integer sort;

    private String effectiveUser;

    private String effectiveDept;

    private String effectiveRole;

    @TableLogic
    private Integer delFlag;

    private String remark;
}

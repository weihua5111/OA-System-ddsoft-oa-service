package org.flowengine.common.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_design_page_version")
public class SysDesignPageVersion extends BaseEntity {
    /**
     * 版本ID
     */
    @TableId(value = "version_id", type = IdType.ASSIGN_ID)
    private Long versionId;

    /**
     * 页面ID
     */
    private Long pageId;
    private Integer version;
    private String pageData;
    private String comment;
    private String status;
}

package org.flowengine.common.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_design_page")
public class SysDesignPage extends BaseEntity {
    /**
     * 页面ID
     */
    @TableId(value = "page_id", type = IdType.ASSIGN_ID)
    private Long pageId;
    private String pageName;
    private String pageCode;
    private String pageType;
    private String status;
}

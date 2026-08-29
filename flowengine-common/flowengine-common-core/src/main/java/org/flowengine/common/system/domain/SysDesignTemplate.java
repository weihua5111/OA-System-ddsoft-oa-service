package org.flowengine.common.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_design_template")
public class SysDesignTemplate extends BaseEntity {
    /**
     * 模板ID
     */
    @TableId(value = "template_id", type = IdType.ASSIGN_ID)
    private Long templateId;
    private String templateCode;
    private String templateType;
    private String previewImages;
    private String templateData;
    private String category;
    private String status;
}

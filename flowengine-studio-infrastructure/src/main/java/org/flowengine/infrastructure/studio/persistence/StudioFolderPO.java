package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_folder 持久化对象（M4 studio B1 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_folder")
public class StudioFolderPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;

    /** 文件夹显示名 */
    private String folderName;

    private Integer sortOrder;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}

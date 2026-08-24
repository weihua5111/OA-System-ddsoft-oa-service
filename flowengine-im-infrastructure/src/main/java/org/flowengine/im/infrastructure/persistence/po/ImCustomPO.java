package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("im_custom")
public class ImCustomPO {
    @TableId(type = IdType.ASSIGN_UUID)
    private String customListId;
    private String photo;
    private String listName;
    private String customListUrl;
    private Integer urlType;
    private String urlContent;
    private String authorityManagement;
    private String authorityManagementContent;
    private String num;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}

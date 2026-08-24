package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 字典类型PO
 */
@Data
@TableName("sys_dict_type")
public class SysDictTypePO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long dictId;

    private String dictName;

    private String dictType;

    private String status;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;
}

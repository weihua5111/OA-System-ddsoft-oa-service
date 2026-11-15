package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261115-chenweihua：P2-08 文件标签字典 PO。
 */
@Data
@TableName("fe_file_tag")
public class FeFileTagPO implements Serializable {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String tagName;

    private String color;

    private String createBy;

    private LocalDateTime createTime;

    private String tenantId;
}
package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261115-chenweihua：P1-08 内容寻址存储对象 PO（物理去重 + 引用计数）。
 */
@Data
@TableName("fe_file_storage_object")
public class FeFileStorageObjectPO implements Serializable {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String contentHash;

    private String physicalPath;

    private Long refCount;

    private Long sizeBytes;

    private String suffix;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
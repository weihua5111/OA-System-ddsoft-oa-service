package org.flowengine.dataquery.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 原表格文件持久化对象（fe_data_query_source）。
 *
 * <p>20261117-chenweihua：query_id 直接作主键（IdType.INPUT），一套查询系统一份文件；
 * content 用 byte[] 承接 PG 的 bytea，由 MyBatis 默认 ByteArrayTypeHandler 完成映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_data_query_source")
public class DataQuerySourcePO {

    @TableId(value = "query_id", type = IdType.INPUT)
    private Long queryId;

    private String fileName;

    private Long fileSize;

    private byte[] content;

    private String tenantId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

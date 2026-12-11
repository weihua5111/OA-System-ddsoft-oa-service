package org.flowengine.dataquery.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 数据查询系统留存的原表格文件（表 fe_data_query_source）。
 *
 * <p>：留存原文件解决了两个只有「解析结果」时做不到的事：
 * <ul>
 *   <li>编辑页修改表头行 / 开始行后，能按新口径重新解析并重建行数据；</li>
 *   <li>管理端可以下载用户当初上传的电子表格。</li>
 * </ul>
 * 一套查询系统只保留当前这一份，换表即覆盖，不做历史版本。
 */
@Data
@Accessors(chain = true)
public class DataQuerySource implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long queryId;

    /** 原始文件名（含扩展名，解析器按扩展名识别 xlsx/xls/csv） */
    private String fileName;

    /** 文件字节数 */
    private Long fileSize;

    /** 原始文件内容 */
    private byte[] content;

    private String tenantId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /** 原文件必须已留存且非空，否则无法按新口径重解析；null 实体与空内容同一文案 */
    public static DataQuerySource requireStored(DataQuerySource source) {
        if (source == null || source.getContent() == null || source.getContent().length == 0) {
            throw new ServiceException("原表格文件未留存，无法重新解析；请重新上传表格",
                    DataQueryCodes.BAD_REQUEST);
        }
        return source;
    }
}

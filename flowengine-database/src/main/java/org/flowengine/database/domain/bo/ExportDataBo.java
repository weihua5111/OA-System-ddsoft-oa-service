package org.flowengine.database.domain.bo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 数据导出请求参数
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class ExportDataBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 连接ID
     */
    private Long connectionId;

    /**
     * SQL语句
     */
    private String sql;

    /**
     * 文件名
     */
    private String fileName;
}

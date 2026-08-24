package org.flowengine.database.domain.bo;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 数据库连接查询参数
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class ConnectionQueryBo {

    /**
     * 关键词（搜索名称、主机、数据库）
     */
    private String keyword;

    /**
     * 数据库类型
     */
    private String type;

    /**
     * 页码
     */
    private Integer pageNum = 1;

    /**
     * 每页条数
     */
    private Integer pageSize = 10;
}

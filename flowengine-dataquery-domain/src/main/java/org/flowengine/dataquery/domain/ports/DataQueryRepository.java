package org.flowengine.dataquery.domain.ports;

import org.flowengine.dataquery.domain.common.PageResult;
import org.flowengine.dataquery.domain.entity.DataQueryConfig;

/**
 * 查询系统配置仓储端口（实现见 infrastructure）。
 * 20261116-chenweihua：领域层只声明「要什么」，不声明「怎么查」；
 * 表名、列名、JSON 转换一律留在 infrastructure。
 */
public interface DataQueryRepository {

    PageResult<DataQueryConfig> selectPage(int pageNum, int pageSize, String keyword);

    DataQueryConfig selectById(Long id);

    /** 公开端按短码取配置（含停用/已过期的，交给应用层判断状态，不在这里拦） */
    DataQueryConfig selectByAccessCode(String accessCode);

    Long insert(DataQueryConfig config);

    int update(DataQueryConfig config);

    int updateStatus(Long id, String status, String updateBy);

    /** 逻辑删除（del_flag=1） */
    int logicDelete(Long id, String updateBy);

    boolean existsAccessCode(String accessCode);
}

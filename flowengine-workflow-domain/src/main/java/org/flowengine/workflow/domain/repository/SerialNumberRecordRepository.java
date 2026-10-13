package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.SerialNumberRecord;

import java.util.Optional;

/**
 * 编号记录仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_serial_record 表的读写操作，应用层通过此接口访问流水号记录，不直接依赖 Mapper/PO。
 * <p>
 * 删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）完全由 infrastructure 侧决定，
 * 端口不再重复表达。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface SerialNumberRecordRepository {

    /**
     * 新增编号记录
     *
     * @param serialNumberRecord 编号记录
     * @return 新增后的编号记录（含 ASSIGN_ID 回填的主键 id）
     */
    SerialNumberRecord insert(SerialNumberRecord serialNumberRecord);

    /**
     * 根据流程定义ID和周期标识查询记录
     * <p>
     * periodKey 的取值（按日/月/年/GLOBAL 切换）属于业务规则，由调用方算好传入，
     * 端口不感知其格式。
     *
     * @param definitionId 流程定义ID
     * @param periodKey    周期标识
     * @return 编号记录，不存在时返回空
     */
    Optional<SerialNumberRecord> findByDefinitionIdAndPeriod(String definitionId, String periodKey);

    /**
     * 根据主键更新编号记录
     *
     * @param serialNumberRecord 编号记录
     * @return 影响行数
     */
    int updateById(SerialNumberRecord serialNumberRecord);
}

package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.SerialNumber;

import java.util.Optional;

/**
 * 编号配置仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_serial_number 表的读写操作，应用层通过此接口访问编号配置，不直接依赖 Mapper/PO。
 * <p>
 * 删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）完全由 infrastructure 侧决定，
 * 端口不再重复表达。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface SerialNumberRepository {

    /**
     * 新增编号配置
     *
     * @param serialNumber 编号配置
     * @return 新增后的编号配置（含 ASSIGN_ID 回填的主键 id）
     */
    SerialNumber insert(SerialNumber serialNumber);

    /**
     * 根据主键ID查询单条
     *
     * @param id 配置ID
     * @return 编号配置，不存在时返回空
     */
    Optional<SerialNumber> findById(Long id);

    /**
     * 根据流程定义ID查询编号配置
     *
     * @param definitionId 流程定义ID
     * @return 编号配置，不存在时返回空
     */
    Optional<SerialNumber> findByDefinitionId(String definitionId);

    /**
     * 根据主键更新编号配置
     *
     * @param serialNumber 编号配置
     * @return 影响行数
     */
    int updateById(SerialNumber serialNumber);

    /**
     * 乐观锁更新序列值（CAS）
     * <p>
     * CAS 语义：仅当库里的 current_sequence 仍等于 expectedValue 时才写入 newValue，
     * 影响行数为 0 即表示被其他线程抢先改过，调用方据此重试。
     * <p>
     * 20261013-A0-2 该方法的 {@code COALESCE(current_sequence, 0)} 比对（current_sequence
     * 首次使用前为 NULL）是并发正确性的一部分，SQL 一字不得改写、也不得下沉为读-改-写：
     * 拆成「先查再判断再写」会把单条 UPDATE 的原子性变成竞态。
     *
     * @param configId      配置ID
     * @param expectedValue 期望旧值（用于乐观锁比对）
     * @param newValue      新值
     * @return 影响行数，0 表示 CAS 未命中（被他人抢先修改）
     */
    int updateSequenceWithOptimisticLock(Long configId, Long expectedValue, Long newValue);
}

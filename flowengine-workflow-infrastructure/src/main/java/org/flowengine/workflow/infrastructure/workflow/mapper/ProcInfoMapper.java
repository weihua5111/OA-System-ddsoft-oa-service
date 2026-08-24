package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import java.util.List;

/**
 * 流程定义Mapper - 对应 fe_wf_proc_info 表
 */
@Mapper
public interface ProcInfoMapper extends BaseMapper<ProcInfoPO> {

    @Select("SELECT * FROM fe_wf_proc_info WHERE proc_id = #{procId} AND del_flag = 0 LIMIT 1")
    ProcInfoPO selectByProcId(@Param("procId") String procId);

    @Select("SELECT * FROM fe_wf_proc_info WHERE key = #{key} AND version = #{version} AND del_flag = 0 LIMIT 1")
    ProcInfoPO selectByKeyAndVersion(@Param("key") String key, @Param("version") Integer version);

    @Select("SELECT * FROM fe_wf_proc_info WHERE key = #{key} AND del_flag = 0 ORDER BY version DESC LIMIT 1")
    ProcInfoPO selectLatestByKey(@Param("key") String key);

    @Select("SELECT * FROM fe_wf_proc_info WHERE modelid = #{modelId} AND del_flag = 0 ORDER BY version DESC LIMIT 1")
    ProcInfoPO selectLatestByModelId(@Param("modelId") String modelId);

    @Select("SELECT * FROM fe_wf_proc_info WHERE cateid = #{cateid} AND del_flag = 0 ORDER BY id DESC")
    List<ProcInfoPO> selectByCateid(@Param("cateid") Long cateid);

    @Select("SELECT * FROM fe_wf_proc_info WHERE del_flag = 0 ORDER BY id DESC")
    List<ProcInfoPO> selectAllActive();

    /**
     * 获取流程的所有版本
     */
    @Select("SELECT * FROM fe_wf_proc_info WHERE key = #{key} ORDER BY version DESC")
    List<ProcInfoPO> selectByKey(@Param("key") String key);

    /**
     * 物理删除：根据模型Key查询所有版本的流程定义记录
     * 用于彻底删除（authenticDeleteModel）时级联清理
     */
    @Select("SELECT * FROM fe_wf_proc_info WHERE key = #{modelKey}")
    List<ProcInfoPO> selectAllByModelKey(@Param("modelKey") String modelKey);

    /**
     * 物理删除：根据模型Key删除所有版本的流程定义记录
     * 用于彻底删除（authenticDeleteModel）时级联清理
     */
    @Delete("DELETE FROM fe_wf_proc_info WHERE key = #{modelKey}")
    int deleteByModelKey(@Param("modelKey") String modelKey);

    /**
     * 级联软删除：根据模型Key软删除所有版本的流程定义记录（del_flag=1）。
     * <p>
     * 配合流程定义删除（FlowModelApplicationService.delete）使用：
     * 删除 fe_wf_model 时同步把 fe_wf_proc_info 也置为 del_flag=1，
     * 这样 ProcessInstanceApplicationService.startCore 通过 selectLatestByKey
     * 走 WHERE key=? AND del_flag=0 的过滤时拿不到记录，流程发起被阻断。
     * 已运行的流程实例不受影响（fe_wf_inst_info 表没有这条查询路径上的过滤依赖）。
     */
    @Update("UPDATE fe_wf_proc_info SET del_flag = 1 WHERE key = #{modelKey} AND del_flag = 0")
    int logicDeleteByModelKey(@Param("modelKey") String modelKey);

    /**
     * 级联恢复：根据模型Key把 del_flag=1 的流程定义记录恢复为 del_flag=0。
     * <p>
     * 配合 FlowModelApplicationService.restoreModel 使用。
     * 已被删除的流程定义恢复后，必须同步恢复 fe_wf_proc_info，流程发起才能重新可用。
     * 注意只恢复 del_flag=1 的记录，避免误改正在使用的版本（防御性 SQL）。
     */
    @Update("UPDATE fe_wf_proc_info SET del_flag = 0 WHERE key = #{modelKey} AND del_flag = 1")
    int restoreByModelKey(@Param("modelKey") String modelKey);

    /**
     * 部署新版本时，把同 key 的所有 proc_info 行置 latest=0（除了即将被 insert 的新版本，
     * 由 exceptKeyProcVersion 指定的 (key, proc_version) 仍允许保留 1），
     * 用于确保 deploy 后 fe_wf_proc_info 只有 1 行 latest=1。
     * <p>SQL 故意保留：执行 deploy 后再 insert 最新版本，所以 SQL 不会与 INSERT 冲突。
     */
    @Update("UPDATE fe_wf_proc_info SET latest = 0 WHERE key = #{modelKey} AND latest = 1 AND del_flag = 0")
    int clearLatest(@Param("modelKey") String modelKey);

    /**
     * 更新流程实例配置（XML 定义）
     */
    int updateProcInstConfig(@Param("procId") String procId,
                             @Param("startFlowAppButton") Integer startFlowAppButton,
                             @Param("isDisplay") Integer isDisplay,
                             @Param("flowAppButton") String flowAppButton,
                             @Param("customButton") String customButton,
                             @Param("headPosition") String headPosition,
                             @Param("upAndDownSpacing") String upAndDownSpacing,
                             @Param("originalAngle") String originalAngle);
}

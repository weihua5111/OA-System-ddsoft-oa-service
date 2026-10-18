package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.ModelPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;

import java.util.List;

/**
 * 流程模型Mapper接口 - 对应 fe_wf_model 表
 *
 * 关于 selectByModelId 的入参：路径参数 /flowable/rest/models/{modelId} 传进来的是
 * fe_wf_model.id（雪花ID 字符串）。但 InstInfoPO.modelid 列也是 varchar，业务上
 * 既有"主键"也有"业务ID"两种用法，所以这里统一用 Object 重载，XML 里用 choose 路由：
 *   - Long  → 按主键 id 查
 *   - String（纯数字）→ CAST AS bigint 按主键查
 *   - String（非数字）→ 按 model_key 查
 */
@Mapper
public interface ModelMapper extends BaseMapper<ModelPO> {

    /**
     * 按主键 id 查询（推荐用这个）
     */
    ModelPO selectById(@Param("id") Long id);

    /**
     * 兼容老接口：原 selectByModelId(String) / selectByModelId(Long) 都通过这个 Object 重载走。
     * Long 按主键查；String 数字按主键查、非数字按 model_key 查。
     */
    ModelPO selectByModelId(@Param("modelId") Object modelId);

    /**
     * 按业务键 model_key 查询
     */
    ModelPO selectByModelKey(@Param("modelKey") String modelKey);

    /**
     * 按 category_id 查询模型列表
     * category_id 列是 bigint（V20261017 迁移）；调用方常传 String / Long 都行，XML 里 CAST 统一
     */
    List<ModelPO> selectByCateid(@Param("categoryId") Object categoryId);

    /**
     * 更新模型外部使用标识
     */
    @Update("UPDATE fe_wf_model SET external_use = #{externalUse} WHERE id = #{id}")
    int updateModelExternalUse(@Param("id") Long id, @Param("externalUse") String externalUse);

    /**
     * 更新流程实例属性（fe_wf_proc_info 表）
     */
    @Update("<script>" +
            "UPDATE fe_wf_proc_info SET " +
            "<if test='startFlowAppButton != null'>start_flow_app_button = #{startFlowAppButton},</if>" +
            "<if test='isDisplay != null'>is_display = #{isDisplay},</if>" +
            "<if test='flowAppButton != null'>flow_app_button = #{flowAppButton},</if>" +
            "<if test='customButton != null'>custom_button = #{customButton},</if>" +
            "<if test='headPosition != null'>head_position = #{headPosition},</if>" +
            "<if test='upAndDownSpacing != null'>up_and_down_spacing = #{upAndDownSpacing},</if>" +
            "<if test='originalAngle != null'>original_angle = #{originalAngle},</if>" +
            "WHERE proc_id = #{procid}" +
            "</script>")
    int updataProcInst(@Param("procid") String procid,
                       @Param("startFlowAppButton") String startFlowAppButton,
                       @Param("isDisplay") String isDisplay,
                       @Param("flowAppButton") String flowAppButton,
                       @Param("customButton") String customButton,
                       @Param("headPosition") String headPosition,
                       @Param("upAndDownSpacing") String upAndDownSpacing,
                       @Param("originalAngle") String originalAngle);

    /**
     * 获取流程知识库设置
     */
    @Select("SELECT flow_kb_set FROM fe_wf_proc_info WHERE proc_id = #{procId}")
    String getFlowKbSet(@Param("procId") String procId);

    /**
     * 获取流程实例信息
     */
    @Select("SELECT * FROM fe_wf_proc_info WHERE proc_id = #{procId} LIMIT 1")
    InstInfoPO selectProcInfoByProcId(@Param("procId") String procId);

    /**
     * 恢复已删除的模型 - 将del_flag设置为0
     */
    @Update("UPDATE fe_wf_model SET del_flag = 0 WHERE id = #{id} AND del_flag = 1")
    int restoreById(@Param("id") Long id);

    /**
     * 查询已删除的模型
     */
    @Select("SELECT * FROM fe_wf_model WHERE del_flag = 1")
    List<ModelPO> selectDeletedList();

    /**
     * 根据主键ID查询记录（含已删除），用于删除操作判断幂等。
     * 不加 del_flag 过滤，直接按 id 查。
     */
    @Select("SELECT * FROM fe_wf_model WHERE id = #{id} LIMIT 1")
    ModelPO selectByIdIncludeDeleted(@Param("id") Long id);

    /**
     * 逻辑删除：将 del_flag 设为 1（幂等，已删除的记录再次删除也返回成功）。
     * 不依赖 selectById（该方法有 del_flag=0 过滤），直接 UPDATE。
     */
    @Update("UPDATE fe_wf_model SET del_flag = 1 WHERE id = #{id}")
    int logicDeleteById(@Param("id") Long id);
}

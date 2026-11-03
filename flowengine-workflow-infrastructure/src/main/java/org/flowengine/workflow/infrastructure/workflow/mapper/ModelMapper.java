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
     * 20261102-新增：按「模型引用」读外部使用开关（fe_wf_model.external_use，0-否 1-是，可能为 NULL）。
     *
     * 为什么单开一条只查一列的 SQL，而不是复用 selectByModelId：
     *   1) ModelPO 没有映射 external_use 字段，加字段要动 resultMap / Base_Column_List，
     *      会影响所有已有查询；
     *   2) selectByModelId 是整行查询，会把 model_editor_json、bpmn_xml 等大文本一起拉回来，
     *      而外部使用开关要在「匿名发起」这种对外免登录接口上读，只取一列更省。
     * 入参兼容 proc_info.modelid 的两种历史写法（发布流程写主键数字串，老数据可能是 model_key）：
     * 纯数字按主键查、否则按业务键查，路由规则与 ModelMapper.xml 的 selectByModelId 完全一致。
     */
    @Select("<script>" +
            "SELECT external_use FROM fe_wf_model " +
            "WHERE (del_flag = 0 OR del_flag IS NULL) AND " +
            "<choose>" +
            "<when test='modelRef != null and modelRef.toString().matches(\"^[0-9]+$\")'>" +
            "id = CAST(#{modelRef} AS bigint)" +
            "</when>" +
            "<otherwise>model_key = CAST(#{modelRef} AS text)</otherwise>" +
            "</choose> " +
            "ORDER BY version DESC LIMIT 1" +
            "</script>")
    Integer selectExternalUseByModelRef(@Param("modelRef") String modelRef);

    /**
     * 20261102-新增：按主键取模型业务键（model_key），单列查询。
     *
     * 匿名发起链路上，前端新建流程 URL 带的是 fe_wf_model.id，而 proc_info 只认
     * proc_id / modelid / key；要用它反查 proc_info，得先拿到同一模型的 model_key
     * （proc_info.key 与 fe_wf_model.model_key 同值，发布链路即按此对齐）。
     * 不复用 selectById：那条会连 model_editor_json、bpmn_xml、form_json 等大文本
     * 一起拉回来，免登录接口上只为拿一个字符串不值得。
     */
    @Select("SELECT model_key FROM fe_wf_model " +
            "WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    String selectModelKeyById(@Param("id") long id);

    /**
     * 20261102-新增：按业务键取「优先模型行」的主键（单列查询）。
     *
     * 老数据的 proc_info.modelid 存的是哨兵 '-1'（见发布链路历史实现），既不能按主键查
     * 也不能按 model_key 查，会让匿名发起在「流程模型不存在」上死掉。这里按业务键挑一行：
     * 同一 model_key 下草稿与已发布并存，所以排序固定为
     * latest_version DESC（当前生效版）→ version DESC → id DESC，
     * 保证多次调用结果一致，不会像「WHERE model_key = ? LIMIT 1」那样随机命中草稿行。
     */
    @Select("SELECT id FROM fe_wf_model " +
            "WHERE model_key = #{modelKey} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY latest_version DESC NULLS LAST, version DESC, id DESC LIMIT 1")
    Long selectPreferredIdByModelKey(@Param("modelKey") String modelKey);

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

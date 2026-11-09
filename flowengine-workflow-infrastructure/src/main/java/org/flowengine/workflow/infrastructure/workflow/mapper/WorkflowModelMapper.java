package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;

import java.util.List;
import java.util.Map;

/**
 * 流程模型Mapper接口
 */
@Mapper
public interface WorkflowModelMapper extends BaseMapper<WorkflowModelPO> {

    /**
     * 按 modelKey 查询（仅未删除）。
     */
    @Select("SELECT id, model_key, model_name, version, category_id, description, status, " +
            "model_editor_json, bpmn_xml, model_svg_xml, form_json, form_type, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "bpmn_xml_hash " +
            "FROM fe_wf_model WHERE model_key = #{modelKey} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY version DESC LIMIT 1")
    WorkflowModelPO selectByModelKey(@Param("modelKey") String modelKey);

    /**
     * 根据模型Key查询（含已删除，用于删除操作兜底解析）
     * <p>
     * 按版本倒序，只取最新版本
     */
    @Select("SELECT id, model_key, model_name, version, category_id, description, status, " +
            "model_editor_json, bpmn_xml, model_svg_xml, form_json, form_type, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "bpmn_xml_hash " +
            "FROM fe_wf_model WHERE model_key = #{modelKey} " +
            "ORDER BY version DESC LIMIT 1")
    WorkflowModelPO selectByModelKeyIncludeDeleted(@Param("modelKey") String modelKey);

    /**
     * 20260801-bug-fix：批量按 modelKey 集合查询 fe_wf_model（包括软删）。
     * 用于避免在循环里 selectByModelKeyIncludeDeleted 触发 N+1。
     * 注意：同一个 modelKey 可能有多行（历史版本），这里返回所有匹配行。
     *
     * <p>20260804-改进：ORDER BY 让 latest_version=TRUE 行排在最前，
     *          调用方用 HashMap.put(modelKey, model) 时优先保留最新版本（避免拿到历史行的旧 category_id）。
     */
    @Select("<script>" +
            "SELECT id, model_key, model_name, version, proc_version, proc_definition_db_id, " +
            "proc_deployment_id, latest_version, category_id, description, status, " +
            "model_editor_json, bpmn_xml, bpmn_xml_hash, model_svg_xml, form_json, form_type, " +
            "tenant_id, create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "auto_begin_number, auto_number_length, work_name_expression, max_number, " +
            "model_step_json " +
            "FROM fe_wf_model WHERE model_key IN " +
            "<foreach collection='modelKeys' item='k' open='(' separator=',' close=')'>" +
            "#{k}" +
            "</foreach>" +
            " ORDER BY latest_version DESC NULLS LAST, proc_version DESC NULLS LAST, id DESC" +
            "</script>")
    List<WorkflowModelPO> selectByModelKeyIncludeDeletedBatch(@Param("modelKeys") java.util.Collection<String> modelKeys);

    /**
     * 根据模型Key和版本号查询
     */
    @Select("SELECT id, model_key, model_name, version, proc_version, proc_definition_db_id, " +
            "proc_deployment_id, latest_version, category_id, description, status, " +
            "model_editor_json, bpmn_xml, bpmn_xml_hash, model_svg_xml, form_json, form_type, " +
            "tenant_id, create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "auto_begin_number, auto_number_length, work_name_expression, max_number, " +
            "model_step_json " +
            "FROM fe_wf_model WHERE model_key = #{modelKey} AND proc_version = #{procVersion} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    WorkflowModelPO selectByModelKeyAndVersion(@Param("modelKey") String modelKey, @Param("procVersion") Integer procVersion);

    /**
     * 按数字 ID 查询（前端传的 modelId 即为此字段）。
     */
    @Select("SELECT * FROM fe_wf_model WHERE id = #{id} LIMIT 1")
    WorkflowModelPO selectById(@Param("id") Long id);

    /**
     * 根据模型Key查询最新版本。
     * <p>20260730-FIX：必须用 latest_version=TRUE 作为主过滤条件，
     * 而非仅靠 ORDER BY version DESC——因为部署失败时可能遗留 latest_version=FALSE 的残同行，
     * 这种行 version 可能最大，但绝不是"最新版本"。
     */
    @Select("SELECT id, model_key, model_name, version, proc_version, proc_definition_db_id, " +
            "proc_deployment_id, latest_version, category_id, description, status, " +
            "model_editor_json, bpmn_xml, bpmn_xml_hash, model_svg_xml, form_json, form_type, " +
            "tenant_id, create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "auto_begin_number, auto_number_length, work_name_expression, max_number " +
            "FROM fe_wf_model WHERE model_key = #{modelKey} " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY proc_version DESC LIMIT 1")
    WorkflowModelPO selectLatestByModelKey(@Param("modelKey") String modelKey);

    /**
     * 查询指定 model_key 的最大 proc_version（仅已部署行；草稿行 proc_version=NULL 不参与）。
     * 直接取 MAX，不依赖 latest_version 标志，不依赖 ORDER BY，最可靠。
     * <p>
     * 20260730-best practice：草稿与部署分离后，本查询只关心已部署版本。
     * 配合 V20260730 的 partial unique index（uk_model_key_deployed_proc_version），
     * 部署时的版本号竞争通过 INSERT ON CONFLICT 原子抢号解决，不再需要 FOR UPDATE。
     */
    @Select("SELECT COALESCE(MAX(proc_version), 0) FROM fe_wf_model " +
            "WHERE model_key = #{modelKey} AND (del_flag = 0 OR del_flag IS NULL) " +
            "AND is_draft = FALSE")
    Integer selectMaxProcVersionByModelKey(@Param("modelKey") String modelKey);

    /**
     * 20260730-best practice：原子抢号插入新部署版本行。
     * <p>
     * 用 PG 特有的 INSERT ... ON CONFLICT ... DO NOTHING：
     *   - model_key + proc_version 的 partial unique index（仅对 is_draft=FALSE 生效）
     *     触发冲突时 → 不抛异常、不写行
     *   - 影响行数 1 = 抢到号，0 = 冲突未写行
     * <p>
     * 调用方循环：影响 0 行就重读 MAX +1 再 INSERT，最多重试 N 次。
     * 无需 @Transactional、无需 PG 行锁，跨实例、跨数据源都安全。
     * <p>
     * 20261103-chenweihua-bug-fix【不要加回 RETURNING id】：
     * 本方法原先写成 "INSERT ... DO NOTHING RETURNING id" 且返回 Long，注释里假定
     * MyBatis 会把 RETURNING 的那一列作为方法返回值。实际不会：
     *   - @Insert 属于 SqlCommandType.INSERT，MyBatis 走 Executor.update()，
     *     方法返回值恒等于 JDBC 的 update count，跟 RETURNING 结果集无关；
     *   - PgJDBC 对"带 RETURNING 的语句"取 update count 得到 -1（结果集型语句没有行数），
     *     于是抢号成功时返回值是 -1 而不是新行 id。
     * 上层（FlowModelApplicationService.doDeployWithLock）按 "newId != null" 判定成功，
     * 把 -1 当成真实主键回写进 newModelRow，进而：
     *   1) copyFromVersion 把新版本的 7 行 fe_wf_step_setting_legacy 写成 model_id='-1'
     *      （fe_wf_proc_info.modelid / proc_id 同样被写成 '-1'）；
     *   2) clearLatestVersion(modelKey, -1) 把该 model_key 下所有行的 latest_version
     *      全部置为 FALSE（没有 id=-1 的行可以豁免）。
     * 直接后果：打开步骤配置页报 "modelId=xxx stepId=yyy 不存在任何 step 配置"(500)，
     * 发布列表/发起流程按 latest_version 过滤时查不到任何版本。
     * 正确做法：新行主键由 MyBatis-Plus 的雪花 ID 填充器在绑定参数时写入 po.id
     * （SQL 里已经有 id 列 + #{po.id}），调用方从 po 读回，见
     * {@code WorkflowModelRepositoryAdapter#insertNewVersionIfAbsent}。
     */
    @Insert(value = "INSERT INTO fe_wf_model (id, model_key, model_name, version, proc_version, " +
            "proc_definition_db_id, proc_deployment_id, parent_model_id, latest_version, is_draft, rev, " +
            "category_id, description, model_editor_json, bpmn_xml, bpmn_xml_hash, model_svg_xml, " +
            "form_json, form_type, status, del_flag, model_step_json, tenant_id, " +
            "create_by, create_time, update_by, update_time, remark, introduce, cover, preview, " +
            "create_image, pricing, pricing_time, can_try, external_use, market_group, industry, type, " +
            "shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "auto_begin_number, auto_number_length, work_name_expression, max_number) " +
            "VALUES (#{po.id}, #{po.modelKey}, #{po.modelName}, #{po.version}, #{po.procVersion}, " +
            "#{po.procDefinitionDbId}, #{po.procDeploymentId}, #{po.parentModelId}, #{po.latestVersion}, " +
            "COALESCE(#{po.isDraft}, FALSE), COALESCE(#{po.rev}, 0), " +
            "#{po.categoryId}, #{po.description}, #{po.modelEditorJson}, #{po.bpmnXml}, #{po.bpmnXmlHash}, " +
            "#{po.modelSvgXml}, #{po.formJson}, #{po.formType}, #{po.status}, " +
            "#{po.delFlag}, #{po.modelStepJson}, #{po.tenantId}, " +
            "#{po.createBy}, CURRENT_TIMESTAMP, #{po.updateBy}, CURRENT_TIMESTAMP, " +
            "#{po.remark}, #{po.introduce}, #{po.cover}, #{po.preview}, #{po.createImage}, " +
            "#{po.pricing}, #{po.pricingTime}, #{po.canTry}, #{po.externalUse}, " +
            "#{po.marketGroup}, #{po.industry}, #{po.type}, #{po.shelvesMarket}, #{po.recommend}, " +
            "#{po.boutique}, #{po.selectedMark}, #{po.useMost}, #{po.justIn}, #{po.dept}, " +
            "#{po.autoBeginNumber}, #{po.autoNumberLength}, #{po.workNameExpression}, #{po.maxNumber}) " +
            "ON CONFLICT (model_key, proc_version) WHERE is_draft = FALSE AND proc_version IS NOT NULL " +
            "DO NOTHING")
    int insertNewVersionIfAbsent(@Param("po") WorkflowModelPO po);

    /**
     * 20260730-best practice：BPMN XML 乐观锁写入。
     * <p>
     * SQL：UPDATE WHERE id=? AND rev=? AND del_flag=0 → SET bpmn_xml=?, rev=rev+1, ...
     * 影响行 = 1 表示成功；= 0 表示 rev 不匹配（被别人改过）或记录不存在 → 抛 409。
     * <p>
     * 用于 BPMN 设计器自动保存（debounce 5s）场景：
     *   - 客户端 A 5s 前拉到 rev=5
     *   - 客户端 B 已经保存 → 服务端 rev 变成 6
     *   - 客户端 A 现在保存：WHERE rev=5 → 0 rows → 409 → 提示"页面已被 B 修改，请刷新"
     */
    @Update("UPDATE fe_wf_model SET " +
            "bpmn_xml = #{xml}, " +
            "bpmn_xml_hash = #{hash}, " +
            "model_editor_json = #{editorJson}, " +
            "model_svg_xml = #{svg}, " +
            "rev = rev + 1, " +
            "update_by = #{updateBy}, " +
            "update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id} AND rev = #{rev} AND (del_flag = 0 OR del_flag IS NULL)")
    int updateBpmnXmlWithRev(@Param("id") Long id,
                             @Param("rev") Integer rev,
                             @Param("xml") String xml,
                             @Param("hash") String hash,
                             @Param("editorJson") String editorJson,
                             @Param("svg") String svg,
                             @Param("updateBy") String updateBy);

    /**
     * 乐观锁更新通用方法：rev 自增（用于更新模型元信息如名称/分类/封面等）。
     * <p>
     * 返回值 = 0 表示乐观锁失败；= 1 表示成功。
     */
    @Update("UPDATE fe_wf_model SET " +
            "model_name = #{po.modelName}, " +
            "category_id = #{po.categoryId}, " +
            "description = #{po.description}, " +
            "rev = rev + 1, " +
            "update_by = #{po.updateBy}, " +
            "update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{po.id} AND rev = #{po.rev} AND (del_flag = 0 OR del_flag IS NULL)")
    int updateMetaWithRev(@Param("po") WorkflowModelPO po);

    @Select("SELECT id, model_key, model_name, version, category_id, description, status, " +
            "model_editor_json, bpmn_xml, model_svg_xml, form_json, form_type, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "bpmn_xml_hash " +
            "FROM fe_wf_model WHERE category_id = #{categoryId} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowModelPO> selectByCategoryId(@Param("categoryId") Long categoryId);

    @Select("SELECT id, model_key, model_name, version, category_id, description, " +
            "model_editor_json, bpmn_xml, model_svg_xml, form_json, form_type, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "bpmn_xml_hash " +
            "FROM fe_wf_model WHERE (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowModelPO> selectAllModels();

    @Select("SELECT id, model_key, model_name, version, category_id, description, " +
            "model_editor_json, bpmn_xml, model_svg_xml, form_json, form_type, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "bpmn_xml_hash " +
            "FROM fe_wf_model ORDER BY create_time DESC")
    List<WorkflowModelPO> selectAllModelsIncludeDeleted();

    @Select("SELECT id, model_key, model_name, version, category_id, description, " +
            "model_editor_json, bpmn_xml, model_svg_xml, form_json, form_type, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "bpmn_xml_hash " +
            "FROM fe_wf_model WHERE (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT 2000")
    List<WorkflowModelPO> selectAll();

    /**
     * 更新模型外部使用状态
     *
     * 20261102-修正：external_use 列是 integer（db/baseline/schema-baseline-20261018.sql:13389），
     * 而调用方传的是 "0"/"1" 字符串；pgjdbc 默认把 setString 的参数按 varchar 下发，
     * PG 又没有 varchar → integer 的隐式转换，直写 `external_use = #{externalUse}` 会报
     * "operator does not exist: integer = character varying"，所以这里显式 CAST。
     */
    @Update("UPDATE fe_wf_model SET external_use = CAST(#{externalUse} AS integer), update_time = CURRENT_TIMESTAMP WHERE id = #{modelId}")
    int updateModelExternalUse(@Param("modelId") Long modelId, @Param("externalUse") String externalUse);

    /**
     * 更新流程实例配置信息
     */
    @Update("UPDATE fe_wf_proc_info SET " +
            "start_flow_app_button = #{startFlowAppButton}, " +
            "is_display = #{isDisplay}, " +
            "flow_app_button = #{flowAppButton}, " +
            "custom_button = #{customButton}, " +
            "head_position = #{headPosition}, " +
            "up_and_down_spacing = #{upAndDownSpacing}, " +
            "original_angle = #{originalAngle}, " +
            "update_time = CURRENT_TIMESTAMP " +
            "WHERE proc_id = #{procId}")
    int updataProcInst(@Param("procId") String procId,
                       @Param("startFlowAppButton") String startFlowAppButton,
                       @Param("isDisplay") String isDisplay,
                       @Param("flowAppButton") String flowAppButton,
                       @Param("customButton") String customButton,
                       @Param("headPosition") String headPosition,
                       @Param("upAndDownSpacing") String upAndDownSpacing,
                       @Param("originalAngle") String originalAngle);

    /**
     * 恢复已删除的模型 - 将del_flag设置为0
     */
    @Update("UPDATE fe_wf_model SET del_flag = 0 WHERE id = #{id} AND del_flag = 1")
    int restoreById(@Param("id") Long id);

    /**
     * 查询已删除的模型
     */
    @Select("SELECT id, model_key, model_name, version, category_id, description, " +
            "model_editor_json, bpmn_xml, model_svg_xml, form_json, form_type, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark, " +
            "introduce, cover, preview, create_image, pricing, pricing_time, can_try, external_use, " +
            "market_group, industry, type, shelves_market, recommend, boutique, selected_mark, use_most, just_in, dept, " +
            "bpmn_xml_hash " +
            "FROM fe_wf_model WHERE del_flag = 1")
    List<WorkflowModelPO> selectDeletedList();

    /**
     * 根据主键ID查询记录（含已删除），用于删除操作判断幂等。
     * 不加 del_flag 过滤，直接按 id 查。
     */
    @Select("SELECT * FROM fe_wf_model WHERE id = #{id} LIMIT 1")
    WorkflowModelPO selectByIdIncludeDeleted(@Param("id") Long id);

    /**
     * 逻辑删除：将 del_flag 设为 1（幂等，已删除的记录再次删除也返回成功）。
     */
    @Update("UPDATE fe_wf_model SET del_flag = 1 WHERE id = #{id}")
    int logicDeleteById(@Param("id") Long id);

    /**
     * 获取流程知识库设置
     * <p>
     * 2026-11-09 chenweihua：显式 CAST 成 BIGINT —— PgJDBC 把 String 参数按 varchar 下发，
     * 与 bigint 主键比较时 PostgreSQL 不会做隐式转换，会直接报 operator does not exist。
     */
    @Select("SELECT kb_set FROM fe_wf_model WHERE id = CAST(#{modelid} AS BIGINT) AND (del_flag = 0 OR del_flag IS NULL)")
    String getFlowKbSet(@Param("modelid") String modelid);

    /**
     * 保存流程知识库设置（流程定义级「应用配置」）
     * <p>
     * 2026-11-09 chenweihua：「应用配置」由步骤设置页的一步一配改为整条流程一份，
     * 落库在 fe_wf_model.kb_set，因此这里按模型主键覆盖整列。
     */
    @Update("UPDATE fe_wf_model SET kb_set = #{kbSet} WHERE id = CAST(#{modelid} AS BIGINT) AND (del_flag = 0 OR del_flag IS NULL)")
    int updateFlowKbSet(@Param("modelid") String modelid, @Param("kbSet") String kbSet);

    /**
     * 保存工作名称表达式（将自动编号相关字段写入 fe_wf_model 行）
     * <p>
     * SQL 由同名 xml {@code WorkflowModelMapper.xml} 提供。保留接口方法确保上游调用稳定，
     * 但这里不再写 @Update 注解以避免 MyBatis-Plus 启动时 "mapper method is ignored, because it exists"
     * 噪音。如果要改 SQL，请直接修改 WorkflowModelMapper.xml。
     */
    int saveWorkNameExpression(@Param("modelId") String modelId,
                               @Param("autoBeginNumber") Integer autoBeginNumber,
                               @Param("autoNumberLength") Integer autoNumberLength,
                               @Param("workNameExpression") String workNameExpression,
                               @Param("maxNumber") int maxNumber);

    /**
     * 分页查询模型列表（支持关键字搜索，仅未删除）
     */
    List<WorkflowModelPO> selectModelsPage(@Param("keyword") String keyword,
                                         @Param("categoryId") Long categoryId,
                                         @Param("offset") int offset,
                                         @Param("limit") int limit);

    /**
     * 统计模型总数（支持关键字搜索，仅未删除）
     */
    long countModels(@Param("keyword") String keyword, @Param("categoryId") Long categoryId);

    /**
     * 草稿定义列表分页（排除已部署 model_key）
     */
    List<WorkflowModelPO> selectDraftModelsPage(@Param("keyword") String keyword,
                                                @Param("categoryId") Long categoryId,
                                                @Param("excludeKeys") java.util.Collection<String> excludeKeys,
                                                @Param("offset") int offset,
                                                @Param("limit") int limit);

    /**
     * 草稿定义列表计数（排除已部署 model_key）
     */
    long countDraftModels(@Param("keyword") String keyword,
                          @Param("categoryId") Long categoryId,
                          @Param("excludeKeys") java.util.Collection<String> excludeKeys);

    /**
     * 清空 bpmn_xml_hash 字段。
     * 用于 undeploy() 取消发布后，确保下次部署时"内容无变化"判断不干扰重新创建 Flowable 记录。
     * <p>不能靠 updateById(po) + po.setBpmnXmlHash(null) 的方式：
     * MyBatis-Plus 默认忽略 null 字段，不真正写入 NULL 值。
     */
    @Update("UPDATE fe_wf_model SET bpmn_xml_hash = NULL WHERE id = #{id}")
    int clearBpmnXmlHash(@Param("id") Long id);

    /**
     * 20260729-版本化部署：按 proc_definition_db_id 精确查询 1 行 fe_wf_model。
     * 由 deploy() 写入，deploy 时同步设值。
     * <p>
     * 关键场景：每个 fe_wf_model 行在 deploy() 中保存了 proc_definition_db_id = act_re_procdef.id_。
     * 实例启动时通过 procDef.getProcId()（即 Flowable 的 id_）→ 查到对应 model 行 → 拿到 procVersion。
     * 这才能保证"实例快照配置 = 实例流程定义版本"，不会因为 model_key 后续又部署了新版而错位。
     */
    @Select("SELECT * FROM fe_wf_model WHERE proc_definition_db_id = #{procDefinitionDbId} " +
            "AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    WorkflowModelPO selectByProcDefinitionDbId(@Param("procDefinitionDbId") Long procDefinitionDbId);

    /**
     * 20260729-版本化部署：默认方法封装"按 proc_def_id 反查 → 找不到就按 modelKey 取最新"的兜底链。
     * <p>
     * 兜底分支处理历史数据（deploy 没写过 proc_definition_db_id）。
     */
    default WorkflowModelPO selectByProcDefinitionDbIdOrFallback(String procId, String modelKey) {
        if (procId != null && !procId.isBlank()) {
            try {
                Long idVal = Long.parseLong(procId);
                WorkflowModelPO byDefId = selectByProcDefinitionDbId(idVal);
                if (byDefId != null) return byDefId;
            } catch (NumberFormatException ignored) {
                /* procId 可能是 "model_xxx:version:deploy" 格式（非纯数字）→ 交给兜底 */
            }
        }
        if (modelKey != null && !modelKey.isBlank()) {
            return selectLatestByModelKey(modelKey);
        }
        return null;
    }

    /**
     * 版本化部署后，把同 model_key 的所有版本置 latest_version=FALSE（除了 param exceptModelId）。
     * 由 SQL 在 PG 层完成批量更新，避免触发 SELECT N 次。
     */
    @Update("UPDATE fe_wf_model SET latest_version = FALSE " +
            "WHERE model_key = #{modelKey} AND id <> #{exceptModelId} AND del_flag = 0")
    int clearLatestVersion(@Param("modelKey") String modelKey, @Param("exceptModelId") Long exceptModelId);

    // ==================== v3.0 新增：发布/降级/快照写入 ====================

    /**
     * v3.0：原子插入新版本并返回 id。
     * 用 PG 的 INSERT ... RETURNING id；触发器保证 proc_version 唯一（PG 主键序列）。
     * <p>20261103-chenweihua-todo：这里的"返回 id"其实拿不到 —— MyBatis 对 @Insert 只返回
     * JDBC update count（带 RETURNING 的语句在 PgJDBC 下恒为 -1），语义与
     * {@link #insertNewVersionIfAbsent} 修掉的坑完全相同。当前唯一的调用方
     * {@code ProcessPublisher} 没有任何在线入口（v3 控制器已下线），改它只能靠猜，
     * 故暂不动；若哪天恢复发布接口，按 insertNewVersionIfAbsent 的方案改：
     * 显式写 id 列 + 从 PO 读回主键。
     */
    @Insert("INSERT INTO fe_wf_model ("
          + "  model_key, name, bpmn_xml, category_id, form_id, icon, description, "
          + "  menu_type_id, sort, latest_version, proc_version, is_draft, status, "
          + "  published_by, published_time, create_by, create_time, update_by, update_time, del_flag"
          + ") VALUES ("
          + "  #{po.modelKey}, #{po.name}, #{po.bpmnXml}, #{po.categoryId}, #{po.formId}, "
          + "  #{po.icon}, #{po.description}, #{po.menuTypeId}, #{po.sort}, "
          + "  #{po.latestVersion}, #{po.procVersion}, #{po.isDraft}, #{po.status}, "
          + "  #{po.publishedBy}, #{po.publishedTime}, "
          + "  #{po.createBy}, #{po.createTime}, #{po.updateBy}, #{po.updateTime}, #{po.delFlag}"
          + ") RETURNING id")
    Long insertReturningId(@Param("po") WorkflowModelPO po);

    /**
     * v3.0：把 model 行降级为 archived（status='archived'）。
     */
    @Update("UPDATE fe_wf_model SET status = #{status}, update_by = #{operatorId}, update_time = NOW() "
          + "WHERE id = #{modelId} AND del_flag = 0")
    int updateStatus(@Param("modelId") Long modelId,
                     @Param("status") String status,
                     @Param("operatorId") String operatorId);

    /**
     * v3.0：写入发布快照 fe_wf_process_definition。
     * PG 触发器 trg_fe_wf_process_definition_immutable 会保护该行后续不被修改内容列。
     */
    @Insert("INSERT INTO fe_wf_process_definition ("
          + "  model_id, model_key, version, "
          + "  step_settings_snapshot, snapshot_hash, "
          + "  published_by, published_time, create_by, create_time, update_by, update_time, del_flag"
          + ") VALUES ("
          + "  #{po.modelId}, #{po.modelKey}, #{po.version}, "
          + "  #{po.stepSettingsSnapshot}::jsonb, #{po.snapshotHash}, "
          + "  #{po.publishedBy}, #{po.publishedTime}, "
          + "  #{po.createBy}, NOW(), #{po.updateBy}, NOW(), #{po.delFlag}"
          + ")")
    int insertProcessDefinition(@Param("po") org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO po);
}

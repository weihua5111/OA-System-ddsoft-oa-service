package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * legacy 步骤配置 Mapper —— 对应 {@code fe_wf_step_setting_legacy}（2026-07-07 按 Tab 分列重构后的物理表）。
 *
 * <p>本 Mapper 是整改方案的事实数据源：
 * <ul>
 *   <li>v3 表 ({@code fe_wf_step_setting_v3}) 0 行，写读均走本表</li>
 *   <li>前端 4 个 step-setting 端点（get / batch-get / save / last-updated）全部对应到本表的查询</li>
 *   <li>写操作见 PR #2，本类一并提供</li>
 *   <li>本表含 {@code proc_version} 列；unique key = (model_id, proc_version, step_id)</li>
 * </ul>
 *
 * <p><strong>重要修复（2026-08-05 复盘 PR #5）</strong>：
 * 原 mapper 假设表名为 {@code fe_wf_step_setting}，但生产 DB 实际表名是 {@code fe_wf_step_setting_legacy}，
 * 且 unique key 为 (model_id, proc_version, step_id) 三元组。本类已全部修正。
 *
 * <p>索引利用：
 * <ul>
 *   <li>{@link #selectByModelVersionAndStepId} 命中 {@code uk_step_setting_model_ver_step} 唯一索引</li>
 *   <li>{@link #listActiveStepIds} 命中 {@code idx_step_setting_model_id}</li>
 *   <li>{@link #maxUpdateTimeByModelId} 用 {@code MAX(update_time)}，配合 {@code idx_step_setting_model_id}</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Mapper
public interface StepSettingLegacyMapper extends BaseMapper<StepSettingPO> {

    /**
     * 按主键 (model_id, proc_version, step_id) 查询唯一未删除行。
     * <p>命中 {@code uk_step_setting_model_ver_step} 唯一索引。
     */
    @Select("SELECT * FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND proc_version = #{procVersion} AND step_id = #{stepId} AND del_flag = 0 "
          + "LIMIT 1")
    StepSettingPO selectByModelVersionAndStepId(@Param("modelId") String modelId,
                                                @Param("procVersion") Integer procVersion,
                                                @Param("stepId") String stepId);

    /**
     * 按 (model_id, step_id) 取该 step 任意未删除版本中最新 version（用于兼容 proc_id 缺失的旧数据 / proc_version 维度缺失场景）。
     */
    @Select("SELECT * FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND step_id = #{stepId} AND del_flag = 0 "
          + "ORDER BY proc_version DESC, version DESC LIMIT 1")
    StepSettingPO selectLatestByModelIdAndStepId(@Param("modelId") String modelId,
                                                @Param("stepId") String stepId);

    /**
     * 按 model_id 批量取某 proc_version 下所有 step 配置（一次 SQL，避免 N+1）。
     */
    @Select("SELECT * FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND proc_version = #{procVersion} AND del_flag = 0 "
          + "ORDER BY step_id")
    List<StepSettingPO> selectByModelIdAndVersion(@Param("modelId") String modelId,
                                                  @Param("procVersion") Integer procVersion);

    /**
     * 按 (model_id, proc_version) 批量取所有 step 配置，配合 stepIds IN 过滤（PR #1 batch-get）。
     */
    @Select("<script>"
          + "SELECT * FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND proc_version = #{procVersion} AND del_flag = 0 "
          + "<if test='stepIds != null and stepIds.size() > 0'>"
          + "  AND step_id IN "
          + "  <foreach collection='stepIds' item='sid' open='(' separator=',' close=')'>"
          + "    #{sid}"
          + "  </foreach>"
          + "</if>"
          + "ORDER BY step_id"
          + "</script>")
    List<StepSettingPO> selectByModelVersionAndStepIds(@Param("modelId") String modelId,
                                                       @Param("procVersion") Integer procVersion,
                                                       @Param("stepIds") List<String> stepIds);

    /**
     * 列出某 model 下所有未删除 step 的 stepId（去重），按 proc_version 取最大版本。
     * 用于：批量加载前做 diff 计算，前端展示"未配置的 step"清单。
     */
    @Select("SELECT DISTINCT step_id FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND proc_version = "
          + "  (SELECT MAX(proc_version) FROM fe_wf_step_setting_legacy "
          + "   WHERE model_id = #{modelId} AND del_flag = 0) "
          + "AND del_flag = 0 "
          + "ORDER BY step_id")
    List<String> listActiveStepIds(@Param("modelId") String modelId);

    /**
     * 20261016-chenweihua：按版本列 stepId。
     *
     * <p>{@link #listActiveStepIds} 用 {@code MAX(proc_version)} 聚合，返回的是全版本并集。
     * 编辑器打开某个具体版本时必须走本方法，否则会把别的版本才有的步骤算作"本版本已配置"，
     * 保存时据此生成载荷 → 把别的版本的配置写进当前版本。</p>
     *
     * <p>命中索引 {@code idx_step_setting_model_ver (model_id, proc_version)}。</p>
     */
    @Select("SELECT DISTINCT step_id FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND proc_version = #{procVersion} AND del_flag = 0 "
          + "ORDER BY step_id")
    List<String> listActiveStepIdsByVersion(@Param("modelId") String modelId,
                                            @Param("procVersion") Integer procVersion);

    /**
     * 列出某 model + proc_version 下所有 step（PR #5：publish 路径用，替代 v3.selectAllByModelIdAndVersion）。
     */
    @Select("SELECT * FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND proc_version = #{procVersion} AND del_flag = 0 "
          + "ORDER BY step_id")
    List<StepSettingPO> listByModelVersion(@Param("modelId") String modelId,
                                          @Param("procVersion") Integer procVersion);

    /**
     * 跨 step 取 model 维度的最近更新时间（用于轮询变更检测，按最新版本算）。
     * <p>空集（model 无任何配置）→ 返回 null，前端按 0 处理。
     */
    @Select("SELECT MAX(update_time) FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND del_flag = 0")
    LocalDateTime maxUpdateTimeByModelId(@Param("modelId") String modelId);

    /**
     * 【20260806-Bug-#2 修复】按 (modelId, procVersion) 取该版本最近更新时间。
     * <p>原 {@link #maxUpdateTimeByModelId} 跨版本聚合，v1 编辑会让 v8 的 latest 时间戳变化 →
     * SSE 推送错乱（订阅者以为是 v8 变了）。现在按版本精确隔离。
     * <p>命中索引 {@code idx_step_setting_model_ver (model_id, proc_version)}。
     */
    @Select("SELECT MAX(update_time) FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND proc_version = #{procVersion} AND del_flag = 0")
    LocalDateTime maxUpdateTimeByModelAndVersion(@Param("modelId") String modelId,
                                                 @Param("procVersion") Integer procVersion);

    /**
     * 取某 model 最大的 proc_version（无任何配置 → null）。
     * <p>替代 MyBatis-Plus selectObjs 方式：用显式 @Select 避免类型映射问题。
     */
    @Select("SELECT MAX(proc_version) FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND del_flag = 0")
    Integer maxProcVersionByModelId(@Param("modelId") String modelId);

    /**
     * 20261105-chenweihua：解析承载指定版本的模型行 ID。
     *
     * <p>步骤配置唯一键是 (model_id, proc_version, step_id)，而 fe_wf_model 每个已部署版本
     * 是独立一行、各有雪花 ID。编辑器 URL 只带最新版本的 definitionId，版本下拉切换时只改
     * procVersion，两者组合会指向一个根本不存在的物理行（如 V9 的 ID + V8 的版本号）。
     * 这里按传入 ID 反查 modelKey，再取该 modelKey 下同版本号的模型行，供仓储层统一归一。
     */
    @Select("SELECT m2.id FROM fe_wf_model m1 "
          + "JOIN fe_wf_model m2 ON m2.model_key = m1.model_key "
          + "  AND m2.proc_version = #{procVersion} AND m2.is_draft = FALSE "
          + "  AND (m2.del_flag = 0 OR m2.del_flag IS NULL) "
          + "WHERE m1.id = #{modelId} LIMIT 1")
    Long selectVersionModelId(@Param("modelId") Long modelId,
                              @Param("procVersion") Integer procVersion);

    /**
     * 20261105-chenweihua：模型行已被合并/删除的历史版本，只能从步骤配置表反查真实归属。
     *
     * <p>V1/V2 在 fe_wf_model 里没有对应行，但配置挂在同 modelKey 的 V8 模型行下；
     * 优先返回与传入 ID 一致的那一行，避免把已有配置搬去别的模型 ID。
     */
    @Select("SELECT s.model_id FROM fe_wf_step_setting_legacy s "
          + "JOIN fe_wf_model m1 ON m1.id = #{modelId} "
          + "JOIN fe_wf_model m2 ON CAST(m2.id AS varchar) = s.model_id AND m2.model_key = m1.model_key "
          + "WHERE s.proc_version = #{procVersion} AND s.del_flag = 0 "
          + "ORDER BY CASE WHEN s.model_id = CAST(#{modelId} AS varchar) THEN 0 ELSE 1 END, s.model_id "
          + "LIMIT 1")
    String selectVersionModelIdFromSettings(@Param("modelId") Long modelId,
                                            @Param("procVersion") Integer procVersion);

    /**
     * 插入草稿（PR #2）。
     * <p>用 {@code ON CONFLICT DO NOTHING} 兜底：若 (model_id, proc_version, step_id) 唯一索引上的活跃行已存在则跳过，
     * 避免前端并发保存时主键冲突导致 500。已存在场景由 Service 层转入"更新"分支。
     * <p>注意：本方法不做 etag 校验（写入路径），由 Service 层在调用本方法前完成。
     */
    @Insert("INSERT INTO fe_wf_step_setting_legacy "
          + "  (model_id, proc_id, version, proc_version, del_flag, create_by, create_time, update_by, update_time, "
          + "   step_id, default_form, default_version, first_step, "
          + "   evaluate_name, feedback_copywriting, notice_time, "
          + "   opinion_name, opinion_tip, opinion_style, "
          + "   show_quick, show_agree, show_evaluate, show_feedback_time, enable_notice, "
          + "   show_custom_label, show_process_step_chart, show_public_att, show_opinion_edit, "
          + "   backup_opinion_abled, show_related_data, show_autograph_photo, show_start_time, "
          + "   show_consume_time, show_edit_del_option, opinion_position, user_select_in_detail, "
          + "   required_option, required_opinion, agree_required, disagree_required, menu_type_id, "
          + "   pc_step_position, pc_step_style, "
          + "   step_show, step_att_show, opinion_show, "
          + "   show_step_list, show_att_step_list, show_opinion_step_list, "
          + "   limit_time, limit_time_cal_mode, reminder_time, reminder_number, reminder_interval, "
          + "   next_step_user, all_step_user, flow_sponsor, assign_step_user, assign_user, "
          + "   assign_step_user_model, assign_user_list, week_day_exclude, "
          + "   auto_user_list, timeout_feedback_user_list, notice_expression, timeout_notice_expression, "
          + "   efficiency_config, public_att_authority, "
          + "   icon_type, icon_imgurl, icon_imgurl2, icon_imgurl3, "
          + "   button_config, user_config, form_config, automation_config, attach_config, "
          + "   collaboration_config, storage_config, data_operation_config, "
          + "   ledger_config, operation_config, kanban_config, splicing_config, start_event_config) "
          + "VALUES "
          + "  (#{po.modelId}, #{po.procId}, #{po.version}, #{po.procVersion}, #{po.delFlag}, "
          + "   #{po.createBy}, #{po.createTime}, #{po.updateBy}, #{po.updateTime}, "
          + "   #{po.stepId}, #{po.defaultForm}, #{po.defaultVersion}, #{po.firstStep}, "
          + "   #{po.evaluateName}, #{po.feedbackCopywriting}, #{po.noticeTime}, "
          + "   #{po.opinionName}, #{po.opinionTip}, #{po.opinionStyle}, "
          + "   #{po.showQuick}, #{po.showAgree}, #{po.showEvaluate}, #{po.showFeedbackTime}, #{po.enableNotice}, "
          + "   #{po.showCustomLabel}, #{po.showProcessStepChart}, #{po.showPublicAtt}, #{po.showOpinionEdit}, "
          + "   #{po.backupOpinionAbled}, #{po.showRelatedData}, #{po.showAutographPhoto}, #{po.showStartTime}, "
          + "   #{po.showConsumeTime}, #{po.showEditDelOption}, #{po.opinionPosition}, #{po.userSelectInDetail}, "
          + "   #{po.requiredOption}, #{po.requiredOpinion}, #{po.agreeRequired}, #{po.disagreeRequired}, #{po.menuTypeId}, "
          + "   #{po.pcStepPosition}, #{po.pcStepStyle}, "
          + "   #{po.stepShow}, #{po.stepAttShow}, #{po.opinionShow}, "
          + "   #{po.showStepList}, #{po.showAttStepList}, #{po.showOpinionStepList}, "
          + "   #{po.limitTime}, #{po.limitTimeCalMode}, #{po.reminderTime}, #{po.reminderNumber}, #{po.reminderInterval}, "
          + "   #{po.nextStepUser}, #{po.allStepUser}, #{po.flowSponsor}, #{po.assignStepUser}, #{po.assignUser}, "
          + "   #{po.assignStepUserModel}, #{po.assignUserList}, #{po.weekDayExclude}, "
          + "   #{po.autoUserList}, #{po.timeoutFeedbackUserList}, #{po.noticeExpression}, #{po.timeoutNoticeExpression}, "
          + "   #{po.efficiencyConfig}, #{po.publicAttAuthority}, "
          + "   #{po.iconType}, #{po.iconImgurl}, #{po.iconImgurl2}, #{po.iconImgurl3}, "
          + "   #{po.buttonConfig}, #{po.userConfig}, #{po.formConfig}, #{po.automationConfig}, #{po.attachConfig}, "
          + "   #{po.collaborationConfig}, #{po.storageConfig}, #{po.dataOperationConfig}, "
          + "   #{po.ledgerConfig}, #{po.operationConfig}, #{po.kanbanConfig}, #{po.splicingConfig}, #{po.startEventConfig}) "
          + "ON CONFLICT ON CONSTRAINT uk_step_setting_model_ver_step DO NOTHING")
    int insertDraft(@Param("po") StepSettingPO po);

    /**
     * 【20260806-P1-fix #W2】批量 upsert：一次 SQL 把 N 条 step_setting 写入。
     * <p>使用 PG 原生 ON CONFLICT (...) DO UPDATE 一次性合并"插入+冲突转更新"语义，
     * 比 for-loop 逐条执行快 1-2 个数量级（100 步保存约 50ms vs 500ms）。
     * <p>语义：与 insertDraft 一致，但 conflicts 时也更新（覆盖），保证前端最后保存的版本是最终值。
     *
     * @param pos 待写入的 PO 列表（>=1 条）
     * @return 影响行数（含 ON CONFLICT DO UPDATE 触发的更新）
     */
    @Insert("<script>"
          + "INSERT INTO fe_wf_step_setting_legacy "
          + "  (model_id, proc_id, version, proc_version, del_flag, create_by, create_time, update_by, update_time, "
          + "   step_id, default_form, default_version, first_step, "
          + "   evaluate_name, feedback_copywriting, notice_time, "
          + "   opinion_name, opinion_tip, opinion_style, "
          + "   show_quick, show_agree, show_evaluate, show_feedback_time, enable_notice, "
          + "   show_custom_label, show_process_step_chart, show_public_att, show_opinion_edit, "
          + "   backup_opinion_abled, show_related_data, show_autograph_photo, show_start_time, "
          + "   show_consume_time, show_edit_del_option, opinion_position, user_select_in_detail, "
          + "   required_option, required_opinion, agree_required, disagree_required, menu_type_id, "
          + "   pc_step_position, pc_step_style, "
          + "   step_show, step_att_show, opinion_show, "
          + "   show_step_list, show_att_step_list, show_opinion_step_list, "
          + "   limit_time, limit_time_cal_mode, reminder_time, reminder_number, reminder_interval, "
          + "   next_step_user, all_step_user, flow_sponsor, assign_step_user, assign_user, "
          + "   assign_step_user_model, assign_user_list, week_day_exclude, "
          + "   auto_user_list, timeout_feedback_user_list, notice_expression, timeout_notice_expression, "
          + "   efficiency_config, public_att_authority, "
          + "   icon_type, icon_imgurl, icon_imgurl2, icon_imgurl3, "
          + "   button_config, user_config, form_config, automation_config, attach_config, "
          + "   collaboration_config, storage_config, data_operation_config, "
          + "   ledger_config, operation_config, kanban_config, splicing_config, start_event_config) "
          + "VALUES "
          + "<foreach collection='pos' item='po' separator=','>"
          + "  (#{po.modelId}, #{po.procId}, #{po.version}, #{po.procVersion}, #{po.delFlag}, "
          + "   #{po.createBy}, #{po.createTime}, #{po.updateBy}, #{po.updateTime}, "
          + "   #{po.stepId}, #{po.defaultForm}, #{po.defaultVersion}, #{po.firstStep}, "
          + "   #{po.evaluateName}, #{po.feedbackCopywriting}, #{po.noticeTime}, "
          + "   #{po.opinionName}, #{po.opinionTip}, #{po.opinionStyle}, "
          + "   #{po.showQuick}, #{po.showAgree}, #{po.showEvaluate}, #{po.showFeedbackTime}, #{po.enableNotice}, "
          + "   #{po.showCustomLabel}, #{po.showProcessStepChart}, #{po.showPublicAtt}, #{po.showOpinionEdit}, "
          + "   #{po.backupOpinionAbled}, #{po.showRelatedData}, #{po.showAutographPhoto}, #{po.showStartTime}, "
          + "   #{po.showConsumeTime}, #{po.showEditDelOption}, #{po.opinionPosition}, #{po.userSelectInDetail}, "
          + "   #{po.requiredOption}, #{po.requiredOpinion}, #{po.agreeRequired}, #{po.disagreeRequired}, #{po.menuTypeId}, "
          + "   #{po.pcStepPosition}, #{po.pcStepStyle}, "
          + "   #{po.stepShow}, #{po.stepAttShow}, #{po.opinionShow}, "
          + "   #{po.showStepList}, #{po.showAttStepList}, #{po.showOpinionStepList}, "
          + "   #{po.limitTime}, #{po.limitTimeCalMode}, #{po.reminderTime}, #{po.reminderNumber}, #{po.reminderInterval}, "
          + "   #{po.nextStepUser}, #{po.allStepUser}, #{po.flowSponsor}, #{po.assignStepUser}, #{po.assignUser}, "
          + "   #{po.assignStepUserModel}, #{po.assignUserList}, #{po.weekDayExclude}, "
          + "   #{po.autoUserList}, #{po.timeoutFeedbackUserList}, #{po.noticeExpression}, #{po.timeoutNoticeExpression}, "
          + "   #{po.efficiencyConfig}, #{po.publicAttAuthority}, "
          + "   #{po.iconType}, #{po.iconImgurl}, #{po.iconImgurl2}, #{po.iconImgurl3}, "
          + "   #{po.buttonConfig}, #{po.userConfig}, #{po.formConfig}, #{po.automationConfig}, #{po.attachConfig}, "
          + "   #{po.collaborationConfig}, #{po.storageConfig}, #{po.dataOperationConfig}, "
          + "   #{po.ledgerConfig}, #{po.operationConfig}, #{po.kanbanConfig}, #{po.splicingConfig}, #{po.startEventConfig}) "
          + "</foreach>"
          + " ON CONFLICT ON CONSTRAINT uk_step_setting_model_ver_step DO UPDATE SET "
          + "   update_by = EXCLUDED.update_by, "
          + "   update_time = EXCLUDED.update_time, "
          + "   evaluate_name = EXCLUDED.evaluate_name, "
          + "   feedback_copywriting = EXCLUDED.feedback_copywriting, "
          + "   notice_time = EXCLUDED.notice_time, "
          + "   opinion_name = EXCLUDED.opinion_name, "
          + "   opinion_tip = EXCLUDED.opinion_tip, "
          + "   opinion_style = EXCLUDED.opinion_style, "
          + "   default_form = EXCLUDED.default_form, "
          + "   default_version = EXCLUDED.default_version, "
          + "   first_step = EXCLUDED.first_step, "
          + "   show_quick = EXCLUDED.show_quick, "
          + "   show_agree = EXCLUDED.show_agree, "
          + "   show_evaluate = EXCLUDED.show_evaluate, "
          + "   show_feedback_time = EXCLUDED.show_feedback_time, "
          + "   enable_notice = EXCLUDED.enable_notice, "
          + "   show_custom_label = EXCLUDED.show_custom_label, "
          + "   show_process_step_chart = EXCLUDED.show_process_step_chart, "
          + "   show_public_att = EXCLUDED.show_public_att, "
          + "   show_opinion_edit = EXCLUDED.show_opinion_edit, "
          + "   backup_opinion_abled = EXCLUDED.backup_opinion_abled, "
          + "   show_related_data = EXCLUDED.show_related_data, "
          + "   show_autograph_photo = EXCLUDED.show_autograph_photo, "
          + "   show_start_time = EXCLUDED.show_start_time, "
          + "   show_consume_time = EXCLUDED.show_consume_time, "
          + "   show_edit_del_option = EXCLUDED.show_edit_del_option, "
          + "   opinion_position = EXCLUDED.opinion_position, "
          + "   user_select_in_detail = EXCLUDED.user_select_in_detail, "
          + "   required_option = EXCLUDED.required_option, "
          + "   required_opinion = EXCLUDED.required_opinion, "
          + "   agree_required = EXCLUDED.agree_required, "
          + "   disagree_required = EXCLUDED.disagree_required, "
          + "   menu_type_id = EXCLUDED.menu_type_id, "
          + "   pc_step_position = EXCLUDED.pc_step_position, "
          + "   pc_step_style = EXCLUDED.pc_step_style, "
          + "   step_show = EXCLUDED.step_show, "
          + "   step_att_show = EXCLUDED.step_att_show, "
          + "   opinion_show = EXCLUDED.opinion_show, "
          + "   show_step_list = EXCLUDED.show_step_list, "
          + "   show_att_step_list = EXCLUDED.show_att_step_list, "
          + "   show_opinion_step_list = EXCLUDED.show_opinion_step_list, "
          + "   limit_time = EXCLUDED.limit_time, "
          + "   limit_time_cal_mode = EXCLUDED.limit_time_cal_mode, "
          + "   reminder_time = EXCLUDED.reminder_time, "
          + "   reminder_number = EXCLUDED.reminder_number, "
          + "   reminder_interval = EXCLUDED.reminder_interval, "
          + "   next_step_user = EXCLUDED.next_step_user, "
          + "   all_step_user = EXCLUDED.all_step_user, "
          + "   flow_sponsor = EXCLUDED.flow_sponsor, "
          + "   assign_step_user = EXCLUDED.assign_step_user, "
          + "   assign_user = EXCLUDED.assign_user, "
          + "   assign_step_user_model = EXCLUDED.assign_step_user_model, "
          + "   assign_user_list = EXCLUDED.assign_user_list, "
          + "   week_day_exclude = EXCLUDED.week_day_exclude, "
          + "   auto_user_list = EXCLUDED.auto_user_list, "
          + "   timeout_feedback_user_list = EXCLUDED.timeout_feedback_user_list, "
          + "   notice_expression = EXCLUDED.notice_expression, "
          + "   timeout_notice_expression = EXCLUDED.timeout_notice_expression, "
          + "   efficiency_config = EXCLUDED.efficiency_config, "
          + "   public_att_authority = EXCLUDED.public_att_authority, "
          + "   icon_type = EXCLUDED.icon_type, "
          + "   icon_imgurl = EXCLUDED.icon_imgurl, "
          + "   icon_imgurl2 = EXCLUDED.icon_imgurl2, "
          + "   icon_imgurl3 = EXCLUDED.icon_imgurl3, "
          + "   button_config = EXCLUDED.button_config, "
          + "   user_config = EXCLUDED.user_config, "
          + "   form_config = EXCLUDED.form_config, "
          + "   automation_config = EXCLUDED.automation_config, "
          + "   attach_config = EXCLUDED.attach_config, "
          + "   collaboration_config = EXCLUDED.collaboration_config, "
          + "   storage_config = EXCLUDED.storage_config, "
          + "   data_operation_config = EXCLUDED.data_operation_config, "
          + "   ledger_config = EXCLUDED.ledger_config, "
          + "   operation_config = EXCLUDED.operation_config, "
          + "   kanban_config = EXCLUDED.kanban_config, "
          + "   splicing_config = EXCLUDED.splicing_config, "
          + "   start_event_config = EXCLUDED.start_event_config"
          + "</script>")
    int batchUpsert(@Param("pos") List<StepSettingPO> pos);

    /**
     * 按主键全量更新（PR #2）。
     * <p>Service 层在调用前必须完成 etag 校验、版本冻结校验；本方法只负责"已经校验通过后的覆盖"。
     * <p>本方法使用"白名单列更新"策略：只更新前端传入的字段（payload 涉及的 14 Tab 业务列），
     * model_id / step_id / proc_version / version / del_flag / create_* 等"主键/审计"列保留原值。
     * 避免 PR #1~#4 期间 BUG：全列覆盖会清掉 form_config / button_config 等历史值。
     *
     * <p><strong>【2026-10-16 P0 修复】WHERE 必须钉住版本三元组</strong><br>
     * 原谓词只有 {@code WHERE id = #{po.id} AND del_flag = 0}，而 id 直接取自请求体。
     * 配合 SET 里的 {@code proc_version = COALESCE(#{po.procVersion}, proc_version)}，
     * 一个携带"别的版本的陈旧 id"的请求会把那行的 proc_version 改写成自己的版本 ——
     * 业务表现为 V1 的配置被搬到 V8（或撞唯一约束 23505），版本隔离在写路径上完全失效。
     * 现改为 {@code id + model_id + proc_version + step_id + del_flag} 四维定位：
     * 凡是 id 指向的行不属于请求声明的 (model_id, proc_version, step_id)，
     * 一行都不匹配，影响 0 行由 Service 层判为 STEP_SETTING_NOT_FOUND —— 失败即拒绝，绝不改写。
     * <p>因此调用方（StepSettingCommandApplicationService#updateOne）必须保证
     * model_id / proc_version / step_id 三者都已落到 PO 上，否则谓词永不命中。
     *
     * <p><strong>version / proc_version 已从 SET 中移除</strong>：版本既已钉进 WHERE，
     * 这两列在合法保存路径上恒为"写入同值"的空操作；而保留它们可写，等于把
     * "行搬运"这个缺陷原样留在 SQL 里。version 为历史遗留列，仅 insertDraft 写入。
     */
    @Update("UPDATE fe_wf_step_setting_legacy SET "
          + "  proc_id = COALESCE(#{po.procId}, proc_id), "
          + "  update_by = #{po.updateBy}, "
          + "  update_time = #{po.updateTime}, "
          + "  default_form = COALESCE(#{po.defaultForm}, default_form), "
          + "  default_version = COALESCE(#{po.defaultVersion}, default_version), "
          + "  first_step = COALESCE(#{po.firstStep}, first_step), "
          + "  evaluate_name = COALESCE(#{po.evaluateName}, evaluate_name), "
          + "  feedback_copywriting = COALESCE(#{po.feedbackCopywriting}, feedback_copywriting), "
          + "  notice_time = COALESCE(#{po.noticeTime}, notice_time), "
          + "  opinion_name = COALESCE(#{po.opinionName}, opinion_name), "
          + "  opinion_tip = COALESCE(#{po.opinionTip}, opinion_tip), "
          + "  opinion_style = COALESCE(#{po.opinionStyle}, opinion_style), "
          + "  show_quick = COALESCE(#{po.showQuick}, show_quick), "
          + "  show_agree = COALESCE(#{po.showAgree}, show_agree), "
          + "  show_evaluate = COALESCE(#{po.showEvaluate}, show_evaluate), "
          + "  show_feedback_time = COALESCE(#{po.showFeedbackTime}, show_feedback_time), "
          + "  enable_notice = COALESCE(#{po.enableNotice}, enable_notice), "
          + "  show_custom_label = COALESCE(#{po.showCustomLabel}, show_custom_label), "
          + "  show_process_step_chart = COALESCE(#{po.showProcessStepChart}, show_process_step_chart), "
          + "  show_public_att = COALESCE(#{po.showPublicAtt}, show_public_att), "
          + "  show_opinion_edit = COALESCE(#{po.showOpinionEdit}, show_opinion_edit), "
          + "  backup_opinion_abled = COALESCE(#{po.backupOpinionAbled}, backup_opinion_abled), "
          + "  show_related_data = COALESCE(#{po.showRelatedData}, show_related_data), "
          + "  show_autograph_photo = COALESCE(#{po.showAutographPhoto}, show_autograph_photo), "
          + "  show_start_time = COALESCE(#{po.showStartTime}, show_start_time), "
          + "  show_consume_time = COALESCE(#{po.showConsumeTime}, show_consume_time), "
          + "  show_edit_del_option = COALESCE(#{po.showEditDelOption}, show_edit_del_option), "
          + "  opinion_position = COALESCE(#{po.opinionPosition}, opinion_position), "
          + "  user_select_in_detail = COALESCE(#{po.userSelectInDetail}, user_select_in_detail), "
          + "  required_option = COALESCE(#{po.requiredOption}, required_option), "
          + "  required_opinion = COALESCE(#{po.requiredOpinion}, required_opinion), "
          + "  agree_required = COALESCE(#{po.agreeRequired}, agree_required), "
          + "  disagree_required = COALESCE(#{po.disagreeRequired}, disagree_required), "
          + "  menu_type_id = COALESCE(#{po.menuTypeId}, menu_type_id), "
          + "  pc_step_position = COALESCE(#{po.pcStepPosition}, pc_step_position), "
          + "  pc_step_style = COALESCE(#{po.pcStepStyle}, pc_step_style), "
          + "  step_show = COALESCE(#{po.stepShow}, step_show), "
          + "  step_att_show = COALESCE(#{po.stepAttShow}, step_att_show), "
          + "  opinion_show = COALESCE(#{po.opinionShow}, opinion_show), "
          + "  show_step_list = COALESCE(#{po.showStepList}, show_step_list), "
          + "  show_att_step_list = COALESCE(#{po.showAttStepList}, show_att_step_list), "
          + "  show_opinion_step_list = COALESCE(#{po.showOpinionStepList}, show_opinion_step_list), "
          + "  limit_time = COALESCE(#{po.limitTime}, limit_time), "
          + "  limit_time_cal_mode = COALESCE(#{po.limitTimeCalMode}, limit_time_cal_mode), "
          + "  reminder_time = COALESCE(#{po.reminderTime}, reminder_time), "
          + "  reminder_number = COALESCE(#{po.reminderNumber}, reminder_number), "
          + "  reminder_interval = COALESCE(#{po.reminderInterval}, reminder_interval), "
          + "  next_step_user = COALESCE(#{po.nextStepUser}, next_step_user), "
          + "  all_step_user = COALESCE(#{po.allStepUser}, all_step_user), "
          + "  flow_sponsor = COALESCE(#{po.flowSponsor}, flow_sponsor), "
          + "  assign_step_user = COALESCE(#{po.assignStepUser}, assign_step_user), "
          + "  assign_user = COALESCE(#{po.assignUser}, assign_user), "
          + "  assign_step_user_model = COALESCE(#{po.assignStepUserModel}, assign_step_user_model), "
          + "  assign_user_list = COALESCE(#{po.assignUserList}, assign_user_list), "
          + "  week_day_exclude = COALESCE(#{po.weekDayExclude}, week_day_exclude), "
          + "  auto_user_list = COALESCE(#{po.autoUserList}, auto_user_list), "
          + "  timeout_feedback_user_list = COALESCE(#{po.timeoutFeedbackUserList}, timeout_feedback_user_list), "
          + "  notice_expression = COALESCE(#{po.noticeExpression}, notice_expression), "
          + "  timeout_notice_expression = COALESCE(#{po.timeoutNoticeExpression}, timeout_notice_expression), "
          + "  efficiency_config = COALESCE(#{po.efficiencyConfig}, efficiency_config), "
          + "  public_att_authority = COALESCE(#{po.publicAttAuthority}, public_att_authority), "
          + "  icon_type = COALESCE(#{po.iconType}, icon_type), "
          + "  icon_imgurl = COALESCE(#{po.iconImgurl}, icon_imgurl), "
          + "  icon_imgurl2 = COALESCE(#{po.iconImgurl2}, icon_imgurl2), "
          + "  icon_imgurl3 = COALESCE(#{po.iconImgurl3}, icon_imgurl3), "
          + "  button_config = COALESCE(#{po.buttonConfig}, button_config), "
          + "  user_config = COALESCE(#{po.userConfig}, user_config), "
          + "  form_config = COALESCE(#{po.formConfig}, form_config), "
          + "  automation_config = COALESCE(#{po.automationConfig}, automation_config), "
          + "  attach_config = COALESCE(#{po.attachConfig}, attach_config), "
          + "  collaboration_config = COALESCE(#{po.collaborationConfig}, collaboration_config), "
          + "  storage_config = COALESCE(#{po.storageConfig}, storage_config), "
          + "  data_operation_config = COALESCE(#{po.dataOperationConfig}, data_operation_config), "
          + "  ledger_config = COALESCE(#{po.ledgerConfig}, ledger_config), "
          + "  operation_config = COALESCE(#{po.operationConfig}, operation_config), "
          + "  kanban_config = COALESCE(#{po.kanbanConfig}, kanban_config), "
          + "  splicing_config = COALESCE(#{po.splicingConfig}, splicing_config), "
          + "  start_event_config = COALESCE(#{po.startEventConfig}, start_event_config) "
          + "WHERE id = #{po.id} AND model_id = #{po.modelId} "
          + "  AND proc_version = #{po.procVersion} AND step_id = #{po.stepId} AND del_flag = 0")
    int updateById(@Param("po") StepSettingPO po);

    /**
     * 软删除（PR #2 暂未暴露给 Controller，预留）。
     */
    @Update("UPDATE fe_wf_step_setting_legacy SET del_flag = 1, update_time = NOW() "
          + "WHERE model_id = #{modelId} AND proc_version = #{procVersion} AND step_id = #{stepId} AND del_flag = 0")
    int softDelete(@Param("modelId") String modelId,
                   @Param("procVersion") Integer procVersion,
                   @Param("stepId") String stepId);

    /**
     * 物理删除某 model 下所有 step 配置（PR #5：删除模型时调用，对应 ModelApplicationService §5.3）。
     */
    @Update("DELETE FROM fe_wf_step_setting_legacy WHERE model_id = #{modelId} AND del_flag = 0")
    int hardDeleteByModelId(@Param("modelId") String modelId);

    /**
     * 物理删除某 model + proc_version 下所有 step（PR #5：发布失败清理）。
     */
    @Update("DELETE FROM fe_wf_step_setting_legacy "
          + "WHERE model_id = #{modelId} AND proc_version = #{procVersion} AND del_flag = 0")
    int hardDeleteByModelVersion(@Param("modelId") String modelId,
                                 @Param("procVersion") Integer procVersion);

    /**
     * PR #5：跨版本复制 step 配置（替代 v3.copyFromVersion）。
     * <p>语义：把源 (modelId, procVersion) 下所有 step 复制到 (targetModelId, targetProcVersion)。
     * <p>实现：用 INSERT ... SELECT 直接搬运，proc_id 重新指向 targetModelId。
     */
    @Insert("INSERT INTO fe_wf_step_setting_legacy "
          + "  (model_id, proc_id, version, proc_version, del_flag, create_by, create_time, update_by, update_time, "
          + "   step_id, default_form, default_version, first_step, "
          + "   evaluate_name, feedback_copywriting, notice_time, "
          + "   opinion_name, opinion_tip, opinion_style, "
          + "   show_quick, show_agree, show_evaluate, show_feedback_time, enable_notice, "
          + "   show_custom_label, show_process_step_chart, show_public_att, show_opinion_edit, "
          + "   backup_opinion_abled, show_related_data, show_autograph_photo, show_start_time, "
          + "   show_consume_time, show_edit_del_option, opinion_position, user_select_in_detail, "
          + "   required_option, required_opinion, agree_required, disagree_required, menu_type_id, "
          + "   pc_step_position, pc_step_style, "
          + "   step_show, step_att_show, opinion_show, "
          + "   show_step_list, show_att_step_list, show_opinion_step_list, "
          + "   limit_time, limit_time_cal_mode, reminder_time, reminder_number, reminder_interval, "
          + "   next_step_user, all_step_user, flow_sponsor, assign_step_user, assign_user, "
          + "   assign_step_user_model, assign_user_list, week_day_exclude, "
          + "   auto_user_list, timeout_feedback_user_list, notice_expression, timeout_notice_expression, "
          + "   efficiency_config, public_att_authority, "
          + "   icon_type, icon_imgurl, icon_imgurl2, icon_imgurl3, "
          + "   button_config, user_config, form_config, automation_config, attach_config, "
          + "   collaboration_config, storage_config, data_operation_config, "
          + "   ledger_config, operation_config, kanban_config, splicing_config, start_event_config) "
          + "SELECT "
          + "   #{targetModelId}, #{targetModelId}, src.version, #{targetProcVersion}, 0, "
          + "   #{operatorId}, NOW(), #{operatorId}, NOW(), "
          + "   src.step_id, src.default_form, src.default_version, src.first_step, "
          + "   src.evaluate_name, src.feedback_copywriting, src.notice_time, "
          + "   src.opinion_name, src.opinion_tip, src.opinion_style, "
          + "   src.show_quick, src.show_agree, src.show_evaluate, src.show_feedback_time, src.enable_notice, "
          + "   src.show_custom_label, src.show_process_step_chart, src.show_public_att, src.show_opinion_edit, "
          + "   src.backup_opinion_abled, src.show_related_data, src.show_autograph_photo, src.show_start_time, "
          + "   src.show_consume_time, src.show_edit_del_option, src.opinion_position, src.user_select_in_detail, "
          + "   src.required_option, src.required_opinion, src.agree_required, src.disagree_required, src.menu_type_id, "
          + "   src.pc_step_position, src.pc_step_style, "
          + "   src.step_show, src.step_att_show, src.opinion_show, "
          + "   src.show_step_list, src.show_att_step_list, src.show_opinion_step_list, "
          + "   src.limit_time, src.limit_time_cal_mode, src.reminder_time, src.reminder_number, src.reminder_interval, "
          + "   src.next_step_user, src.all_step_user, src.flow_sponsor, src.assign_step_user, src.assign_user, "
          + "   src.assign_step_user_model, src.assign_user_list, src.week_day_exclude, "
          + "   src.auto_user_list, src.timeout_feedback_user_list, src.notice_expression, src.timeout_notice_expression, "
          + "   src.efficiency_config, src.public_att_authority, "
          + "   src.icon_type, src.icon_imgurl, src.icon_imgurl2, src.icon_imgurl3, "
          + "   src.button_config, src.user_config, src.form_config, src.automation_config, src.attach_config, "
          + "   src.collaboration_config, src.storage_config, src.data_operation_config, "
          + "   src.ledger_config, src.operation_config, src.kanban_config, src.splicing_config, "
          + "   src.start_event_config "
          + "FROM fe_wf_step_setting_legacy src "
          + "WHERE src.model_id = #{srcModelId} AND src.proc_version = #{srcProcVersion} "
          + "  AND src.del_flag = 0 "
          + "ON CONFLICT ON CONSTRAINT uk_step_setting_model_ver_step DO UPDATE SET "
          + "   update_by = EXCLUDED.update_by, "
          + "   update_time = EXCLUDED.update_time, "
          + "   evaluate_name = EXCLUDED.evaluate_name, "
          + "   feedback_copywriting = EXCLUDED.feedback_copywriting, "
          + "   notice_time = EXCLUDED.notice_time, "
          + "   opinion_name = EXCLUDED.opinion_name, "
          + "   opinion_tip = EXCLUDED.opinion_tip, "
          + "   opinion_style = EXCLUDED.opinion_style, "
          + "   default_form = EXCLUDED.default_form, "
          + "   default_version = EXCLUDED.default_version, "
          + "   first_step = EXCLUDED.first_step, "
          + "   show_quick = EXCLUDED.show_quick, "
          + "   show_agree = EXCLUDED.show_agree, "
          + "   show_evaluate = EXCLUDED.show_evaluate, "
          + "   show_feedback_time = EXCLUDED.show_feedback_time, "
          + "   enable_notice = EXCLUDED.enable_notice, "
          + "   show_custom_label = EXCLUDED.show_custom_label, "
          + "   show_process_step_chart = EXCLUDED.show_process_step_chart, "
          + "   show_public_att = EXCLUDED.show_public_att, "
          + "   show_opinion_edit = EXCLUDED.show_opinion_edit, "
          + "   backup_opinion_abled = EXCLUDED.backup_opinion_abled, "
          + "   show_related_data = EXCLUDED.show_related_data, "
          + "   show_autograph_photo = EXCLUDED.show_autograph_photo, "
          + "   show_start_time = EXCLUDED.show_start_time, "
          + "   show_consume_time = EXCLUDED.show_consume_time, "
          + "   show_edit_del_option = EXCLUDED.show_edit_del_option, "
          + "   opinion_position = EXCLUDED.opinion_position, "
          + "   user_select_in_detail = EXCLUDED.user_select_in_detail, "
          + "   required_option = EXCLUDED.required_option, "
          + "   required_opinion = EXCLUDED.required_opinion, "
          + "   agree_required = EXCLUDED.agree_required, "
          + "   disagree_required = EXCLUDED.disagree_required, "
          + "   menu_type_id = EXCLUDED.menu_type_id, "
          + "   pc_step_position = EXCLUDED.pc_step_position, "
          + "   pc_step_style = EXCLUDED.pc_step_style, "
          + "   step_show = EXCLUDED.step_show, "
          + "   step_att_show = EXCLUDED.step_att_show, "
          + "   opinion_show = EXCLUDED.opinion_show, "
          + "   show_step_list = EXCLUDED.show_step_list, "
          + "   show_att_step_list = EXCLUDED.show_att_step_list, "
          + "   show_opinion_step_list = EXCLUDED.show_opinion_step_list, "
          + "   limit_time = EXCLUDED.limit_time, "
          + "   limit_time_cal_mode = EXCLUDED.limit_time_cal_mode, "
          + "   reminder_time = EXCLUDED.reminder_time, "
          + "   reminder_number = EXCLUDED.reminder_number, "
          + "   reminder_interval = EXCLUDED.reminder_interval, "
          + "   next_step_user = EXCLUDED.next_step_user, "
          + "   all_step_user = EXCLUDED.all_step_user, "
          + "   flow_sponsor = EXCLUDED.flow_sponsor, "
          + "   assign_step_user = EXCLUDED.assign_step_user, "
          + "   assign_user = EXCLUDED.assign_user, "
          + "   assign_step_user_model = EXCLUDED.assign_step_user_model, "
          + "   assign_user_list = EXCLUDED.assign_user_list, "
          + "   week_day_exclude = EXCLUDED.week_day_exclude, "
          + "   auto_user_list = EXCLUDED.auto_user_list, "
          + "   timeout_feedback_user_list = EXCLUDED.timeout_feedback_user_list, "
          + "   notice_expression = EXCLUDED.notice_expression, "
          + "   timeout_notice_expression = EXCLUDED.timeout_notice_expression, "
          + "   efficiency_config = EXCLUDED.efficiency_config, "
          + "   public_att_authority = EXCLUDED.public_att_authority, "
          + "   icon_type = EXCLUDED.icon_type, "
          + "   icon_imgurl = EXCLUDED.icon_imgurl, "
          + "   icon_imgurl2 = EXCLUDED.icon_imgurl2, "
          + "   icon_imgurl3 = EXCLUDED.icon_imgurl3, "
          + "   button_config = EXCLUDED.button_config, "
          + "   user_config = EXCLUDED.user_config, "
          + "   form_config = EXCLUDED.form_config, "
          + "   automation_config = EXCLUDED.automation_config, "
          + "   attach_config = EXCLUDED.attach_config, "
          + "   collaboration_config = EXCLUDED.collaboration_config, "
          + "   storage_config = EXCLUDED.storage_config, "
          + "   data_operation_config = EXCLUDED.data_operation_config, "
          + "   ledger_config = EXCLUDED.ledger_config, "
          + "   operation_config = EXCLUDED.operation_config, "
          + "   kanban_config = EXCLUDED.kanban_config, "
          + "   splicing_config = EXCLUDED.splicing_config, "
          + "   start_event_config = EXCLUDED.start_event_config")
    int copyFromVersion(@Param("srcModelId") String srcModelId,
                        @Param("srcProcVersion") Integer srcProcVersion,
                        @Param("targetModelId") String targetModelId,
                        @Param("targetProcVersion") Integer targetProcVersion,
                        @Param("operatorId") String operatorId);
}
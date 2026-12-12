package org.flowengine.workflow.domain.model.opinion;

import java.time.LocalDateTime;

/**
 * 定时提交审批意见写入投影（OpinionMapper 列集，BaseMapper.insert 通道）。
 *
 * <p>AD-002 第十批（TimingSubmitApplicationService 注入端口化）新增：
 * 只承载迁移前 {@code TimingSubmitApplicationService.saveOpinion} 实际设置的六个字段，
 * 组件与原调用点 setter 集一一对应。
 *
 * <p><b>为什么不复用 {@link Opinion} + OpinionRepository.save</b>：
 * <ul>
 *   <li>save 走 {@code OpinionMapper.insertOpinion} 自定义 SQL，本路径走
 *       {@code BaseMapper.insert}（仅插入非 null 列），两套列集不可互换；</li>
 *   <li>Opinion→PO 全字段转换会调用 {@code OpinionPO.setOpinionId}，触发
 *       「null 自动生成 UUID」兜底 setter，而迁移前调用点从不设置 opinionId
 *       （该列保持 null 不参与插入），复用即改行为；</li>
 *   <li>{@code Opinion.setOpinionTypeStr(null)} 会 NPE（ConcurrentHashMap 不允许 null key），
 *       而 {@code OpinionPO.setOpinionTypeStr(null)} 落 0——类型代码转换必须留在
 *       PO setter 侧完成，故本投影携带原始字符串代码 {@code opinionTypeCode}。</li>
 * </ul>
 *
 * @param instId          流程实例ID
 * @param stepId          步骤ID
 * @param userId          用户ID（PO 侧 exist=false，不落列，仅内存语义保持）
 * @param content         意见内容
 * @param opinionTypeCode 意见类型字符串代码（可为 null；PO setter 按 null/未知→0 转换）
 * @param createTime      创建时间
 */
public record TimingSubmitOpinion(String instId, String stepId, String userId, String content,
                                  String opinionTypeCode, LocalDateTime createTime) {
}
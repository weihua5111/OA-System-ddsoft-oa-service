package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.MassSendAuditCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.cmd.SmsTaskCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsTask;
import org.flowengine.crm.domain.enums.MassSendStatusEnum;
import org.flowengine.crm.domain.query.SmsTaskQuery;
import org.flowengine.crm.domain.repository.FeCrmSmsTaskRepository;
import org.flowengine.crm.domain.repository.FeCrmSmsTemplateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 短信群发应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>状态只有审核动作能推进</b>：新增与修改都不接受前端把状态改成「已发送 / 待发送」，
 * 否则审核这道关就形同虚设 —— 未审核的内容照样能显示成已发送，
 * 客户收到的却是没批过的文案。
 *
 * <p><b>审核通过前不能发送</b>：审核通过推进到「待发送」，驳回推进到「未通过」并强制写驳回原因，
 * 发起人只有拿到驳回原因才可能改对内容再提交。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmSmsTaskApplicationService")
@RequiredArgsConstructor
public class SmsTaskApplicationService {

    private final FeCrmSmsTaskRepository smsTaskRepository;

    /**
     * 短信模板仓储（BP-07）。
     * 20261102-chenweihua：群发任务要记下用的是哪个短信模板，
     * 这里用它校验模板真实存在（只注入 Repository 端口，规范 R4）。
     */
    private final FeCrmSmsTemplateRepository smsTemplateRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 任务编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String TASK_NO_PREFIX = "SMS";

    /**
     * 分页查短信群发。
     * 20261106-chenweihua（审计 C-2）：群发记录的归属列是 creator_id（谁建的群发），
     * 口径写进这个已有列；审核页签（带 auditStatus）豁免 —— 审核人看的本来就是别人提交的队列，
     * 收敛到创建人会把待审核的单子全部藏掉，审核动作无从下手。
     */
    public PageResult<FeCrmSmsTask> page(int pageNum, int pageSize, SmsTaskQuery query) {
        return smsTaskRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize), applyOwnerScope(query));
    }

    /** 查短信群发列表（下拉选择用） */
    public List<FeCrmSmsTask> list(SmsTaskQuery query) {
        List<FeCrmSmsTask> rows = smsTaskRepository.selectList(applyOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /** 短信群发详情 */
    public FeCrmSmsTask detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建短信群发。
     * 20261026-chenweihua：任务编号由服务端按雪花 id 生成而不是让前端传 ——
     * 前端传的编号会被并发提交撞号，撞号后没法判断是哪条任务。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(SmsTaskCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("群发任务信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getTaskName())) {
            throw new ServiceException("群发任务名称不能为空");
        }
        if (StringUtils.isBlank(cmd.getContent())) {
            throw new ServiceException("群发内容不能为空");
        }
        String status = normalizeCreateStatus(cmd.getStatus());
        List<String> targetIds = cmd.getTargetIds() == null ? new ArrayList<>() : cmd.getTargetIds();
        Long id = IdWorker.getId();
        FeCrmSmsTask task = new FeCrmSmsTask();
        task.setId(id);
        task.setTaskNo(StringUtils.isBlank(cmd.getTaskNo()) ? TASK_NO_PREFIX + id : cmd.getTaskNo());
        task.setTaskName(cmd.getTaskName());
        task.setContent(cmd.getContent());
        task.setTemplateId(validateTemplate(cmd.getTemplateId()));
        task.setTargetType(cmd.getTargetType());
        task.setTargetIds(targetIds);
        // 目标数按名单长度算，前端传什么都不采信
        task.setTargetCount(targetIds.size());
        task.setStatus(status);
        task.setSentCount(0);
        task.setArriveCount(0);
        // 创建人以登录人为准：群发任务是谁发起的必须可信，不能由前端自报
        task.setCreatorId(currentUserId());
        task.setCreatorName(currentUserName());
        task.setDeptId(cmd.getDeptId() != null ? cmd.getDeptId() : currentDeptId());
        task.setRemark(cmd.getRemark());
        fillAuditFields(task);
        smsTaskRepository.insert(task);
        return task.getId();
    }

    /**
     * 修改短信群发。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     *
     * <p>状态与审核结论不在这里改：它们只由审核动作推进。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(SmsTaskCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("群发任务 id 不能为空");
        }
        FeCrmSmsTask task = requireExists(cmd.getId());
        requireEditable(task);
        if (StringUtils.isNotBlank(cmd.getTaskName())) {
            task.setTaskName(cmd.getTaskName());
        }
        if (StringUtils.isNotBlank(cmd.getContent())) {
            task.setContent(cmd.getContent());
        }
        if (cmd.getTemplateId() != null) {
            task.setTemplateId(validateTemplate(cmd.getTemplateId()));
        }
        if (cmd.getTargetType() != null) {
            task.setTargetType(cmd.getTargetType());
        }
        if (cmd.getTargetIds() != null) {
            task.setTargetIds(cmd.getTargetIds());
            // 名单变了目标数跟着变，否则列表上的目标数与实际名单对不上
            task.setTargetCount(cmd.getTargetIds().size());
        }
        if (cmd.getDeptId() != null) {
            task.setDeptId(cmd.getDeptId());
        }
        if (cmd.getRemark() != null) {
            task.setRemark(cmd.getRemark());
        }
        task.setUpdateBy(currentUserId());
        smsTaskRepository.update(task);
    }

    /** 逻辑删除短信群发 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmSmsTask task = requireExists(id);
        requireRemovable(task);        smsTaskRepository.deleteById(id);
    }

    /**
     * 提交短信群发审核。
     *
     * <p>20261026-chenweihua：提交是审核的前置动作 —— 原型里「未提交」和「待审核」是两个状态，
     * 少了这一步，发起人可以直接把任务丢进审核队列，审核人就分不清是「刚提交」还是「顶来的」。
     */
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        FeCrmSmsTask task = requireExists(id);
        MassSendStatusEnum status = MassSendStatusEnum.ofCode(task.getStatus());
        if (status != MassSendStatusEnum.DRAFT && status != MassSendStatusEnum.AUDIT_FAILED) {
            throw new ServiceException("只有未提交或未通过的短信群发任务可以提交审核");
        }
        task.setStatus(MassSendStatusEnum.PENDING_AUDIT.getCode());
        task.setUpdateBy(currentUserId());
        smsTaskRepository.update(task);
    }

    /**
     * 撤销短信群发。
     *
     * <p>20261026-chenweihua：待审核 / 待发送的任务在真正发出去之前都能撤 ——
     * 一旦发出去就撤不回来了，客户已经收到内容。
     */
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long id) {
        FeCrmSmsTask task = requireExists(id);
        MassSendStatusEnum status = MassSendStatusEnum.ofCode(task.getStatus());
        if (status != MassSendStatusEnum.PENDING_AUDIT && status != MassSendStatusEnum.PENDING_SEND) {
            throw new ServiceException("只有待审核或待发送的短信群发任务可以撤销");
        }
        task.setStatus(MassSendStatusEnum.DRAFT.getCode());
        // 审核痕迹一起清掉：任务回到未提交，上一轮的审核结论对它不再成立
        task.setAuditUserId(null);
        task.setAuditUserName(null);
        task.setAuditTime(null);
        task.setAuditRemark(null);
        task.setUpdateBy(currentUserId());
        smsTaskRepository.update(task);
    }
    /**
     * 审核短信群发（契约 §4.5 POST /crm/sms-task/{id}/audit）。
     * 20261026-chenweihua：只有「待审核」的任务能审 —— 已发送或已驳回的任务再审一次没有业务意义；
     * 驳回必须写原因，否则发起人收到一个「未通过」却不知道要改什么。
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, MassSendAuditCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("审核参数不能为空");
        }
        if (cmd.getPass() == null) {
            throw new ServiceException("审核结论不能为空");
        }
        FeCrmSmsTask task = requireExists(id);
        if (!MassSendStatusEnum.PENDING_AUDIT.getCode().equals(task.getStatus())) {
            throw new ServiceException("只有待审核的群发任务可以审核");
        }
        boolean pass = Boolean.TRUE.equals(cmd.getPass());
        if (!pass && StringUtils.isBlank(cmd.getRemark())) {
            throw new ServiceException("驳回时必须填写驳回原因");
        }
        task.setStatus(pass ? MassSendStatusEnum.PENDING_SEND.getCode()
                : MassSendStatusEnum.AUDIT_FAILED.getCode());
        task.setAuditUserId(currentUserId());
        task.setAuditUserName(currentUserName());
        task.setAuditTime(LocalDateTime.now());
        task.setAuditRemark(StringUtils.isBlank(cmd.getRemark()) ? null : cmd.getRemark());
        task.setUpdateBy(currentUserId());
        smsTaskRepository.update(task);
    }

    /**
     * 发送短信群发（BP-07）。
     *
     * <p>20261102-chenweihua：此前 {@code MassSendStatusEnum.SENT} 全工程没有写入点，
     * 也没有 /send 端点 ⇒ 审核通过后任务永远停在「待发送」，
     * 原型的「已发送 / 发送时间 / 到达条数」三列永远空着。
     *
     * <p><b>只有「待发送」能发</b>：未提交 / 待审核 / 未通过的任务发出去等于绕过审核。
     *
     * <p><b>落库模拟，未接真实通道</b>：宿主有真通道（flowengine-common-sms 基于 SMS4J），
     * 但 CRM 模块既没依赖它、也没服务商配置 —— 真发短信是对外产生副作用的动作，
     * 不能在没有配置与授权时默认打开。通道对接属 BP-06 范围。
     * 所以这里的「发送」是状态流转 + 计数落库：
     * 已发送数 = 目标数（投出去多少条是已知的）；
     * 到达数同样记为目标数 —— 模拟通道的语义就是「每条都投递成功」，
     * 真实通道接上后由发送链路回填真实到达数。
     */
    @Transactional(rollbackFor = Exception.class)
    public void send(Long id) {
        FeCrmSmsTask task = requireExists(id);
        if (!MassSendStatusEnum.PENDING_SEND.getCode().equals(task.getStatus())) {
            throw new ServiceException("只有待发送的短信群发任务可以发送");
        }
        int targetCount = task.getTargetCount() == null ? 0 : task.getTargetCount();
        task.setStatus(MassSendStatusEnum.SENT.getCode());
        task.setSendTime(LocalDateTime.now());
        task.setSentCount(targetCount);
        task.setArriveCount(targetCount);
        task.setUpdateBy(currentUserId());
        smsTaskRepository.update(task);
    }

    /**
     * 短信模板校验：模板必须存在。
     *
     * <p>20261102-chenweihua：不校验的话前端传一个不存在的模板 id 也能存下来，
     * 详情页的「短信模板」那一行就会指向一条查不到的记录。
     *
     * @param templateId 模板 id，可为 null（不引用模板）
     * @return 校验通过的模板 id
     */
    private Long validateTemplate(Long templateId) {
        if (templateId == null) {
            return null;
        }
        if (smsTemplateRepository.selectById(templateId) == null) {
            throw new ServiceException("短信模板不存在或已删除");
        }
        return templateId;
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmSmsTask requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("群发任务 id 不能为空");
        }
        FeCrmSmsTask task = smsTaskRepository.selectById(id);
        if (task == null) {
            throw new ServiceException("短信群发任务不存在或已删除");
        }
        return task;
    }

    /**
     * 列表数据权限收敛（契约 §2.2）：口径写进 creatorId，仓储已有该列过滤。
     *
     * <p><b>带 auditStatus 时豁免</b>：审核页签看的是别人提交的队列，按创建人收敛会把待审核
     * 单子全部挡掉，审核流程直接断线；这条链路的越权防线是审核动作上的
     * {@code @SaCheckPermission}（岗位权限），不是数据归属 —— 所以这里也不给单条操作加归属守卫，
     * 否则审核人连打开一条待审核任务都做不到。
     */
    private SmsTaskQuery applyOwnerScope(SmsTaskQuery query) {
        SmsTaskQuery effective = query == null ? new SmsTaskQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getCreatorId,
                effective::setCreatorId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true,
                StringUtils.isNotBlank(effective.getAuditStatus()));
        return effective;
    }

    /**
     * 新增时的状态取值校验。
     * 20261026-chenweihua：只放行「未提交」与「待审核」两档 ——
     * 「待发送 / 已发送 / 未通过」都是服务端推进出来的中间态或终态，
     * 让前端在新增时就能写进去，等于给了一条绕过审核直接造出已发送记录的路径。
     */
    private String normalizeCreateStatus(String value) {
        if (StringUtils.isBlank(value)) {
            return MassSendStatusEnum.DRAFT.getCode();
        }
        MassSendStatusEnum status = MassSendStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("群发任务状态取值非法：" + value);
        }
        if (!MassSendStatusEnum.DRAFT.getCode().equals(status.getCode())
                && !MassSendStatusEnum.PENDING_AUDIT.getCode().equals(status.getCode())) {
            throw new ServiceException("新增群发任务的状态只能是 未提交 或 待审核");
        }
        return status.getCode();
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmSmsTask task) {
        Long current = currentUserId();
        task.setCreateBy(current);
        task.setUpdateBy(current);
        task.setDelFlag("0");
        task.setVersion(0);
    }

    /** 当前登录人，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人姓名，取不到返回 null */
    private String currentUserName() {
        try {
            String nickName = LoginHelper.getNickName();
            return StringUtils.isNotBlank(nickName) ? nickName : LoginHelper.getUsername();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人部门，取不到返回 null */
    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    private int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    /**
     * 状态是否允许编辑。
     *
     * <p>20261026-chenweihua：待审核、待发送、已发送的任务一律不可编辑 ——
     * 审核人正在看的内容被发起人改掉，审核结论就失去意义；已发送的内容更不能改。
     */
    private void requireEditable(FeCrmSmsTask task) {
        MassSendStatusEnum status = MassSendStatusEnum.ofCode(task.getStatus());
        if (status == null) {
            throw new ServiceException("群发任务状态取值非法：" + task.getStatus());
        }
        if (status != MassSendStatusEnum.DRAFT && status != MassSendStatusEnum.AUDIT_FAILED) {
            throw new ServiceException("「" + status.getLabel() + "」状态的短信群发任务不能修改");
        }
    }

    /**
     * 状态是否允许删除。
     *
     * <p>20261026-chenweihua：待审核与待发送不能删 —— 这两个状态的任务还可能被审核或发送，
     * 删了就等于把在途的动作悄悄掐掉；已发送反而可以删（内容已经发出去了，留着只是历史）。
     */
    private void requireRemovable(FeCrmSmsTask task) {
        MassSendStatusEnum status = MassSendStatusEnum.ofCode(task.getStatus());
        if (status == null) {
            throw new ServiceException("群发任务状态取值非法：" + task.getStatus());
        }
        if (status == MassSendStatusEnum.PENDING_AUDIT || status == MassSendStatusEnum.PENDING_SEND) {
            throw new ServiceException("「" + status.getLabel() + "」状态的短信群发任务不能删除");
        }
    }
}

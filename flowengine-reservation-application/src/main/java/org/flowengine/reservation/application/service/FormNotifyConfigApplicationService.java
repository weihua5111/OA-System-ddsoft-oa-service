package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.domain.entity.FeRsvNotifyTpl;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.domain.repository.FeRsvNotifyTplRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 表单与通知配置应用服务。
 * 20261007-chenweihua：把三段表单与通知模板放一处——它们都是「服务的附属配置」，
 * 后台配置服务时通常在同一屏里一起编辑。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormNotifyConfigApplicationService {

    private final FeRsvFormDefRepository formDefRepository;
    private final FeRsvNotifyTplRepository notifyTplRepository;
    private final FeRsvServiceRepository serviceRepository;

    private static final String NOT_DELETED = "0";
    private static final String ENABLED = "0";

    // ===== 三段表单 =====

    /**
     * 查某服务的全部表单定义。
     *
     * @param serviceId 服务主键
     * @return 表单定义列表
     */
    public List<FeRsvFormDef> listForms(Long serviceId) {
        return formDefRepository.listByServiceId(serviceId);
    }

    /**
     * 查某服务某类型的当前表单定义。
     *
     * @param serviceId 服务主键
     * @param formType  表单类型：apply / service / review
     * @return 表单定义，不存在返回 null
     */
    public FeRsvFormDef getForm(Long serviceId, String formType) {
        return formDefRepository.selectByServiceAndType(serviceId, formType);
    }

    /**
     * 取某服务某类型某版本的表单快照，用于还原订单下单当时的表单。
     *
     * @param serviceId 服务主键
     * @param formType  表单类型
     * @param version   表单版本号
     * @return 表单定义，不存在返回 null
     */
    public FeRsvFormDef getFormVersion(Long serviceId, String formType, Integer version) {
        return formDefRepository.selectVersion(serviceId, formType, version);
    }

    /**
     * 保存表单定义。
     *
     * <p><b>每次结构变更都新增一行、保留历史版本</b>（fe_rsv_form_def 表注释：
     * 「订单保存完整内容快照，此表改版不影响存量单」）。
     * 表上没有 (service_id, form_type, version) 唯一约束，正是为了容纳同一表单类型的多个版本。
     * 原地覆盖旧版本会让管理员改一次表单，历史上所有引用该版本的订单全部失去还原依据。
     *
     * <p>formOption 变化不新增版本：选项数据（下拉候选项）不参与表单结构渲染，
     * 改它不会让存量订单的表单失效，没必要占一个版本号。
     *
     * @param formDef 表单定义实体
     * @return 新建版本的表单定义主键；仅选项变化时返回当前版本的 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveForm(FeRsvFormDef formDef) {
        if (formDef.getServiceId() == null) {
            throw new IllegalArgumentException("服务主键不能为空");
        }
        if (StringUtils.isBlank(formDef.getFormType())) {
            throw new IllegalArgumentException("表单类型不能为空");
        }
        if (StringUtils.isBlank(formDef.getFormName())) {
            throw new IllegalArgumentException("表单名称不能为空");
        }
        if (StringUtils.isBlank(formDef.getFormContent())) {
            throw new IllegalArgumentException("表单内容不能为空");
        }
        FeRsvService service = serviceRepository.selectById(formDef.getServiceId());
        if (service == null) {
            throw new IllegalArgumentException("服务不存在或已删除");
        }

        FeRsvFormDef current = formDefRepository.selectByServiceAndType(formDef.getServiceId(),
                formDef.getFormType());
        formDef.setCreateTime(LocalDateTime.now());
        formDef.setUpdateTime(LocalDateTime.now());
        if (formDef.getDelFlag() == null) {
            formDef.setDelFlag(NOT_DELETED);
        }
        if (formDef.getStatus() == null) {
            formDef.setStatus(ENABLED);
        }
        if (current == null) {
            // 首次创建从 1 起：订单快照记下的 version 必须指向一个真实存在的版本
            formDef.setVersion(1);
            formDef.setId(null);
            formDefRepository.insert(formDef);
            return formDef.getId();
        }
        if (!formDef.getFormContent().equals(current.getFormContent())) {
            // 结构变了：新增一个版本，旧版本原样留着给存量订单还原用
            formDef.setVersion(current.getVersion() + 1);
            formDef.setId(null);
            formDefRepository.insert(formDef);
            return formDef.getId();
        }
        // 结构没变（可能只改了选项或名称）：在当前版本上更新，不占新版本号
        formDef.setId(current.getId());
        formDef.setVersion(current.getVersion());
        formDefRepository.update(formDef);
        return current.getId();
    }

    /**
     * 删除表单定义。
     *
     * @param id 表单定义主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteForm(Long id) {
        if (formDefRepository.selectById(id) == null) {
            throw new IllegalArgumentException("表单定义不存在或已删除");
        }
        formDefRepository.deleteById(id);
    }

    /**
     * 分页查表单定义，供后台「表单配置」管理页展示（§1.4 冻结 /reservation/form/page）。
     *
     * @param pageNum   页码，从 1 起
     * @param pageSize  每页条数
     * @param serviceId 服务主键，可空（空则跨服务查）
     * @param formType  表单类型：apply / service / review，可空
     * @param keyword   关键字（名称 / 类型模糊），可空
     * @return 分页结果
     */
    public PageResultVO<FeRsvFormDef> pageForms(Integer pageNum, Integer pageSize, Long serviceId,
                                                String formType, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvFormDef> result = formDefRepository.selectPage(new Page<>(num, size),
                serviceId, formType, keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }

    // ===== 通知模板 =====

    /**
     * 查某事件在某时刻该发的通知模板（服务级优先，全局模板兜底）。
     *
     * @param serviceId 服务主键，可空
     * @param eventKey  事件键
     * @return 模板列表
     */
    public List<FeRsvNotifyTpl> listNotifyTemplates(Long serviceId, String eventKey) {
        List<FeRsvNotifyTpl> matched = notifyTplRepository.listEnabledByEvent(serviceId, eventKey);
        return dedupeByChannel(matched);
    }

    /**
     * 查某服务的全部通知模板，供后台管理页展示。
     *
     * @param serviceId 服务主键，为空则查全局模板
     * @return 模板列表
     */
    public List<FeRsvNotifyTpl> listAllNotifyTemplates(Long serviceId) {
        return notifyTplRepository.listByServiceId(serviceId);
    }

    /**
     * 保存通知模板。
     *
     * @param tpl 模板实体
     * @return 模板主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveNotifyTemplate(FeRsvNotifyTpl tpl) {
        if (StringUtils.isBlank(tpl.getEventKey())) {
            throw new IllegalArgumentException("事件键不能为空");
        }
        if (StringUtils.isBlank(tpl.getChannel())) {
            throw new IllegalArgumentException("通知渠道不能为空");
        }
        if (StringUtils.isBlank(tpl.getContentTpl())) {
            throw new IllegalArgumentException("通知内容不能为空");
        }
        // 同一服务同一事件同一渠道只能有一条：出现两条时发哪条取决于数据库返回顺序，
        // 用户会收到重复或错配的通知，且没有任何提示
        if (notifyTplRepository.existsByEvent(tpl.getServiceId(), tpl.getEventKey(),
                tpl.getChannel(), tpl.getId())) {
            throw new IllegalArgumentException("该事件的同渠道模板已存在");
        }
        tpl.setCreateTime(LocalDateTime.now());
        tpl.setUpdateTime(LocalDateTime.now());
        if (tpl.getDelFlag() == null) {
            tpl.setDelFlag(NOT_DELETED);
        }
        if (tpl.getOffsetMin() == null) {
            tpl.setOffsetMin(0);
        }
        if (tpl.getEnabled() == null) {
            tpl.setEnabled(ENABLED);
        }
        notifyTplRepository.insert(tpl);
        return tpl.getId();
    }

    /**
     * 删除通知模板。
     *
     * @param id 模板主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteNotifyTemplate(Long id) {
        if (notifyTplRepository.selectById(id) == null) {
            throw new IllegalArgumentException("通知模板不存在或已删除");
        }
        notifyTplRepository.deleteById(id);
    }

    /**
     * 按渠道去重，服务级模板覆盖全局模板。
     *
     * <p>20261007-chenweihua：仓储已把服务级与全局模板都取回（SQL 里 service_id 的
     * isNull/or 不好在 wrapper 侧再筛一次），这里在内存按渠道去重——
     * 服务级命中就丢弃同渠道的全局模板，保证一个渠道只发一条通知。
     */
    private List<FeRsvNotifyTpl> dedupeByChannel(List<FeRsvNotifyTpl> templates) {
        if (templates.size() <= 1) {
            return templates;
        }
        List<FeRsvNotifyTpl> result = new java.util.ArrayList<>();
        for (FeRsvNotifyTpl tpl : templates) {
            boolean covered = false;
            for (FeRsvNotifyTpl kept : result) {
                if (kept.getChannel().equals(tpl.getChannel())) {
                    // 已保留了服务级（serviceId 非空）的那个，丢弃后来的全局模板
                    if (kept.getServiceId() != null) {
                        covered = true;
                        break;
                    }
                    // 已保留的是全局模板，被后来的服务级覆盖：移除旧的、保留新的
                    result.remove(kept);
                    break;
                }
            }
            if (!covered) {
                result.add(tpl);
            }
        }
        return result;
    }
}

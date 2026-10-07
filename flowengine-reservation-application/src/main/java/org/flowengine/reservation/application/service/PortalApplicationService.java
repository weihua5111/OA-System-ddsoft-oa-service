package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.api.vo.PortalConfigVO;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.entity.FeRsvPortalI18n;
import org.flowengine.reservation.domain.repository.FeRsvPortalI18nRepository;
import org.flowengine.reservation.domain.repository.FeRsvPortalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 门户配置应用服务。
 * 20261007-chenweihua：门户的增删改查与级联读取。
 *
 * <p>只依赖 {@link FeRsvPortalRepository} 端口而非 Mapper——
 * 依赖倒置的具体收益在此：换持久化实现时应用层一行不改。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortalApplicationService {

    private final FeRsvPortalRepository portalRepository;
    private final FeRsvPortalI18nRepository i18nRepository;
    private final PortalConfigAssembler configAssembler;

    /**
     * 按 portalKey 读取门户配置（免登录，外部人员访问门户的入口）。
     *
     * @param portalKey 门户标识
     * @return 门户配置
     */
    public PortalConfigVO getConfigByKey(String portalKey) {
        if (StringUtils.isBlank(portalKey)) {
            throw new ServiceException("门户标识不能为空");
        }
        PortalConfigVO config = configAssembler.assembleByKey(portalKey.trim());
        if (config == null) {
            // 明确报错而不是返回空对象：前端拿到空对象会渲染出一个没有 Logo、没有文案的裸页面，
            // 用户看不出是链接错了还是系统坏了。报错文案直接指明「链接无效」这个真实原因。
            throw new ServiceException("门户不存在或已停用，请检查访问链接是否正确");
        }
        return config;
    }

    /**
     * 分页查门户（管理端）。
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param bizForm  业务形态筛选，可空
     * @param keyword  名称/编码/标识模糊匹配，可空
     * @return 分页结果
     */
    public PageResultVO<FeRsvPortal> page(Integer pageNum, Integer pageSize, String bizForm, String keyword) {
        // 夹逼上下界而非直接透传：前端传 0 或负数会让 MP 抛异常或返回全量数据，
        // 传超大值则一次性把整表拉进内存
        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvPortal> result = portalRepository.selectPage(new Page<>(page, size), bizForm, keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), page, size);
    }

    /**
     * 列出某形态下的门户（管理端下拉用）。
     *
     * @param bizForm 业务形态，为空则返回全部
     * @return 门户列表
     */
    public List<FeRsvPortal> listByBizForm(String bizForm) {
        return portalRepository.listByBizForm(bizForm);
    }

    /**
     * 新增门户。
     *
     * @param portal 门户实体
     * @return 新门户主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(FeRsvPortal portal) {
        validateForInsert(portal);
        if (portalRepository.existsByPortalKey(portal.getPortalKey(), null)) {
            throw new ServiceException("门户标识已存在：" + portal.getPortalKey());
        }
        portal.setId(null)
                .setCreateBy(LoginHelper.getUserId())
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0");
        if (StringUtils.isBlank(portal.getStatus())) {
            portal.setStatus("0");
        }
        portalRepository.insert(portal);
        return portal.getId();
    }

    /**
     * 修改门户。
     * 采用「先读后逐字段判空覆盖」而非整行覆盖：管理端表单通常只提交被改动的字段，
     * 直接整行覆盖会把没传的字段全部写成 null，表现为「改了个 Logo 结果配色全没了」。
     *
     * @param portal 门户实体，必须带 id
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FeRsvPortal portal) {
        if (portal.getId() == null) {
            throw new ServiceException("门户ID不能为空");
        }
        FeRsvPortal existing = portalRepository.selectById(portal.getId());
        if (existing == null) {
            throw new ServiceException("门户不存在或已被删除");
        }
        if (StringUtils.isNotBlank(portal.getPortalKey())
                && portalRepository.existsByPortalKey(portal.getPortalKey(), portal.getId())) {
            throw new ServiceException("门户标识已存在：" + portal.getPortalKey());
        }
        mergeForUpdate(existing, portal);
        validateForUpdate(existing);
        existing.setUpdateBy(LoginHelper.getUserId())
                .setUpdateTime(LocalDateTime.now());
        portalRepository.update(existing);
    }

    /**
     * 逻辑删除门户。
     *
     * @param id 门户主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        if (id == null) {
            throw new ServiceException("门户ID不能为空");
        }
        FeRsvPortal existing = portalRepository.selectById(id);
        if (existing == null) {
            // 已删过再删一次，明确报错而不是静默成功：
            // 调用方无法从「返回成功」区分「我删掉了」和「它本来就不在了」
            throw new ServiceException("门户不存在或已被删除");
        }
        if (hasChild(id)) {
            throw new ServiceException("该门户下还有子门户，请先处理子门户再删除");
        }
        portalRepository.deleteById(id);
    }

    /**
     * 读取门户文案（按语言）。
     *
     * @param portalId 门户主键
     * @param lang     语言码
     * @return 文案条目列表
     */
    public List<FeRsvPortalI18n> listCopy(Long portalId, String lang) {
        if (portalId == null) {
            throw new ServiceException("门户ID不能为空");
        }
        return i18nRepository.listByPortalId(portalId, lang);
    }

    /**
     * 整批保存门户文案。
     * 先按 labelKey 去重：配置页可能因前端状态管理问题提交重复键，
     * 而本表语义是「键唯一」，重复插入会让后续按键取值行为不确定。
     *
     * @param portalId 门户主键
     * @param lang     语言码
     * @param items    文案条目
     * @return 写入条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int saveCopy(Long portalId, String lang, List<FeRsvPortalI18n> items) {
        if (portalId == null) {
            throw new ServiceException("门户ID不能为空");
        }
        if (StringUtils.isBlank(lang)) {
            throw new ServiceException("语言不能为空");
        }
        if (portalRepository.selectById(portalId) == null) {
            throw new ServiceException("门户不存在或已被删除");
        }
        if (items == null || items.isEmpty()) {
            // 传空集合是「清空该语言全部文案」的明确意图，合法且要能执行
            i18nRepository.replaceByPortalIdAndLang(portalId, lang, List.of());
            return 0;
        }
        // 按 labelKey 去重：本表语义是「门户+语言+分组下键唯一」，
        // 而配置页可能因前端状态管理问题提交重复键，重复插入会让后续按键取值行为不确定。
        // 同键重复时保留后者——配置页的语义是「后写的赢」，保留前者会让用户改不动那个键
        // （改完没生效又没报错，是最难排查的一类问题）。
        Map<String, FeRsvPortalI18n> deduped = new LinkedHashMap<>();
        for (FeRsvPortalI18n item : items) {
            if (item == null || StringUtils.isBlank(item.getLabelKey())) {
                continue;
            }
            FeRsvPortalI18n previous = deduped.put(item.getLabelKey(), item);
            if (previous != null) {
                log.warn("门户 id={} 语言 {} 的文案键 {} 重复提交，保留最后一条",
                        portalId, lang, item.getLabelKey());
            }
        }
        if (deduped.isEmpty()) {
            throw new ServiceException("文案内容不能为空");
        }
        return i18nRepository.replaceByPortalIdAndLang(portalId, lang, new ArrayList<>(deduped.values()));
    }

    // ===== 内部方法 =====

    private void validateForInsert(FeRsvPortal portal) {
        if (portal == null) {
            throw new ServiceException("门户信息不能为空");
        }
        if (StringUtils.isBlank(portal.getPortalKey())) {
            throw new ServiceException("门户标识不能为空");
        }
        if (StringUtils.isBlank(portal.getBizForm())) {
            throw new ServiceException("业务形态不能为空");
        }
        if (StringUtils.isBlank(portal.getName())) {
            throw new ServiceException("门户名称不能为空");
        }
        checkParentExists(portal);
    }

    private void validateForUpdate(FeRsvPortal portal) {
        if (StringUtils.isBlank(portal.getBizForm())) {
            throw new ServiceException("业务形态不能为空");
        }
        if (StringUtils.isBlank(portal.getName())) {
            throw new ServiceException("门户名称不能为空");
        }
        checkParentExists(portal);
    }

    /**
     * 校验上级门户存在且不构成环。
     * parent_id 指向自身或指向自己的子孙会形成环，级联合并时只能靠截断兜底，
     * 那意味着配置结果不符合管理员预期。宁可在这里拒绝保存，让管理员改对。
     */
    private void checkParentExists(FeRsvPortal portal) {
        if (portal.getParentId() == null) {
            return;
        }
        if (portal.getId() != null && portal.getParentId().equals(portal.getId())) {
            throw new ServiceException("上级门户不能是自己");
        }
        FeRsvPortal parent = portalRepository.selectById(portal.getParentId());
        if (parent == null) {
            throw new ServiceException("上级门户不存在");
        }
        if (portal.getId() != null && isDescendantOf(parent, portal.getId())) {
            throw new ServiceException("上级门户不能是自己的下级，否则会形成循环继承");
        }
    }

    /**
     * 判断 candidate 是否为 ancestorId 的子孙（沿 parent_id 上溯）。
     * 带步数上限，与级联合并的截断阈值对齐。
     */
    private boolean isDescendantOf(FeRsvPortal candidate, Long ancestorId) {
        FeRsvPortal current = candidate;
        for (int depth = 0; depth < 10 && current != null; depth++) {
            if (ancestorId.equals(current.getId())) {
                return true;
            }
            current = current.getParentId() == null ? null : portalRepository.selectById(current.getParentId());
        }
        return false;
    }

    private boolean hasChild(Long portalId) {
        return portalRepository.existsChild(portalId);
    }

    /**
     * 把传入的非空字段覆盖到既有实体上。
     * 显式逐字段列举而非反射拷贝：反射会漏掉新增字段，而漏掉的表现是
     「新加的字段在编辑页保存后没保存上」，这种 bug 极难从代码上看出来。
     */
    private void mergeForUpdate(FeRsvPortal target, FeRsvPortal source) {
        target.setCode(keep(target.getCode(), source.getCode()));
        target.setName(keep(target.getName(), source.getName()));
        target.setBizForm(keep(target.getBizForm(), source.getBizForm()));
        // parentId 允许显式置空（把子门户提升为顶级），故不能用 keep 的非空语义
        target.setParentId(source.getParentId() != null ? source.getParentId() : target.getParentId());
        target.setPortalKey(keep(target.getPortalKey(), source.getPortalKey()));
        target.setSiteName(keep(target.getSiteName(), source.getSiteName()));
        target.setSiteSubtitle(keep(target.getSiteSubtitle(), source.getSiteSubtitle()));
        target.setLogoUrl(keep(target.getLogoUrl(), source.getLogoUrl()));
        target.setLogoDarkUrl(keep(target.getLogoDarkUrl(), source.getLogoDarkUrl()));
        target.setFaviconUrl(keep(target.getFaviconUrl(), source.getFaviconUrl()));
        target.setBrandColor(keep(target.getBrandColor(), source.getBrandColor()));
        target.setAccentColor(keep(target.getAccentColor(), source.getAccentColor()));
        target.setColorTokens(keep(target.getColorTokens(), source.getColorTokens()));
        target.setThemeMode(keep(target.getThemeMode(), source.getThemeMode()));
        target.setFontFamily(keep(target.getFontFamily(), source.getFontFamily()));
        target.setRadiusStyle(keep(target.getRadiusStyle(), source.getRadiusStyle()));
        target.setDensity(keep(target.getDensity(), source.getDensity()));
        target.setLoginBgUrl(keep(target.getLoginBgUrl(), source.getLoginBgUrl()));
        target.setLoginDisplayMode(keep(target.getLoginDisplayMode(), source.getLoginDisplayMode()));
        target.setWelcomeText(keep(target.getWelcomeText(), source.getWelcomeText()));
        target.setTermsText(keep(target.getTermsText(), source.getTermsText()));
        target.setShowPowerBy(keep(target.getShowPowerBy(), source.getShowPowerBy()));
        target.setHeroTitle(keep(target.getHeroTitle(), source.getHeroTitle()));
        target.setHeroSubtitle(keep(target.getHeroSubtitle(), source.getHeroSubtitle()));
        target.setBannerUrls(keep(target.getBannerUrls(), source.getBannerUrls()));
        target.setNoticeText(keep(target.getNoticeText(), source.getNoticeText()));
        target.setNavLabels(keep(target.getNavLabels(), source.getNavLabels()));
        target.setActionLabels(keep(target.getActionLabels(), source.getActionLabels()));
        target.setStatusLabels(keep(target.getStatusLabels(), source.getStatusLabels()));
        target.setQuickEntries(keep(target.getQuickEntries(), source.getQuickEntries()));
        target.setLayoutBlocks(keep(target.getLayoutBlocks(), source.getLayoutBlocks()));
        target.setNotifySenderName(keep(target.getNotifySenderName(), source.getNotifySenderName()));
        target.setNotifyFooter(keep(target.getNotifyFooter(), source.getNotifyFooter()));
        target.setSmsSign(keep(target.getSmsSign(), source.getSmsSign()));
        target.setFeatureFlags(keep(target.getFeatureFlags(), source.getFeatureFlags()));
        target.setDefaultConfig(keep(target.getDefaultConfig(), source.getDefaultConfig()));
        target.setStatus(keep(target.getStatus(), source.getStatus()));
        target.setRemark(keep(target.getRemark(), source.getRemark()));
    }

    /** source 为 null 或空白时保留原值，否则用新值 */
    private static <T> T keep(T current, T incoming) {
        if (incoming == null) {
            return current;
        }
        if (incoming instanceof String s && StringUtils.isBlank(s)) {
            return current;
        }
        return incoming;
    }

    /** 字符串按「非空白」判空，其余非 null 即算有值 */
    private static boolean isFilled(Object value) {
        return value instanceof String s ? StringUtils.isNotBlank(s) : value != null;
    }
}

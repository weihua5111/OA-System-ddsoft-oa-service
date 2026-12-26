package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import org.flowengine.studio.domain.repository.StudioTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261216-chenweihua-Studio 本地模板应用服务（DDD Application 层）。
 *
 * <p>模板是租户级资产：不归属项目，因此不做项目归属校验（与组件/页面不同）。
 * 来源信息一律由本层按「本实例另存」写死，不接受前端传入 ——
 * 市场来源的模板只能由市场连接器的安装器写入。</p>
 */
@RequiredArgsConstructor
@Service
public class StudioTemplateApplicationService {

    private final StudioTemplateRepository studioTemplateRepository;

    /** 名称长度上限，与建表语句的 VARCHAR(200) 对齐 */
    private static final int MAX_NAME_LENGTH = 200;

    /** 描述与封面的长度上限，与建表语句的 VARCHAR(500) 对齐 */
    private static final int MAX_TEXT_LENGTH = 500;

    /**
     * 模板内容字符数上限。
     *
     * <p>与前端 pack.ts 的 MAX_CONTENT_CHARS 同值：前端序列化后先自卡，这里是落库前的最后一道闸，
     * 超限直接拒绝，避免单行 TEXT 撑爆列表查询。</p>
     */
    private static final int MAX_CONTENT_CHARS = 1_400_000;

    /** 查询可用模板列表 */
    public List<StudioTemplate> selectList(String scope, String keyword) {
        return studioTemplateRepository.selectList(scope, keyword);
    }

    /**
     * 另存为模板。
     *
     * @param entity 模板（只取名称 / 范围 / 描述 / 封面 / 内容，其余字段由本层写死）
     * @return 落库后的完整模板（含雪花 ID）
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioTemplate insert(StudioTemplate entity) {
        if (entity == null) {
            throw new ServiceException("模板内容不能为空");
        }
        validate(entity);
        // 主键由持久化侧生成：前端传什么 id 都不采纳，避免客户端指定主键撞已有行
        entity.setId(null);
        // 前端可选字段可能是 null：落成空串，返回体与列表口径一致（列表读出来是空串而非 null）
        entity.setDescription(entity.getDescription() == null ? "" : entity.getDescription());
        entity.setCover(entity.getCover() == null ? "" : entity.getCover());
        entity.setSource("local");
        entity.setStatus("active");
        entity.setItemId("");
        entity.setVersion("");
        entity.setLatestVersion("");
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(entity.getCreateTime());
        studioTemplateRepository.insert(entity);
        return entity;
    }

    /**
     * 批量删除模板。
     *
     * <p>物理删行：模板是副本，删除不影响已经插入到页面的内容（页面 content 里是节点副本）。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的模板");
        }
        studioTemplateRepository.deleteByIds(ids);
    }

    @Transactional(rollbackFor = Exception.class)
    public StudioTemplate createOwned(String tenantId, Long userId, boolean admin, String name, String scope,
                                      String description, String cover, String content) {
        requireIdentity(tenantId, userId, "StudioTemplateApplicationService.createOwned");
        StudioTemplate entity = new StudioTemplate()
                .setName(name == null ? null : name.trim())
                .setScope(scope == null ? null : scope.trim())
                .setDescription(description == null ? "" : description)
                .setCover(cover == null ? "" : cover)
                .setContent(content);
        validate(entity);
        entity.setSource("local");
        entity.setStatus("active");
        entity.setItemId("");
        entity.setVersion("");
        entity.setLatestVersion("");
        entity.setCreateBy(String.valueOf(userId));
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(entity.getCreateTime());
        studioTemplateRepository.insert(entity);
        return entity;
    }

    /**
     * 显式身份批量删除模板；任一模板不存在时不执行删除，避免部分成功。
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteOwned(String tenantId, Long userId, boolean admin, List<Long> ids) {
        requireIdentity(tenantId, userId, "StudioTemplateApplicationService.deleteOwned");
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的模板");
        }
        List<Long> distinct = ids.stream().distinct().toList();
        List<StudioTemplate> templates = studioTemplateRepository.selectByIds(distinct);
        if (templates == null || templates.size() != distinct.size()) {
            throw new ServiceException("部分模板不存在或已被删除");
        }
        int rows = studioTemplateRepository.deleteByIds(distinct);
        if (rows == 0) {
            throw new ServiceException("模板不存在或已被删除");
        }
        return rows;
    }

    private static void requireIdentity(String tenantId, Long userId, String action) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, action);
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    /** 参数校验 */
    private void validate(StudioTemplate entity) {
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("模板名称不能为空");
        }
        if (entity.getName().length() > MAX_NAME_LENGTH) {
            throw new ServiceException("模板名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        String scope = entity.getScope();
        if (!"page".equals(scope) && !"component".equals(scope)) {
            throw new ServiceException("模板范围只能是 page 或 component");
        }
        if (StringUtils.isBlank(entity.getContent())) {
            throw new ServiceException("模板内容不能为空");
        }
        if (entity.getContent().length() > MAX_CONTENT_CHARS) {
            throw new ServiceException("模板内容超过上限（" + MAX_CONTENT_CHARS + " 字符），请精简后再另存");
        }
        if (entity.getDescription() != null && entity.getDescription().length() > MAX_TEXT_LENGTH) {
            throw new ServiceException("模板描述不能超过 " + MAX_TEXT_LENGTH + " 个字符");
        }
        if (entity.getCover() != null && entity.getCover().length() > MAX_TEXT_LENGTH) {
            throw new ServiceException("模板封面地址不能超过 " + MAX_TEXT_LENGTH + " 个字符");
        }
    }
}

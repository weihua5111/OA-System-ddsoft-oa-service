package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvResourceTag;
import org.flowengine.reservation.domain.repository.FeRsvResourceTagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 资源标签应用服务。
 * 20261007-chenweihua：P2 需要资源标签支撑派单能力匹配（skill/region/level），
 * 此前只有 DDL 没有仓储与接口。
 * 标签与资源同生命周期：保存即对某资源全量替换（先删后插，事务内），
 * 避免逐条增删造成半套标签的中间态。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResourceTagApplicationService {

    private final FeRsvResourceTagRepository tagRepository;

    /**
     * 列出某资源的全部标签。
     *
     * @param resourceId 资源主键
     * @return 标签列表
     */
    public List<FeRsvResourceTag> listByResource(Long resourceId) {
        if (resourceId == null) {
            throw new ServiceException("资源主键不能为空");
        }
        return tagRepository.listByResourceId(resourceId);
    }

    /**
     * 按标签类型+值反查资源标签（派单能力匹配入口）。
     *
     * @param tagType  标签类型
     * @param tagValue 标签值
     * @return 匹配的标签行
     */
    public List<FeRsvResourceTag> listByPair(String tagType, String tagValue) {
        if (StringUtils.isBlank(tagType) || StringUtils.isBlank(tagValue)) {
            throw new ServiceException("标签类型与标签值不能为空");
        }
        return tagRepository.listByPair(tagType.trim(), tagValue.trim());
    }

    /**
     * 全量替换某资源的标签：先删后插，事务内完成，保证不出现半套标签。
     *
     * @param resourceId 资源主键
     * @param tags       新标签集合
     */
    @Transactional(rollbackFor = Exception.class)
    public void replaceByResource(Long resourceId, List<FeRsvResourceTag> tags) {
        if (resourceId == null) {
            throw new ServiceException("资源主键不能为空");
        }
        tagRepository.deleteByResourceId(resourceId);
        if (tags == null || tags.isEmpty()) {
            log.info("20261007-chenweihua：资源标签清空 resourceId={}", resourceId);
            return;
        }
        int idx = 0;
        for (FeRsvResourceTag tag : tags) {
            if (StringUtils.isBlank(tag.getTagType()) || StringUtils.isBlank(tag.getTagValue())) {
                throw new ServiceException("第 " + (idx + 1) + " 条标签的类型或值不能为空");
            }
            if (tag.getTagValue().length() > 64) {
                throw new ServiceException("标签值超过 64 字符上限：" + tag.getTagValue());
            }
            tag.setId(null);
            tag.setResourceId(resourceId);
            tagRepository.insert(tag);
            idx++;
        }
    }

    /**
     * 删除单个标签。
     *
     * @param id 标签主键
     */
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("标签主键不能为空");
        }
        tagRepository.deleteById(id);
    }
}
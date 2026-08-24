package org.flowengine.application.business.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessConfigPO;
import org.flowengine.business.domain.po.FeBusinessConfigCategoryPO;
import org.flowengine.application.business.domain.vo.BusinessConfigCategoryVO;
import org.flowengine.application.business.domain.vo.BusinessConfigCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigQueryDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigVO;
import org.flowengine.application.business.domain.vo.DictDTO;
import org.flowengine.application.business.domain.vo.PageVO;
import org.flowengine.business.domain.repository.BusinessConfigRepository;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.security.SecurityContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 业务配置服务实现（CRUD核心功能）
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessConfigAppService {

    private final BusinessConfigRepository configRepository;
    private final BusinessConfigConverter converter;

    /**
     * 查询业务配置列表
     */
    public PageVO<BusinessConfigVO> listConfigs(BusinessConfigQueryDTO query) {
        log.info("查询业务配置列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        Page<FeBusinessConfigPO> page = new Page<>(query.getPageNo(), query.getPageSize());
        FeBusinessConfigPO dto = converter.toConfigPO(query);
        IPage<FeBusinessConfigPO> pageResult = configRepository.selectConfigPage(page, dto);

        List<BusinessConfigVO> list = pageResult.getRecords().stream()
                .map(this::convertConfigToVO)
                .collect(Collectors.toList());

        return PageVO.of(query.getPageNo(), query.getPageSize(), pageResult.getTotal(), list);
    }

    /**
     * 获取业务配置详情
     */
    public BusinessConfigVO getConfigDetail(Long id) {
        log.info("获取业务配置详情: id={}", id);

        FeBusinessConfigPO po = configRepository.selectConfigById(id);
        if (po == null) {
            throw new BusinessException("业务配置不存在");
        }

        BusinessConfigVO vo = convertConfigToVO(po);

        if (po.getCategoryId() != null) {
            FeBusinessConfigCategoryPO category = configRepository.selectCategoryById(po.getCategoryId());
            if (category != null) {
                vo.setCategoryName(category.getCategoryName());
            }
        }

        return vo;
    }

    /**
     * 创建业务配置
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createConfig(BusinessConfigCreateDTO dto) {
        log.info("创建业务配置: configCode={}, configName={}", dto.getConfigCode(), dto.getConfigName());

        FeBusinessConfigPO existPo = configRepository.selectConfigByCode(dto.getConfigCode());
        if (existPo != null) {
            throw new BusinessException("配置编码已存在");
        }

        FeBusinessConfigPO po = converter.toConfigPO(dto);
        po.setEnabled(dto.getStatus() != null && dto.getStatus() == 1);
        po.setIsSystem(false);
        po.setCreateBy(SecurityContext.getCurrentUserName());
        po.setCreateTime(java.time.LocalDateTime.now());

        configRepository.insert(po);

        log.info("创建业务配置成功: id={}", po.getId());
        return po.getId();
    }

    /**
     * 更新业务配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateConfig(BusinessConfigUpdateDTO dto) {
        log.info("更新业务配置: id={}", dto.getId());

        FeBusinessConfigPO po = configRepository.selectConfigById(dto.getId());
        if (po == null) {
            throw new BusinessException("业务配置不存在");
        }
        if (Boolean.TRUE.equals(po.getIsSystem())) {
            throw new BusinessException("系统内置配置不允许修改");
        }

        converter.toConfigPO(dto, po);
        if (dto.getStatus() != null) {
            po.setEnabled(dto.getStatus() == 1);
        }
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(java.time.LocalDateTime.now());

        configRepository.updateById(po);

        log.info("更新业务配置成功: id={}", dto.getId());
    }

    /**
     * 删除业务配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(Long id) {
        log.info("删除业务配置: id={}", id);

        FeBusinessConfigPO po = configRepository.selectConfigById(id);
        if (po == null) {
            throw new BusinessException("业务配置不存在");
        }
        if (Boolean.TRUE.equals(po.getIsSystem())) {
            throw new BusinessException("系统内置配置不允许删除");
        }

        configRepository.deleteById(id);

        log.info("删除业务配置成功: id={}", id);
    }

    /**
     * 批量删除业务配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteConfigs(String ids) {
        log.info("批量删除业务配置: ids={}", ids);

        if (StrUtil.isBlank(ids)) {
            throw new BusinessException("删除ID不能为空");
        }

        List<Long> idList = parseLongList(ids);
        if (idList.isEmpty()) {
            throw new BusinessException("删除ID格式错误");
        }

        List<FeBusinessConfigPO> configs = configRepository.selectByIds(idList);
        if (configs.stream().anyMatch(c -> Boolean.TRUE.equals(c.getIsSystem()))) {
            throw new BusinessException("系统内置配置不允许删除");
        }

        configRepository.deleteBatchIds(idList);

        log.info("批量删除业务配置成功: count={}", idList.size());
    }

    /**
     * 更新业务配置状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateConfigStatus(Long id, Integer status) {
        log.info("更新业务配置状态: id={}, status={}", id, status);

        FeBusinessConfigPO po = new FeBusinessConfigPO();
        po.setId(id);
        po.setEnabled(status == 1);
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(java.time.LocalDateTime.now());

        configRepository.updateById(po);

        log.info("更新业务配置状态成功: id={}, status={}", id, status);
    }

    /**
     * 获取配置类型字典
     */
    public List<DictDTO> getConfigTypeDict() {
        List<DictDTO> dict = new ArrayList<>();

        for (String[] pair : List.of(
                new String[]{"键值对", "KEY-VALUE"},
                new String[]{"JSON", "JSON"},
                new String[]{"XML", "XML"},
                new String[]{"文本", "TEXT"},
                new String[]{"数字", "NUMBER"},
                new String[]{"布尔", "BOOLEAN"}
        )) {
            DictDTO item = new DictDTO();
            item.setLabel(pair[0]);
            item.setValue(pair[1]);
            item.setCode("config_type");
            dict.add(item);
        }

        return dict;
    }

    /**
     * 转换配置实体为VO
     */
    BusinessConfigVO convertConfigToVO(FeBusinessConfigPO po) {
        BusinessConfigVO vo = converter.toConfigVO(po);
        vo.setStatus(po.getEnabled() != null && po.getEnabled() ? 1 : 0);
        vo.setExportable(1);
        return vo;
    }

    private List<Long> parseLongList(String str) {
        if (str == null || str.isBlank()) {
            return new ArrayList<>();
        }
        try {
            com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return objectMapper.readValue(str, new com.fasterxml.jackson.core.type.TypeReference<List<Long>>() {});
        } catch (Exception e) {
            log.warn("解析Long列表失败: {}", str, e);
            return new ArrayList<>();
        }
    }
}
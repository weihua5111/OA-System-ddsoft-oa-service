package org.flowengine.avue.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.avue.domain.repository.AvueConfigRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.model.common.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Avue 配置应用服务（DDD Application 层）
 * <p>
 * 编排领域对象与仓储，提供 CRUD 业务能力。
 * 职责单一：仅负责配置管理的数据流转，不含跨域逻辑。
 *
 */
@RequiredArgsConstructor
@Service
public class AvueConfigApplicationService {

    private final AvueConfigRepository avueConfigRepository;

    /**
     * 列表分页上限
     * <p>
     * pageSize 由客户端直传且此前不设上限，一个 pageSize=100000 的请求就能
     * 把整表拉进内存。取 1000 是为了不打断超级表单下拉的既有取数（前端固定传 999）。
     */
    private static final int MAX_PAGE_SIZE = 1000;

    /** 与 avue_config.config_name varchar(100) 对齐：超长会被 PostgreSQL 以 22001 拒绝，前端只看到 500 */
    private static final int CONFIG_NAME_MAX_LENGTH = 100;

    /** 与 avue_config.config_desc varchar(500) 对齐 */
    private static final int CONFIG_DESC_MAX_LENGTH = 500;

    /**
     * option_json 是 text 列，数据库不会拦长度，只能由应用层设策略上限。
     * 1 MiB 是现存最大配置（954 字节）的千倍量级，既能挡住异常入参，又不至于误伤真实配置。
     */
    private static final int OPTION_JSON_MAX_LENGTH = 1024 * 1024;

    /** status 在库里是 char(1)，业务上只有这两个值 */
    private static final Set<String> ALLOWED_STATUS = Set.of("0", "1");

    /**
     * 配置内容的结构校验器
     * <p>
     * 默认 readTree 解析完第一个对象就收手，"{}{}" 这类尾随垃圾会被判为合法，
     * 而它落库后配置器加载时照样解析失败。开启 FAIL_ON_TRAILING_TOKENS 让尾随内容也报错。
     */
    private static final ObjectMapper OPTION_JSON_READER = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    /**
     * 分页查询配置列表
     *
     * @param pageNum    当前页码
     * @param pageSize   每页条数
     * @param configName 配置名称（模糊查询，可为空）
     * @param status     状态（可为空）
     * @return 分页结果
     */
    public IPage<AvueConfig> selectPage(Integer pageNum, Integer pageSize, String configName, String status) {
        // 分页入参一律收敛到合法区间，负数/0/超大值都退回默认或上限
        int safePageNum = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int safePageSize = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        // M4 avue 批：端口纯化后此处按原口径重建 IPage（TableDataInfo 只取 rows/total，契约不变）
        PageResult<AvueConfig> pr = avueConfigRepository.selectPage(safePageNum, safePageSize, configName, status);
        Page<AvueConfig> result = new Page<>(safePageNum, safePageSize);
        result.setTotal(pr.getTotal());
        result.setRecords(pr.getRows());
        return result;
    }

    /**
     * 根据ID查询配置详情
     */
    public AvueConfig selectById(Long id) {
        AvueConfig config = avueConfigRepository.selectById(id);
        if (config == null) {
            throw new ServiceException("配置不存在或已被删除");
        }
        return config;
    }

    /**
     * 新增配置
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(AvueConfig entity) {
        validateConfig(entity.getConfigName(), entity.getConfigDesc(), entity.getStatus(), entity.getOptionJson());
        // 使用 getUserIdStr() 避免 String.valueOf(null) 产生 "null" 字符串
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        // 显式给初值：不依赖数据库 DEFAULT，实体与库里的值保持一致，后续比较才有意义
        entity.setVersion(0);
        avueConfigRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 修改配置（增量更新 + 乐观锁）
     * <p>
     * 改为条件更新并回传新版本号——配置是整份覆盖式保存，没有版本校验时
     * 后写者会静默覆盖他人刚存的 option，两边都提示"保存成功"；同时只把前端提交过的列写库，
     * 避免"只改名称"也把 option_json 大字段整块重写一遍。
     *
     * @param entity 入参；id 必填，configName/configDesc/optionJson/status 为空表示不修改该字段
     * @return 更新后的版本号
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer update(AvueConfig entity) {
        if (entity.getId() == null) {
            throw new ServiceException("配置ID不能为空");
        }
        // 读旧值：既要拿未提交字段的旧值做整体校验，也要算出更新后的版本号
        AvueConfig existing = avueConfigRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("配置不存在或已被删除");
        }
        // 只把真正提交的字段组成 patch，其余留 null，仓储层据此跳过对应列
        AvueConfig patch = new AvueConfig();
        patch.setId(existing.getId());
        patch.setConfigName(StringUtils.isNotBlank(entity.getConfigName()) ? entity.getConfigName() : null);
        patch.setConfigDesc(StringUtils.isNotBlank(entity.getConfigDesc()) ? entity.getConfigDesc() : null);
        patch.setOptionJson(StringUtils.isNotBlank(entity.getOptionJson()) ? entity.getOptionJson() : null);
        patch.setStatus(StringUtils.isNotBlank(entity.getStatus()) ? entity.getStatus() : null);
        // 校验合并后的完整视图：只校验入参的话，未提交的 optionJson 是库里旧值，等于没校验
        validateConfig(
                patch.getConfigName() != null ? patch.getConfigName() : existing.getConfigName(),
                patch.getConfigDesc() != null ? patch.getConfigDesc() : existing.getConfigDesc(),
                patch.getStatus() != null ? patch.getStatus() : existing.getStatus(),
                patch.getOptionJson() != null ? patch.getOptionJson() : existing.getOptionJson());
        // 使用 getUserIdStr() 避免 String.valueOf(null) 产生 "null" 字符串
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());

        int currentVersion = entity.getVersion() != null ? entity.getVersion()
                : (existing.getVersion() != null ? existing.getVersion() : 0);
        int rows = avueConfigRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            // 带了版本号却命中 0 行 = 别人在此期间改过（或已被删），本次不应覆盖
            if (entity.getVersion() != null) {
                throw new ServiceException("配置已被其他人修改，请重新加载后再保存", 409);
            }
            throw new ServiceException("配置不存在或已被删除");
        }
        return currentVersion + 1;
    }

    /**
     * 批量删除配置（逻辑删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的配置");
        }
        avueConfigRepository.deleteByIds(ids);
    }

    /**
     * 校验配置参数
     * <p>
     * 原实现只判非空，三类脏数据因此能一路落库——
     * 超长名称/描述被 PostgreSQL 以 22001 拒绝，前端只看到 500 且不知道是哪个字段；
     * option_json 不是合法 JSON 时，配置器下次打开整页解析失败且无法自救；
     * status 可写任意字符，绕过"0正常/1停用"的语义。
     */
    private void validateConfig(String configName, String configDesc, String status, String optionJson) {
        if (StringUtils.isBlank(configName)) {
            throw new ServiceException("配置名称不能为空");
        }
        // 用字符串拼接而非 ServiceException 的 {} 占位符重载：后者与 (String, Integer code) 构造器
        // 在只传一个数字实参时会命中 code 版，消息里的 {} 永远不会被替换
        if (configName.length() > CONFIG_NAME_MAX_LENGTH) {
            throw new ServiceException("配置名称过长，最多 " + CONFIG_NAME_MAX_LENGTH + " 个字符");
        }
        if (configDesc != null && configDesc.length() > CONFIG_DESC_MAX_LENGTH) {
            throw new ServiceException("配置描述过长，最多 " + CONFIG_DESC_MAX_LENGTH + " 个字符");
        }
        if (status != null && !ALLOWED_STATUS.contains(status)) {
            throw new ServiceException("状态只能是 0（正常）或 1（停用）");
        }
        if (StringUtils.isBlank(optionJson)) {
            throw new ServiceException("配置内容不能为空");
        }
        if (optionJson.length() > OPTION_JSON_MAX_LENGTH) {
            throw new ServiceException("配置内容过大，上限 " + OPTION_JSON_MAX_LENGTH + " 个字符");
        }
        try {
            JsonNode root = OPTION_JSON_READER.readTree(optionJson);
            if (root == null || !root.isObject()) {
                throw new ServiceException("配置内容必须是 JSON 对象，形如 {\"column\":[...]}");
            }
        } catch (IOException e) {
            throw new ServiceException("配置内容不是合法的 JSON，请检查是否被截断或手工改坏");
        }
    }
}

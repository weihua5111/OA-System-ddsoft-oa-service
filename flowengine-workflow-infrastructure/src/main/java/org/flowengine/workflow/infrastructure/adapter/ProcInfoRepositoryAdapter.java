package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程定义信息仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将领域模型 ProcInfo 与持久化对象 ProcInfoPO 互转，
 * 通过 ProcInfoMapper 操作 fe_wf_proc_info 表。
 *
 * @update  新增 searchByKeyword（全局搜索），把 MP Wrapper 收进 infrastructure
 */
@Component
@RequiredArgsConstructor
public class ProcInfoRepositoryAdapter implements ProcInfoRepository {

    private final ProcInfoMapper procInfoMapper;

    @Override
    public int insert(ProcInfo procInfo) {
        return procInfoMapper.insert(toPO(procInfo));
    }

    @Override
    public int clearLatest(String modelKey) {
        return procInfoMapper.clearLatest(modelKey);
    }

    @Override
    public int logicDeleteByModelKey(String modelKey) {
        return procInfoMapper.logicDeleteByModelKey(modelKey);
    }

    @Override
    public int restoreByModelKey(String modelKey) {
        return procInfoMapper.restoreByModelKey(modelKey);
    }

    @Override
    public int deleteByModelKey(String modelKey) {
        return procInfoMapper.deleteByModelKey(modelKey);
    }

    /**
     * 全局搜索：按关键词模糊搜索流程定义。
     * <p>
     * 2：条件逐条等价于原 GlobalSearchApplicationService 里那段 Wrapper——
     * {@code eq(del_flag, 0) AND (name LIKE kw OR proc_key LIKE kw) ORDER BY id DESC LIMIT n}。
     * Wrapper 只能出现在 infrastructure：它要引用 {@code ProcInfoPO::getName} 这类 PO 方法引用，
     * 而 PO 不允许越过基础设施层。
     */
    @Override
    public List<ProcInfo> searchByKeyword(String keyword, int limit) {
        LambdaQueryWrapper<ProcInfoPO> wrapper = new LambdaQueryWrapper<ProcInfoPO>()
            .eq(ProcInfoPO::getDelFlag, 0)
            .and(w -> w.like(ProcInfoPO::getName, keyword).or().like(ProcInfoPO::getProcKey, keyword))
            .orderByDesc(ProcInfoPO::getId)
            .last("LIMIT " + limit);
        List<ProcInfoPO> poList = procInfoMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    /**
     * 查询所有未删除的流程定义（分类树场景）。
     * <p>
     * 2 第 6 批：原 ProcessCategoryTreeService 直连
     * {@code procInfoMapper.selectAllActive}，自定义 SQL 原样转发，不加条件。
     */
    @Override
    public List<ProcInfo> findAllActive() {
        List<ProcInfoPO> poList = procInfoMapper.selectAllActive();
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    /**
     * 持久化对象转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private ProcInfo toDomain(ProcInfoPO po) {
        if (po == null) {
            return null;
        }
        ProcInfo domain = new ProcInfo();
        domain.setId(po.getId());
        domain.setProcId(po.getProcId());
        domain.setProcKey(po.getProcKey());
        domain.setVersion(po.getVersion());
        domain.setProcVersion(po.getProcVersion());
        domain.setName(po.getName());
        domain.setCateid(po.getCateid());
        domain.setModelid(po.getModelid());
        domain.setDeployid(po.getDeployid());
        domain.setStepid(po.getStepid());
        domain.setFormid(po.getFormid());
        domain.setFrmver(po.getFrmver());
        domain.setCreator(po.getCreator());
        domain.setCreatime(po.getCreatime());
        domain.setDescription(po.getDescription());
        domain.setLatest(po.getLatest());
        domain.setStatus(po.getStatus());
        domain.setDelFlag(po.getDelFlag());
        // 第九批补齐 7 个界面配置列（ProcInfoPO 全 25 字段对齐）：
        // 整行读改写路径要求非 null 字段写回口径与旧 PO 直连一致。
        domain.setStartFlowAppButton(po.getStartFlowAppButton());
        domain.setIsDisplay(po.getIsDisplay());
        domain.setFlowAppButton(po.getFlowAppButton());
        domain.setCustomButton(po.getCustomButton());
        domain.setHeadPosition(po.getHeadPosition());
        domain.setUpAndDownSpacing(po.getUpAndDownSpacing());
        domain.setOriginalAngle(po.getOriginalAngle());
        return domain;
    }

    /**
     * 领域模型转持久化对象
     */
    private static ProcInfoPO toPO(ProcInfo domain) {
        if (domain == null) {
            return null;
        }
        ProcInfoPO po = new ProcInfoPO();
        po.setId(domain.getId());
        po.setProcId(domain.getProcId());
        po.setProcKey(domain.getProcKey());
        po.setVersion(domain.getVersion());
        po.setProcVersion(domain.getProcVersion());
        po.setName(domain.getName());
        po.setCateid(domain.getCateid());
        po.setModelid(domain.getModelid());
        po.setDeployid(domain.getDeployid());
        po.setStepid(domain.getStepid());
        po.setFormid(domain.getFormid());
        po.setFrmver(domain.getFrmver());
        po.setCreator(domain.getCreator());
        po.setCreatime(domain.getCreatime());
        po.setDescription(domain.getDescription());
        po.setLatest(domain.getLatest());
        po.setStatus(domain.getStatus());
        po.setDelFlag(domain.getDelFlag());
        // 第九批补齐 7 个界面配置列（与 toDomain 对称）。既有 insert 调用方
        // 从不设置这些字段（null 不进 SET），行为零变化。
        po.setStartFlowAppButton(domain.getStartFlowAppButton());
        po.setIsDisplay(domain.getIsDisplay());
        po.setFlowAppButton(domain.getFlowAppButton());
        po.setCustomButton(domain.getCustomButton());
        po.setHeadPosition(domain.getHeadPosition());
        po.setUpAndDownSpacing(domain.getUpAndDownSpacing());
        po.setOriginalAngle(domain.getOriginalAngle());
        return po;
    }

    // ==================== AD-002 第五批新增（ProcessDefinitionApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转发（WHERE cateid + del_flag=0 ORDER BY id DESC）。 */
    @Override
    public List<ProcInfo> findByCateid(Long cateid) {
        List<ProcInfoPO> poList = procInfoMapper.selectByCateid(cateid);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    /** {@inheritDoc} 自定义 SQL 原样转发（WHERE proc_id + del_flag=0 LIMIT 1），未命中返回 null。 */
    @Override
    public ProcInfo findByProcId(String procId) {
        return toDomain(procInfoMapper.selectByProcId(procId));
    }

    /** {@inheritDoc} 自定义 SQL 原样转发（WHERE key + del_flag=0 ORDER BY version DESC LIMIT 1）。 */
    @Override
    public ProcInfo findLatestByKey(String key) {
        return toDomain(procInfoMapper.selectLatestByKey(key));
    }

    /** {@inheritDoc} 自定义 SQL 原样转发（WHERE key ORDER BY version DESC，无 del_flag 过滤）。 */
    @Override
    public List<ProcInfo> findByKey(String key) {
        List<ProcInfoPO> poList = procInfoMapper.selectByKey(key);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} selectAllByModelKey 自定义 SQL 原样转交，逐字段转换（null 列表返回空列表）。 */
    @Override
    public List<ProcInfo> findAllByModelKey(String modelKey) {
        List<ProcInfoPO> poList = procInfoMapper.selectAllByModelKey(modelKey);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    /** {@inheritDoc} 八参原样转交 XML SQL，影响行数不做加工。 */
    @Override
    public int updateProcInstConfig(String procId, Integer startFlowAppButton, Integer isDisplay,
                                    String flowAppButton, String customButton, String headPosition,
                                    String upAndDownSpacing, String originalAngle) {
        return procInfoMapper.updateProcInstConfig(procId, startFlowAppButton, isDisplay, flowAppButton,
                customButton, headPosition, upAndDownSpacing, originalAngle);
    }

    // ==================== AD-002 第九批新增（ExternalUse/FlowableModelEditor 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转发（WHERE modelid + del_flag=0 ORDER BY version DESC LIMIT 1），未命中返回 null。 */
    @Override
    public ProcInfo findLatestByModelId(String modelId) {
        return toDomain(procInfoMapper.selectLatestByModelId(modelId));
    }

    /** {@inheritDoc} MP updateById 语义原样转发（仅更新非 null 字段），全 25 字段转换。 */
    @Override
    public int updateById(ProcInfo procInfo) {
        return procInfoMapper.updateById(toPO(procInfo));
    }
}

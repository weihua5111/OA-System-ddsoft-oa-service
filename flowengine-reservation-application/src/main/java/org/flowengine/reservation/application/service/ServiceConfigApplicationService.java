package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.enums.ServiceTypeEnum;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * 服务与规则配置应用服务。
 * 20261007-chenweihua：把「服务主档 + 服务规则 + 派单规则」三张表的用例编排收在一处，
 * 因为它们同属一次配置动作的产物——后台保存服务时通常同时保存它的规则，
 * 分成三个服务会让调用方自己保证顺序与事务，反而更容易漏。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceConfigApplicationService {

    private final FeRsvServiceRepository serviceRepository;
    private final FeRsvServiceRuleRepository ruleRepository;

    /** 服务状态：草稿 */
    private static final String STATUS_DRAFT = "draft";
    /** 服务状态：已发布 */
    private static final String STATUS_PUBLISHED = "published";
    /** 逻辑删除标记：未删除 */
    private static final String NOT_DELETED = "0";
    /** 顶级服务的 parent_id（P2-6 服务树），与 DDL DEFAULT 0 对齐 */
    private static final Long ROOT_PARENT_ID = 0L;
    /** 分类路径分隔符 */
    private static final String PATH_SEP = "/";
    /** 祖先链遍历上限：数据成环时不能让请求挂死，宁可报业务错也不能死循环 */
    private static final int MAX_ANCESTOR_DEPTH = 64;

    // ===== 查询 =====

    /**
     * 按主键取服务。
     *
     * @param id 服务主键
     * @return 服务实体，不存在返回 null
     */
    public FeRsvService getById(Long id) {
        return serviceRepository.selectById(id);
    }

    /**
     * 按编码取服务。
     *
     * @param code 服务编码
     * @return 服务实体，不存在返回 null
     */
    public FeRsvService getByCode(String code) {
        return serviceRepository.selectByCode(code);
    }

    /**
     * 列出某场景下已发布的服务，供前台选服务用。
     *
     * @param sceneId 场景主键
     * @return 服务列表
     */
    public List<FeRsvService> listPublished(Long sceneId) {
        return serviceRepository.listPublishedByScene(sceneId);
    }

    /**
     * 分页查服务。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param sceneId  场景主键，可空
     * @param bizForm  业务形态，可空
     * @param status   服务状态，可空
     * @param keyword  名称/编码模糊匹配，可空
     * @return 分页结果
     */
    public PageResultVO<FeRsvService> page(Integer pageNum, Integer pageSize, Long sceneId,
                                           String bizForm, String status, String keyword) {
        // 夹紧后再传：传超大值会一次性把整表拉进内存
        int page = safePageNum(pageNum);
        int size = safePageSize(pageSize);
        PageResult<FeRsvService> result = serviceRepository.selectPage(page, size,
                sceneId, bizForm, status, keyword);
        return PageResultVO.of(result.getRows(), result.getTotal(), page, size);
    }

    /**
     * 查某服务的全部规则。
     *
     * @param serviceId 服务主键
     * @return 规则列表
     */
    public List<FeRsvServiceRule> listRules(Long serviceId) {
        return ruleRepository.listByServiceId(serviceId);
    }

    /**
     * 解析某服务在某资源上实际生效的规则（资源级覆盖服务级）。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，可空
     * @return 生效规则，完全未配置时返回 null
     */
    public FeRsvServiceRule resolveRule(Long serviceId, Long resourceId) {
        return ruleRepository.resolveEffective(serviceId, resourceId);
    }

    // ===== 写入 =====

    /**
     * 新增服务。
     *
     * <p>编码重复时直接拒绝而不是让 DB 唯一索引报错：
     * 唯一索引的报错信息对使用者无意义，而「编码已被占用」能让人立刻知道要改什么。
     *
     * @param service 服务实体
     * @return 新服务主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(FeRsvService service) {
        if (StringUtils.isBlank(service.getCode())) {
            throw new ServiceException("服务编码不能为空");
        }
        if (serviceRepository.existsByCode(service.getCode(), null)) {
            throw new ServiceException("服务编码已存在：" + service.getCode());
        }
        applyDefaults(service);
        // P1-6b：service_type 白名单 fail-closed 校验（applyDefaults 已保证非空，
        // 显式传入的非法值在此被拒绝，绝不静默入库存出脏数据）
        ServiceTypeEnum.requireValid(service.getServiceType());
        service.setCreateTime(LocalDateTime.now());
        service.setUpdateTime(LocalDateTime.now());
        serviceRepository.insert(service);
        // 路径要等主键生成后才能拼，所以必然是先插后补一条路径更新。
        // 两句话而不是一句：ASSIGN_ID 的主键在插入瞬间才存在，
        // 想一句写完就得让应用层自己发号，那会把主键策略从数据库搬到应用里。
        service.setCategoryPath(buildCategoryPath(service.getParentId(), service.getId()));
        serviceRepository.update(pathOnly(service.getId(), service.getCategoryPath()));
        return service.getId();
    }

    /**
     * 修改服务。
     *
     * <p>改编码时排除自身：否则查到自己必然判重，服务编码将永远无法修改。
     *
     * @param service 服务实体，必须带 id
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FeRsvService service) {
        FeRsvService existing = requireExisting(service.getId());
        if (StringUtils.isBlank(service.getCode())) {
            throw new ServiceException("服务编码不能为空");
        }
        if (serviceRepository.existsByCode(service.getCode(), service.getId())) {
            throw new ServiceException("服务编码已存在：" + service.getCode());
        }
        // P1-6b：更新时只校验显式传入的 service_type；未传（部分字段更新）不校验，
        // 避免把「没动这个字段」误判成「非法值」（updateById 对 null 列静默跳过）
        if (service.getServiceType() != null) {
            ServiceTypeEnum.requireValid(service.getServiceType());
        }
        // 只在「显式改了父节点」时重算路径：部分字段更新不带上 parentId 是常态
        // （后台保存表单常只提交改动过的字段），此时若一并重算会把已有路径清成空。
        Long newParent = service.getParentId();
        if (newParent != null && !newParent.equals(normalizeParent(existing.getParentId()))) {
            assertNoCycle(service.getId(), newParent);
            service.setCategoryPath(buildCategoryPath(newParent, service.getId()));
        }
        service.setUpdateTime(LocalDateTime.now());
        serviceRepository.update(service);
    }

    /**
     * 删除服务。
     *
     * <p>先校验是否已有规则：有规则时直接删会留下指向空服务的孤儿规则，
     * 用户预约时命中这些规则会得到难以理解的错误。
     *
     * @param id 服务主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        requireExisting(id);
        // P2-6：有子服务时拒绝删除。父节点一删，子服务的 parent_id 指向已删记录，
        // 整棵子树在列表里消失却查不出原因——比删不掉更难排查。
        if (serviceRepository.existsChild(id)) {
            throw new ServiceException("该服务下仍有子服务，请先移除或改挂子服务");
        }
        if (ruleRepository.existsByServiceId(id)) {
            throw new ServiceException("该服务下仍有预约规则，请先删除规则");
        }
        serviceRepository.deleteById(id);
    }

    /**
     * 发布服务。
     *
     * <p>发布前必须有规则：没有规则的服务一旦上线，用户能看到却约不了，
     * 是最典型的「点了没反应」。
     *
     * @param id 服务主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        FeRsvService service = requireExisting(id);
        if (!ruleRepository.existsByServiceId(id)) {
            throw new ServiceException("服务尚未配置预约规则，无法发布");
        }
        FeRsvService update = new FeRsvService();
        update.setId(id);
        update.setStatus(STATUS_PUBLISHED);
        update.setUpdateTime(LocalDateTime.now());
        serviceRepository.update(update);
        log.info("20261007-chenweihua：服务发布 id={} name={}", id, service.getName());
    }

    /**
     * 下架服务。
     *
     * <p>不物理删除：已产生的订单仍需能查到服务名，否则历史订单会显示一片空白。
     *
     * @param id 服务主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void offline(Long id) {
        requireExisting(id);
        FeRsvService update = new FeRsvService();
        update.setId(id);
        update.setStatus("offline");
        update.setUpdateTime(LocalDateTime.now());
        serviceRepository.update(update);
    }

    // ===== 服务规则 =====

    /**
     * 新增或更新服务规则（按「服务 + 资源」判定是否同一条）。
     *
     * @param rule 规则实体
     * @return 规则主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveRule(FeRsvServiceRule rule) {
        requireExisting(rule.getServiceId());
        List<FeRsvServiceRule> existing = rule.getResourceId() == null
                ? ruleRepository.listByServiceId(rule.getServiceId())
                : ruleRepository.listByResourceId(rule.getServiceId(), rule.getResourceId());
        rule.setCreateTime(LocalDateTime.now());
        rule.setUpdateTime(LocalDateTime.now());
        // 已存在同一条则改为更新：后台保存规则是全量提交语义，
        // 若每次都 insert 会产生重复行，而重复规则谁生效要看数据库返回顺序，不可预期
        for (FeRsvServiceRule one : existing) {
            boolean sameResource = rule.getResourceId() == null
                    ? one.getResourceId() == null
                    : rule.getResourceId().equals(one.getResourceId());
            if (sameResource) {
                rule.setId(one.getId());
                ruleRepository.update(rule);
                return one.getId();
            }
        }
        ruleRepository.insert(rule);
        return rule.getId();
    }

    /**
     * 删除服务规则。
     *
     * @param id 规则主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteRule(Long id) {
        if (ruleRepository.selectById(id) == null) {
            throw new ServiceException("规则不存在或已删除");
        }
        ruleRepository.deleteById(id);
    }

    // ===== 内部方法 =====

    /**
     * 校验服务存在，取不到直接抛错。
     * 不返回 null 让上层继续——上层拿到 null 后往往在几百行之后才 NPE，
     * 那时的报错位置与真正的病因无关。
     */
    /**
     * 列出服务树（P2-6）。
     *
     * <p>返回平铺列表而非嵌套结构：前端拿到 parentId 自己建树即可，
     * 后端不必为「前端要几层」再开一个参数。按 category_path 排序是为了让
     * 平铺结果里的祖先天然排在后代前面——列表页直接顺序渲染就有层级观感。
     *
     * @return 全量未删除服务，按路径、sort、id 升序
     */
    public List<FeRsvService> listTree() {
        // 服务是低基数配置（一个机构几十项），一次装载后在内存排序，
        // 与「按层级逐层查库」相比少 N 次往返。
        return serviceRepository.listByScene(null).stream()
                .sorted(Comparator.comparing(FeRsvService::getCategoryPath,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(FeRsvService::getSort,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(FeRsvService::getId,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /**
     * 拼分类路径：父路径 + 自身 id。
     *
     * <p>父节点路径缺失时兜底用父 id 拼而不是放弃：DDL 已回填存量数据，
     * 但不能排除通过其他途径写入的行。此时宁可得到一条只有两段的短路径，
     * 也好过得到空串——空路径的服务在树查询里会永久消失。
     */
    private String buildCategoryPath(Long parentId, Long selfId) {
        if (selfId == null) {
            return PATH_SEP;
        }
        Long normalized = normalizeParent(parentId);
        if (ROOT_PARENT_ID.equals(normalized)) {
            return PATH_SEP + selfId + PATH_SEP;
        }
        FeRsvService parent = serviceRepository.selectById(normalized);
        if (parent == null) {
            throw new ServiceException("上级服务不存在或已删除");
        }
        String parentPath = parent.getCategoryPath();
        if (StringUtils.isBlank(parentPath)) {
            parentPath = PATH_SEP + normalized + PATH_SEP;
        }
        if (!parentPath.endsWith(PATH_SEP)) {
            parentPath = parentPath + PATH_SEP;
        }
        return parentPath + selfId + PATH_SEP;
    }

    /**
     * 改挂父节点前校验不成环：沿候选父节点的祖先链上行，撞到自己就拒绝。
     *
     * <p>带遍历上限：万一已有数据因历史原因成环，这里宁可抛业务异常也不能让请求挂死。
     */
    private void assertNoCycle(Long selfId, Long candidateParentId) {
        if (selfId == null || candidateParentId == null) {
            return;
        }
        if (selfId.equals(candidateParentId)) {
            throw new ServiceException("不能把服务挂到自己名下");
        }
        Long cursor = candidateParentId;
        for (int depth = 0; depth < MAX_ANCESTOR_DEPTH && cursor != null
                && !ROOT_PARENT_ID.equals(cursor); depth++) {
            if (cursor.equals(selfId)) {
                throw new ServiceException("不能把服务挂到自己的子服务下");
            }
            FeRsvService node = serviceRepository.selectById(cursor);
            if (node == null) {
                return;
            }
            cursor = node.getParentId();
        }
    }

    /** 父节点为空一律按顶级（0）处理：老数据的 parent_id 可能是 null */
    private Long normalizeParent(Long parentId) {
        return parentId == null ? ROOT_PARENT_ID : parentId;
    }

    /** 只带主键与路径的最小实体：走 updateById 时其余 null 字段会被跳过，不会覆盖其它列 */
    private FeRsvService pathOnly(Long id, String categoryPath) {
        FeRsvService patch = new FeRsvService();
        patch.setId(id);
        patch.setCategoryPath(categoryPath);
        return patch;
    }

    private FeRsvService requireExisting(Long id) {
        FeRsvService service = serviceRepository.selectById(id);
        if (service == null) {
            throw new ServiceException("服务不存在或已删除");
        }
        return service;
    }

    /**
     * 补齐服务默认值。
     * 落库时就把默认值定死而非依赖读取时判空：这些值在运行期会被频繁读取，
     * 每次判空既慢又容易在某处漏判导致行为不一致。
     */
    private void applyDefaults(FeRsvService service) {
        if (StringUtils.isBlank(service.getStatus())) {
            service.setStatus(STATUS_DRAFT);
        }
        if (service.getDelFlag() == null) {
            service.setDelFlag(NOT_DELETED);
        }
        if (service.getVersion() == null) {
            service.setVersion(0);
        }
        if (service.getSort() == null) {
            service.setSort(0);
        }
        if (service.getPayAmount() == null) {
            service.setPayAmount(BigDecimal.ZERO);
        }
        if (service.getSlotModel() == null) {
            service.setSlotModel("fixed_session");
        }
        if (service.getServiceType() == null) {
            service.setServiceType(ServiceTypeEnum.PERSON.getCode());
        }
        if (service.getParentId() == null) {
            service.setParentId(ROOT_PARENT_ID);
        }
        if (service.getPlaceType() == null) {
            service.setPlaceType("offline");
        }
        if (service.getBizForm() == null) {
            service.setBizForm("booking");
        }
        if (service.getDataScope() == null) {
            service.setDataScope("SERVICE");
        }
        if (service.getCredentialType() == null) {
            service.setCredentialType("service_voucher");
        }
        if (service.getRefundRule() == null) {
            service.setRefundRule("full");
        }
        if (service.getDispatchMode() == null) {
            service.setDispatchMode("none");
        }
        if (service.getDurationMin() == null) {
            service.setDurationMin(30);
        }
        if (service.getBufferMin() == null) {
            service.setBufferMin(10);
        }
        if (service.getSlotIntervalMin() == null) {
            service.setSlotIntervalMin(30);
        }
        if (service.getCapacity() == null) {
            service.setCapacity(1);
        }
        // 九个环节开关给默认值：未显式设置时按"开启"处理，
        // 业务上少一步确认的代价小于多一步确认带来的困惑
        if (service.getNeedAccept() == null) {
            service.setNeedAccept("1");
        }
        if (service.getNeedDispatch() == null) {
            service.setNeedDispatch("1");
        }
        if (service.getNeedProviderConfirm() == null) {
            service.setNeedProviderConfirm("1");
        }
        if (service.getNeedApplicantConfirm() == null) {
            service.setNeedApplicantConfirm("1");
        }
        if (service.getNeedServiceForm() == null) {
            service.setNeedServiceForm("0");
        }
        if (service.getNeedStart() == null) {
            service.setNeedStart("1");
        }
        if (service.getNeedFinish() == null) {
            service.setNeedFinish("1");
        }
        if (service.getNeedResultConfirm() == null) {
            service.setNeedResultConfirm("1");
        }
        if (service.getNeedReview() == null) {
            service.setNeedReview("1");
        }
        if (service.getNeedApproval() == null) {
            service.setNeedApproval("0");
        }
        if (service.getHostCanModify() == null) {
            service.setHostCanModify("0");
        }
    }

    /** 页码兜底：非法值归一到 1，避免传 0 时 MP 算出负数 offset */
    private static int safePageNum(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    /** 每页条数兜底：上下限夹紧，防止一次拉全表 */
    private static int safePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return 20;
        }
        return Math.min(pageSize, 200);
    }
}
